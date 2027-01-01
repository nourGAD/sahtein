import { test } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { createHandler } from '../src/server.js';
import { MemoryStore, dayKey, nextReset } from '../src/quota.js';
import { postProcess, QuotaExhaustedError } from '../src/gemini.js';

const ID = '123e4567-e89b-12d3-a456-426614174000';
const ID2 = '223e4567-e89b-12d3-a456-426614174000';
const cfg = { globalLimit: 3, userLimit: 2, maxRefines: 1, tz: 'Africa/Cairo', sessionSecret: 's', maxBodyBytes: 1e6, ipPerMinute: 1000, model: 'm', apiKey: 'k' };

const fakeModel = async () => ({
  items: [
    { name_en: 'Koshary', name_ar: 'كشري', food_id: 'koshary', grams: 450, kcal_per_100g: 1, protein_per_100g: 1, carbs_per_100g: 1, fat_per_100g: 1, confidence: 0.8 },
    { name_en: 'Mystery', name_ar: 'حاجة', food_id: '', grams: 100, kcal_per_100g: 500, protein_per_100g: 10, carbs_per_100g: 10, fat_per_100g: 10, confidence: 0.5 },
  ],
  questions: [{ id: 'oil', question_en: 'Oil?', question_ar: 'زيت؟', options: [{ en: 'None', ar: 'لأ' }, { en: 'A lot', ar: 'كتير' }] }],
});

async function serve(gem, store = new MemoryStore(), c = cfg) {
  const srv = http.createServer(createHandler(c, store, gem));
  await new Promise((r) => srv.listen(0, r));
  const base = `http://127.0.0.1:${srv.address().port}`;
  const call = async (path, body, id = ID) => {
    const r = await fetch(base + path, { method: body ? 'POST' : 'GET', headers: { 'x-install-id': id, 'content-type': 'application/json' }, body: body ? JSON.stringify(body) : undefined });
    return { status: r.status, json: await r.json() };
  };
  return { srv, call };
}

test('catalog values win and kcal is consistent with macros', () => {
  const out = postProcess({ items: [
    { name_en: 'Koshary', name_ar: 'كشري', food_id: 'koshary', grams: 450, kcal_per_100g: 1, protein_per_100g: 0, carbs_per_100g: 0, fat_per_100g: 0, confidence: 0.9 },
    { name_en: 'X', name_ar: 'X', food_id: '', grams: 100, kcal_per_100g: 500, protein_per_100g: 10, carbs_per_100g: 10, fat_per_100g: 10, confidence: 0.5 },
  ], questions: [] });
  assert.equal(out.items[0].kcal, 675);           // 150 kcal/100g × 450 g from catalog
  assert.equal(out.items[1].kcal, 170);           // 10*4+10*4+10*9 = 170 (macros win over 500)
  assert.ok(out.total_low < out.total_kcal && out.total_kcal < out.total_high);
});

test('per-user limit then rest message; refine does not spend user credit', async () => {
  const { srv, call } = await serve(fakeModel, new MemoryStore(), { ...cfg, globalLimit: 100 });
  const a = await call('/v1/analyze', { mode: 'text', text: 'koshary' });
  assert.equal(a.status, 200); assert.equal(a.json.quota.used, 1); assert.equal(a.json.questions.length, 1);
  const r = await call('/v1/refine', { mode: 'text', text: 'koshary', session: a.json.session, answers: [{ question: 'Oil?', answer: 'None' }], previous: a.json.items });
  assert.equal(r.status, 200); assert.equal(r.json.quota.used, 1);
  const r2 = await call('/v1/refine', { mode: 'text', text: 'koshary', session: a.json.session, answers: [] });
  assert.equal(r2.status, 429); assert.equal(r2.json.error, 'too_many_refines');
  const b = await call('/v1/analyze', { mode: 'text', text: 'foul' });
  assert.equal(b.status, 200); assert.equal(b.json.quota.used, 2);
  const c = await call('/v1/analyze', { mode: 'text', text: 'egg' });
  assert.equal(c.status, 429); assert.equal(c.json.error, 'ai_resting'); assert.equal(c.json.reason, 'user');
  const q = await call('/v1/quota');
  assert.equal(q.json.used, 2); assert.equal(q.json.available, false);
  srv.closeAllConnections(); srv.close();
});

test('global limit rests everyone even if they have credits left', async () => {
  const { srv, call } = await serve(fakeModel);
  // global=3: used 1 analyze + 1 refine + 1 analyze by ID earlier? new store: spend 3 across users
  await call('/v1/analyze', { mode: 'text', text: 'aa' });
  await call('/v1/analyze', { mode: 'text', text: 'bb' });
  await call('/v1/analyze', { mode: 'text', text: 'cc' }, ID2);
  const d = await call('/v1/analyze', { mode: 'text', text: 'dd' }, ID2);
  assert.equal(d.status, 429); assert.equal(d.json.reason, 'global');
  srv.closeAllConnections(); srv.close();
});

test('Gemini daily 429 marks the day exhausted and refunds the credit', async () => {
  const store = new MemoryStore();
  const { srv, call } = await serve(async () => { throw new QuotaExhaustedError('x', true); }, store);
  const a = await call('/v1/analyze', { mode: 'text', text: 'aa' });
  assert.equal(a.status, 429); assert.equal(a.json.reason, 'global'); assert.equal(a.json.quota.used, 0);
  const s = await store.status(dayKey('Africa/Cairo'), ID, 3);
  assert.equal(s.userUsed, 0); assert.equal(s.globalExhausted, true);
  srv.closeAllConnections(); srv.close();
});

test('per-minute 429 is "busy", not resting', async () => {
  const { srv, call } = await serve(async () => { throw new QuotaExhaustedError('x', false); });
  const a = await call('/v1/analyze', { mode: 'text', text: 'aa' });
  assert.equal(a.status, 503); assert.equal(a.json.error, 'busy');
  srv.closeAllConnections(); srv.close();
});

test('rejects bad install id and empty input', async () => {
  const { srv, call } = await serve(fakeModel);
  assert.equal((await call('/v1/analyze', { mode: 'text', text: 'x' }, 'nope')).status, 400);
  assert.equal((await call('/v1/analyze', { mode: 'text', text: '' })).status, 400);
  srv.closeAllConnections(); srv.close();
});

test('next reset is in the future and within 24h', () => {
  const t = new Date(nextReset('Africa/Cairo')).getTime() - Date.now();
  assert.ok(t > 0 && t <= 86400e3);
});

test('billing 402 from Gemini rests the app for the day', async () => {
  const { callGemini } = await import('../src/gemini.js');
  const fakeFetch = async () => new Response('{"error":{"code":402}}', { status: 402 });
  await assert.rejects(
    callGemini({ apiKey: 'k', model: 'm', userText: 'x', fetchImpl: fakeFetch }),
    (e) => e instanceof QuotaExhaustedError && e.daily === true,
  );
});

test('friends groups: create, join, score, leaderboard, leave', async () => {
  const { srv, call } = await serve(fakeModel);
  try {
    const week = '2026-11-28';
    const c = await call('/v1/groups', { name: 'Nour', title: 'Gym crew' });
    assert.equal(c.status, 200);
    assert.match(c.json.code, /^[A-Z2-9]{6}$/);
    const code = c.json.code;
    const j = await call('/v1/groups/join', { code: code.toLowerCase(), name: 'Sara<script>' }, ID2);
    assert.equal(j.status, 200);
    assert.equal(j.json.members.length, 2);
    assert.ok(j.json.members.some((m) => m.name === 'Sarascript'));
    assert.equal((await call('/v1/groups/score', { codes: [code], week, points: 120, streak: 4 })).status, 200);
    assert.equal((await call('/v1/groups/score', { codes: [code], week, points: 99999, streak: 2 }, ID2)).status, 200);
    const g = await call(`/v1/groups/${code}?week=${week}`);
    assert.equal(g.status, 200);
    assert.equal(g.json.members[0].points, 400); // clamped
    assert.equal(g.json.members[1].me, true);
    assert.equal(g.json.members[1].points, 120);
    assert.equal(g.json.title, 'Gym crew');
    // Not a member: cannot read
    const ID3 = '323e4567-e89b-12d3-a456-426614174000';
    assert.equal((await call(`/v1/groups/${code}?week=${week}`, null, ID3)).status, 404);
    assert.equal((await call('/v1/groups/join', { code: 'ZZZZZZ', name: 'x' })).status, 404);
    assert.equal((await call('/v1/groups/leave', { code }, ID2)).status, 200);
    const after = await call(`/v1/groups/${code}?week=${week}`);
    assert.equal(after.json.members.length, 1);
  } finally {
    srv.closeAllConnections(); srv.close();
  }
});

test('gemini: asks for low thinking and falls back when the model rejects it', async () => {
  const { callGemini } = await import('../src/gemini.js');
  const seen = [];
  const ok = { items: [], questions: [], confidence: 'high' };
  const fakeFetch = async (_url, opts) => {
    const cfg = JSON.parse(opts.body).generationConfig;
    seen.push(cfg.thinkingConfig || null);
    if (cfg.thinkingConfig?.thinkingLevel) {
      return new Response(JSON.stringify({ error: { message: 'thinking_level is not supported by this model' } }), { status: 400 });
    }
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: JSON.stringify(ok), thoughtSignature: 'x' }] } }] }), { status: 200 });
  };
  const out = await callGemini({ apiKey: 'k', model: 'm', userText: 'x', fetchImpl: fakeFetch });
  assert.deepEqual(out, ok);
  assert.deepEqual(seen, [{ thinkingLevel: 'minimal' }, { thinkingLevel: 'low' }, { thinkingBudget: 0 }]);
  // Remembered: the next call goes straight to the setting that worked
  seen.length = 0;
  await callGemini({ apiKey: 'k', model: 'm', userText: 'x', fetchImpl: fakeFetch });
  assert.deepEqual(seen, [{ thinkingBudget: 0 }]);
  (await import('../src/gemini.js')).resetThinkingCache();
});

test('notes: fills a missing Arabic note from the items', async () => {
  const { noteOr } = await import('../src/gemini.js');
  const items = [{ name_en: 'Koshary', name_ar: 'كشري', grams: 450 }];
  assert.equal(noteOr('', items, 'ar'), 'حسبناها على أساس: كشري 450 جم. ممكن تعديل الكمية من − / +');
  assert.equal(noteOr('Only English here', items, 'ar'), 'حسبناها على أساس: كشري 450 جم. ممكن تعديل الكمية من − / +');
  assert.equal(noteOr('طبق متوسط', items, 'ar'), 'طبق متوسط');
  assert.equal(noteOr('', items, 'en'), 'Based on: Koshary 450 g. Adjust the amount with − / + if needed.');
  assert.ok(noteOr('x '.repeat(200), items, 'en').length <= 221);
});

test('falls back to the faster model when the main one times out', async () => {
  const { GeminiTimeoutError } = await import('../src/gemini.js');
  const models = [];
  const slowThenFast = async ({ model }) => {
    models.push(model);
    if (model === 'main') throw new GeminiTimeoutError('slow');
    return fakeModel();
  };
  const { srv, call } = await serve(slowThenFast, new MemoryStore(), { ...cfg, model: 'main', fallbackModel: 'lite' });
  try {
    const r = await call('/v1/analyze', { mode: 'text', text: 'كشري' });
    assert.equal(r.status, 200);
    assert.deepEqual(models, ['main', 'lite']);
  } finally {
    srv.closeAllConnections(); srv.close();
  }
});

test('uses the fallback model when the main one is out of daily quota', async () => {
  const { QuotaExhaustedError } = await import('../src/gemini.js');
  const models = [];
  const gem = async ({ model }) => {
    models.push(model);
    if (model === 'main') throw new QuotaExhaustedError('quota', true);
    return fakeModel();
  };
  const { srv, call } = await serve(gem, new MemoryStore(), { ...cfg, model: 'main', fallbackModel: 'lite2' });
  try {
    const r = await call('/v1/analyze', { mode: 'text', text: 'فول' });
    assert.equal(r.status, 200);
    assert.deepEqual(models, ['main', 'lite2']);
  } finally {
    srv.closeAllConnections(); srv.close();
  }
});

test('users: sharing, admin claim, AI bonus, messages, announcements, group profiles and feed', async () => {
  const ID3 = '323e4567-e89b-12d3-a456-426614174000';
  const { srv, call } = await serve(fakeModel, new MemoryStore(), { ...cfg, adminCode: 'secret-admin-1', userLimit: 2 });
  try {
    const day = { d: '2026-12-09', kcal: 1800, target: 2000, protein: 90, proteinTarget: 120, water: 2000, onTarget: true, weight: 82.4,
      workouts: [{ n: 'Push', sets: 12 }], meals: [{ slot: 'غدا', kcal: 700, items: [{ n: 'كشري|Koshary', k: 675 }] }] };
    // User 2 shares meals with groups only (no weight), user 1 shares with the coach.
    assert.equal((await call('/v1/me/sync', { name: 'Sara', level: 3, streak: 5, shareAdmin: false, shareMeals: true, days: [day] }, ID2)).status, 200);
    const me1 = await call('/v1/me/sync', { name: 'Ali', level: 2, streak: 1, shareAdmin: true, shareMeals: false, days: [day] });
    assert.match(me1.json.code, /^[0-9A-F]{8}$/);

    // Not an admin yet
    assert.equal((await call('/v1/admin/stats')).status, 403);
    assert.equal((await call('/v1/admin/claim', { code: 'wrong' }, ID3)).status, 403);
    assert.equal((await call('/v1/admin/claim', { code: 'secret-admin-1' }, ID3)).status, 200);

    const stats = await call('/v1/admin/stats', null, ID3);
    assert.equal(stats.status, 200);
    assert.equal(stats.json.sharing, 1);
    assert.equal(stats.json.topFoods[0].name, 'كشري');

    const list = await call('/v1/admin/users?q=sara', null, ID3);
    assert.equal(list.json.users.length, 1);
    const saraCode = list.json.users[0].code;
    // Sara didn't share with the coach: no days visible to the admin
    assert.deepEqual((await call(`/v1/admin/users/${saraCode}`, null, ID3)).json.days, []);
    // Ali did, with weight
    const ali = await call(`/v1/admin/users/${me1.json.code}`, null, ID3);
    assert.equal(ali.json.days[0].weight, 82.4);

    // Raise Sara's AI limit and send her a message
    await call(`/v1/admin/users/${saraCode}`, { aiBonus: 5, message: 'برافو يا سارة 👏' }, ID3);
    const meSara = await call('/v1/me', null, ID2);
    assert.equal(meSara.json.aiLimit, 7);
    assert.equal(meSara.json.messages[0].text, 'برافو يا سارة 👏');
    const q = await call('/v1/quota', null, ID2);
    assert.equal(q.json.limit, 7);
    await call('/v1/me/read', { ids: [meSara.json.messages[0].id] }, ID2);
    assert.equal((await call('/v1/me', null, ID2)).json.messages.length, 0);

    // Announcement
    await call('/v1/admin/announce', { ar: 'تحدي رمضان بدأ!', en: '' }, ID3);
    assert.equal((await call('/v1/me')).json.announcement.ar, 'تحدي رمضان بدأ!');

    // Group: profiles + feed shows only Sara's meals (she shares with groups)
    const g = await call('/v1/groups', { name: 'Ali', title: 'Crew' });
    await call('/v1/groups/join', { code: g.json.code, name: 'Sara' }, ID2);
    const view = await call(`/v1/groups/${g.json.code}?week=2026-12-05`);
    const sara = view.json.members.find((m) => m.name === 'Sara');
    assert.equal(sara.level, 3);
    assert.equal(sara.sharesMeals, true);
    const feed = await call(`/v1/groups/${g.json.code}/feed`);
    assert.equal(feed.status, 200);
    assert.equal(feed.json.feed.length, 1);
    assert.equal(feed.json.feed[0].name, 'Sara');
    assert.equal(feed.json.feed[0].items[0].n, 'كشري|Koshary');
  } finally {
    srv.closeAllConnections(); srv.close();
  }
});

test('malformed JSON payloads and Unicode session signatures return 400', async () => {
  const { srv, call } = await serve(fakeModel);
  try {
    assert.equal((await call('/v1/analyze', [])).status, 400);
    assert.equal((await call('/v1/refine', { mode: 'text', text: 'meal', session: 'abc.' + 'é'.repeat(43) })).status, 400);
  } finally { srv.closeAllConnections(); srv.close(); }
});

test('invalid AI result refunds the original analysis credit', async () => {
  const { srv, call } = await serve(async () => ({ items: 'not a list' }));
  try {
    assert.equal((await call('/v1/analyze', { mode: 'text', text: 'meal' })).status, 502);
    assert.equal((await call('/v1/quota')).json.used, 0);
  } finally { srv.closeAllConnections(); srv.close(); }
});

test('failed refinement can be retried without losing the refinement allowance', async () => {
  let n = 0;
  const { srv, call } = await serve(async () => {
    if (++n === 2) throw new Error('temporary failure');
    return fakeModel();
  });
  try {
    const a = await call('/v1/analyze', { mode: 'text', text: 'meal' });
    const payload = { mode: 'text', text: 'meal', session: a.json.session };
    assert.equal((await call('/v1/refine', payload)).status, 502);
    assert.equal((await call('/v1/refine', payload)).status, 200);
    assert.equal((await call('/v1/refine', payload)).status, 429);
  } finally { srv.closeAllConnections(); srv.close(); }
});

test('nextReset follows local midnight across DST transitions', () => {
  assert.equal(nextReset('America/New_York', new Date('2026-03-08T05:00:00Z')), '2026-03-09T04:00:00.000Z');
  assert.equal(nextReset('America/New_York', new Date('2026-11-01T04:00:00Z')), '2026-11-02T05:00:00.000Z');
});

test('coach topic is allowlisted, consumes quota, invalid output is refunded', async () => {
  const { srv, call } = await serve(async ({ userText }) => userText.includes('bad') ? { topic: 'unsafe' } : { topic: 'meals' });
  try {
    assert.equal((await call('/v1/coach', { question: 'x' })).status, 400);
    const ok = await call('/v1/coach', { question: 'meal ideas' });
    assert.equal(ok.status, 200); assert.equal(ok.json.topic, 'meals');
    assert.equal((await call('/v1/coach', { question: 'bad' })).status, 503);
    assert.equal((await call('/v1/quota')).json.used, 1);
  } finally { srv.closeAllConnections(); srv.close(); }
});
test('billing is disabled by default', async () => {
  const { srv, call } = await serve(fakeModel);
  try {
    assert.equal((await call('/v1/billing/status')).json.enabled, false);
    assert.equal((await call('/v1/billing/verify', { token: 'untrusted-token' })).status, 503);
  } finally { srv.closeAllConnections(); srv.close(); }
});
test('billing verifies account, product, state and expiry before granting membership', async () => {
  const { activeSubscription, PRODUCT } = await import('../src/billing.js');
  const purchase = { subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE', externalAccountIdentifiers: { obfuscatedExternalAccountId: 'account' }, lineItems: [{ productId: PRODUCT, expiryTime: '2099-01-01T00:00:00Z' }] };
  assert.equal(activeSubscription(purchase, 'account'), true);
  assert.equal(activeSubscription(purchase, 'another'), false);
  assert.equal(activeSubscription({ ...purchase, subscriptionState: 'SUBSCRIPTION_STATE_EXPIRED' }, 'account'), false);
  assert.equal(activeSubscription({ ...purchase, lineItems: [] }, 'account'), false);
});

test('label photos get the nutrition-label instructions', async () => {
  const { buildUserText, LABEL_INSTRUCTIONS } = await import('../src/gemini.js');
  const t = buildUserText({ mode: 'photo', text: 'half the pack', mealName: 'snack', kind: 'label' });
  assert.ok(t.startsWith(LABEL_INSTRUCTIONS));
  assert.ok(t.includes('half the pack'));
  const m = buildUserText({ mode: 'photo', text: '', mealName: 'lunch' });
  assert.ok(m.startsWith('Analyse the meal'));
});

test('ping records platform and admin stats count it', async () => {
  const { handleUsers, MemoryUsers } = await import('../src/users.js');
  const users = new MemoryUsers();
  const out = [];
  const send = (res, code, body) => out.push([code, body]);
  const deps = { readJson: async (r) => r.body, send, cfg: { userLimit: 8, globalLimit: 900, adminCode: '' }, aiUsedToday: async () => 0 };
  const req = (method, body) => ({ method, body });
  await handleUsers(req('POST', { platform: 'ios', version: '1.1.0', lang: 'ar' }), {}, new URL('http://x/v1/me/ping'), 'k1', users, deps);
  await handleUsers(req('POST', { platform: 'android', version: '1.1.0', lang: 'en' }), {}, new URL('http://x/v1/me/ping'), 'k2', users, deps);
  await users.put('k1', { admin: true });
  await handleUsers(req('GET', {}), {}, new URL('http://x/v1/admin/stats'), 'k1', users, deps);
  const stats = out.at(-1)[1];
  assert.equal(stats.active30, 2);
  assert.equal(stats.new7, 2);
  assert.equal(stats.byPlatform.ios, 1);
  assert.equal(stats.byPlatform.android, 1);
  assert.equal(stats.byVersion[0].users, 2);
});

test('app signature is a stable HMAC of the install id', async () => {
  const { appSignature } = await import('../src/server.js');
  const id = '123e4567-e89b-42d3-a456-426614174000';
  assert.equal(appSignature(id, 'k'), appSignature(id.toUpperCase(), 'k'));
  assert.equal(appSignature(id, 'k').length, 32);
  assert.notEqual(appSignature(id, 'k'), appSignature(id, 'k2'));
});

test('sign-in verifies the ID token and stores a backup per account', async () => {
  const crypto = await import('node:crypto');
  const { handleAuth, MemoryAccounts, verifyIdToken } = await import('../src/auth.js');
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const jwk = { ...publicKey.export({ format: 'jwk' }), kid: 'k1', alg: 'RS256' };
  const fetchImpl = async () => ({ ok: true, json: async () => ({ keys: [jwk] }) });
  const mk = (claims) => {
    const h = Buffer.from(JSON.stringify({ alg: 'RS256', kid: 'k1' })).toString('base64url');
    const b = Buffer.from(JSON.stringify(claims)).toString('base64url');
    return `${h}.${b}.` + crypto.sign('RSA-SHA256', Buffer.from(`${h}.${b}`), privateKey).toString('base64url');
  };
  const good = mk({ iss: 'https://accounts.google.com', aud: 'web-id', sub: '42', email: 'a@b.c', exp: Math.floor(Date.now() / 1000) + 600 });
  await verifyIdToken('google', good, ['web-id'], { fetchImpl });
  await assert.rejects(verifyIdToken('google', good, ['other'], { fetchImpl }));
  await assert.rejects(verifyIdToken('google', good.slice(0, -4) + 'AAAA', ['web-id'], { fetchImpl }));

  const accounts = new MemoryAccounts();
  const out = [];
  const deps = { readJson: async (r) => r.body, send: (res, c, b) => out.push([c, b]), cfg: { googleClientIds: ['web-id'], appleAudiences: [], sessionSecret: 's' }, isAdmin: async () => true, fetchImpl };
  const call = (method, path, body, token) => handleAuth({ method, body, headers: token ? { authorization: 'Bearer ' + token } : {} }, {}, new URL('http://x' + path), 'inst', accounts, deps);
  await call('POST', '/v1/auth/google', { idToken: good, platform: 'android' });
  const [code, signIn] = out.at(-1);
  assert.equal(code, 200);
  assert.equal(signIn.account.email, 'a@b.c');
  await call('POST', '/v1/account/backup', { platform: 'android', data: '{"hello":"world"}' }, signIn.token);
  await call('GET', '/v1/account/backup?platform=android', {}, signIn.token);
  assert.equal(out.at(-1)[1].data, '{"hello":"world"}');
  await call('GET', '/v1/account', {}, 'forged.token');
  assert.equal(out.at(-1)[0], 401);
  await call('GET', '/v1/admin/accounts', {});
  assert.equal(out.at(-1)[1].total, 1);
  await call('POST', '/v1/account/delete', {}, signIn.token);
  assert.equal(await accounts.count(), 0);
});

test('new installs share a smaller pool; installs older than a day keep working', async () => {
  const { MemoryUsers } = await import('../src/users.js');
  const { memberKey } = await import('../src/groups.js');
  const users = new MemoryUsers();
  const OLD = '323e4567-e89b-12d3-a456-426614174000';
  await users.put(memberKey(OLD), { firstSeen: Date.now() - 3 * 86400e3 });
  const c = { ...cfg, globalLimit: 100, newInstallLimit: 1, trustAfterMs: 86400e3 };
  const srv = http.createServer(createHandler(c, new MemoryStore(), fakeModel, undefined, users));
  await new Promise((r) => srv.listen(0, r));
  const base = `http://127.0.0.1:${srv.address().port}`;
  const call = (id) => fetch(base + '/v1/analyze', { method: 'POST', headers: { 'x-install-id': id, 'content-type': 'application/json' }, body: JSON.stringify({ mode: 'text', text: 'koshary' }) }).then((r) => r.status);
  try {
    assert.equal(await call(ID), 200);   // first new install uses the pool
    assert.equal(await call(ID2), 429);  // pool full for other new installs
    assert.equal(await call(OLD), 200);  // trusted install unaffected
  } finally { srv.close(); }
});

test('coach plan: link with a code, see full days, message, and lose access when the plan ends', async () => {
  const { handleUsers, MemoryUsers, userCode } = await import('../src/users.js');
  const users = new MemoryUsers();
  const out = [];
  const send = (res, code, body) => out.push([code, body]);
  const deps = { readJson: async (r) => r.body, send, cfg: { userLimit: 8, globalLimit: 900, adminCode: '' }, aiUsedToday: async () => 0 };
  const call = async (key, method, path, body = {}) => { await handleUsers({ method, body }, {}, new URL('http://x' + path), key, users, deps); return out.at(-1); };
  await users.put('admin', { admin: true });
  await users.put('coach', { name: 'C' });
  await users.put('client', { name: 'Mona' });
  // not a coach yet: linking fails
  assert.equal((await call('client', 'POST', '/v1/me/coach-link', { code: userCode('coach') }))[0], 404);
  await call('admin', 'POST', `/v1/admin/users/${userCode('coach')}`, { coachDays: 30, coachName: 'Coach Ali' });
  const link = await call('client', 'POST', '/v1/me/coach-link', { code: userCode('coach') });
  assert.equal(link[0], 200); assert.equal(link[1].coach.name, 'Coach Ali');
  const day = { d: '2026-12-30', kcal: 1800, target: 2000, protein: 100, proteinTarget: 120, onTarget: true, weight: 80.4,
    meals: [{ slot: 'Lunch', kcal: 700, items: [{ n: 'Koshary', k: 700 }] }] };
  await call('client', 'POST', '/v1/me/sync', { name: 'Mona', days: [day], shareAdmin: false, shareMeals: false });
  const list = await call('coach', 'GET', '/v1/me/clients');
  assert.equal(list[1].clients.length, 1); assert.equal(list[1].clients[0].weight, 80.4);
  const detail = await call('coach', 'GET', `/v1/me/clients/${userCode('client')}`);
  assert.equal(detail[1].days[0].meals[0].items[0].n, 'Koshary');
  await call('coach', 'POST', `/v1/me/clients/${userCode('client')}`, { message: 'Great job', note: 'private' });
  const me = await call('client', 'GET', '/v1/me');
  assert.equal(me[1].messages[0].from, 'Coach Ali'); assert.equal(me[1].coach.name, 'Coach Ali');
  // another coach can't open this client
  await call('admin', 'POST', `/v1/admin/users/${userCode('admin')}`, { coachDays: 30 });
  assert.equal((await call('admin', 'GET', `/v1/me/clients/${userCode('client')}`))[0], 404);
  // plan ended
  await call('admin', 'POST', `/v1/admin/users/${userCode('coach')}`, { coachDays: 0 });
  assert.equal((await call('coach', 'GET', '/v1/me/clients'))[0], 402);
});

test('remote config: admin saves seasons and social links, everyone reads them', async () => {
  const { handleUsers, MemoryUsers } = await import('../src/users.js');
  const users = new MemoryUsers();
  const out = [];
  const send = (res, code, body) => out.push([code, body]);
  const deps = { readJson: async (r) => r.body, send, cfg: { userLimit: 8, globalLimit: 900, adminCode: '' }, aiUsedToday: async () => 0 };
  const call = async (key, method, path, body = {}) => { await handleUsers({ method, body }, {}, new URL('http://x' + path), key, users, deps); return out.at(-1); };
  await users.put('admin', { admin: true });
  assert.equal((await call('u', 'POST', '/v1/admin/config', { seasons: [] }))[0], 403);
  await call('admin', 'POST', '/v1/admin/config', {
    seasons: [
      { id: 'sale', start: '2027-01-01', end: '2027-01-10', emoji: '🎉', titleAr: 'عرض', action: 'app:mealplan' },
      { id: 'bad', start: '2027-02-01', end: '2027-01-01', titleAr: 'x' },
      { id: 'evil', start: '2027-01-01', end: '2027-01-02', titleAr: '<b>x', action: 'javascript:alert(1)' },
    ],
    social: { instagram: 'https://instagram.com/sahtein', facebook: 'http://insecure', email: 'a@b.co' },
  });
  const conf = (await call('anyone', 'GET', '/v1/config'))[1];
  assert.equal(conf.seasons.length, 2);
  assert.equal(conf.seasons[0].action, 'app:mealplan');
  assert.equal(conf.seasons[1].action, '');
  assert.equal(conf.seasons[1].titleAr, 'bx');
  assert.deepEqual(conf.social, { instagram: 'https://instagram.com/sahtein', email: 'a@b.co' });
});

test('friends can send preset cheers to each other inside a group', async () => {
  const { handleGroups, MemoryGroups, memberKey } = await import('../src/groups.js');
  const { MemoryUsers } = await import('../src/users.js');
  const groups = new MemoryGroups(); const users = new MemoryUsers();
  const out = []; const send = (res, code, body) => out.push([code, body]);
  const A = '123e4567-e89b-12d3-a456-426614174000', B = '223e4567-e89b-12d3-a456-426614174000';
  const call = async (id, method, path, body = {}, q = '') => { await handleGroups({ method, body }, {}, new URL('http://x' + path + q), id, groups, async (r) => r.body, send, users); return out.at(-1); };
  const g = (await call(A, 'POST', '/v1/groups', { name: 'Ali', title: 'Gym' }))[1];
  await call(B, 'POST', '/v1/groups/join', { code: g.code, name: 'Mona' });
  const v = (await call(A, 'GET', `/v1/groups/${g.code}`, {}, '?week=2027-01-04'))[1];
  const mona = v.members.find((m) => !m.me);
  assert.match(mona.id, /^[0-9a-f]{12}$/);
  assert.equal((await call(A, 'POST', '/v1/groups/cheer', { code: g.code, to: mona.id, kind: 'clap' }))[0], 200);
  assert.equal((await call(A, 'POST', '/v1/groups/cheer', { code: g.code, to: mona.id, kind: 'free text' }))[0], 404);
  const msgs = (await users.get(memberKey(B))).messages;
  assert.equal(msgs.length, 1); assert.match(msgs[0].text, /Ali/);
});

test('play integrity verdict checks package, install-bound hash, app and device', async () => {
  const { checkIntegrityVerdict, integrityRequestHash } = await import('../src/attest.js');
  const id = '123e4567-e89b-12d3-a456-426614174000';
  const now = new Date('2027-01-02T10:00:00Z');
  const good = { requestDetails: { requestPackageName: 'com.nourgad.sahtein', requestHash: integrityRequestHash(id, '2027-01-02') },
    appIntegrity: { appRecognitionVerdict: 'PLAY_RECOGNIZED' }, deviceIntegrity: { deviceRecognitionVerdict: ['MEETS_DEVICE_INTEGRITY'] } };
  assert.equal(checkIntegrityVerdict(good, id, now), null);
  assert.equal(checkIntegrityVerdict(good, '223e4567-e89b-12d3-a456-426614174000', now), 'hash');
  assert.equal(checkIntegrityVerdict({ ...good, appIntegrity: { appRecognitionVerdict: 'UNRECOGNIZED_VERSION' } }, id, now), 'app');
  assert.equal(checkIntegrityVerdict({ ...good, deviceIntegrity: { deviceRecognitionVerdict: [] } }, id, now), 'device');
});

test('admin code guessing is limited per install per day', async () => {
  const { handleUsers, MemoryUsers } = await import('../src/users.js');
  const users = new MemoryUsers(); const out = [];
  const deps = { readJson: async (r) => r.body, send: (res, c, b) => out.push([c, b]), cfg: { userLimit: 8, globalLimit: 900, adminCode: 'correct-horse-9' }, aiUsedToday: async () => 0 };
  const claim = async (code) => { await handleUsers({ method: 'POST', body: { code } }, {}, new URL('http://x/v1/admin/claim'), 'k1', users, deps); return out.at(-1)[0]; };
  for (let i = 0; i < 5; i++) assert.equal(await claim('wrong' + i), 403);
  assert.equal(await claim('correct-horse-9'), 429);
});

test('community: rules, filter, posts, likes, comments, reports hide, block, admin', async () => {
  const { handleCommunity, MemoryCommunity, textProblem } = await import('../src/community.js');
  const { MemoryUsers, userCode } = await import('../src/users.js');
  const { memberKey } = await import('../src/groups.js');
  const community = new MemoryCommunity(); const users = new MemoryUsers(); const out = [];
  const deps = { readJson: async (r) => r.body, send: (res, c, b) => out.push([c, b]) };
  const call = async (id, method, path, body = {}) => { await handleCommunity({ method, body }, {}, new URL('http://x' + path), id, community, users, deps); return out.at(-1); };
  const ids = ['123e4567-e89b-12d3-a456-42661417400', '223e4567-e89b-12d3-a456-42661417400'].flatMap((p) => [p + '0', p + '1', p + '2']);
  const [A, B, C, D, E] = ids;
  for (const [i, id] of [A, B, C, D, E].entries()) await users.put(memberKey(id), { name: 'U' + i });
  await users.put(memberKey(E), { name: 'Admin', admin: true });

  assert.equal(textProblem('كلم 01012345678'), 'phone');
  assert.equal(textProblem('visit https://x.com'), 'links');
  assert.equal(textProblem('يا متناك'), 'language');
  assert.equal(textProblem('الفول بالطحينة حلو'), null);

  assert.equal((await call(A, 'POST', '/v1/community/posts', { text: 'hi there' }))[1].error, 'need_rules');
  assert.equal((await call(A, 'POST', '/v1/community/posts', { text: 'كلمني 01012345678', acceptedRules: true }))[1].why, 'phone');
  const p = await call(A, 'POST', '/v1/community/posts', { room: 'keto', text: 'Keto day 3, feeling great', acceptedRules: true, avatar: { gender: 'f', stage: 4 } });
  assert.equal(p[0], 200);
  const feed = (await call(B, 'GET', '/v1/community/posts?room=keto'))[1];
  assert.equal(feed.posts.length, 1); assert.equal(feed.posts[0].author.gender, 'f');
  const id = feed.posts[0].id;
  assert.equal((await call(B, 'POST', `/v1/community/posts/${id}/like`))[1].likes, 1);
  assert.equal((await call(B, 'POST', `/v1/community/posts/${id}/comment`, { text: 'Keep going!' }))[0], 200);
  assert.equal((await call(C, 'GET', `/v1/community/posts/${id}`))[1].comments.length, 1);
  // block hides the author's posts for me only
  await call(C, 'POST', '/v1/community/block', { code: userCode(memberKey(A)) });
  assert.equal((await call(C, 'GET', '/v1/community/posts'))[1].posts.length, 0);
  assert.equal((await call(D, 'GET', '/v1/community/posts'))[1].posts.length, 1);
  // 3 reports hide it for everyone but the author
  for (const r of [B, C, D]) await call(r, 'POST', `/v1/community/posts/${id}/report`, { reason: 'spam' });
  assert.equal((await call(D, 'GET', '/v1/community/posts'))[1].posts.length, 0);
  assert.equal((await call(A, 'GET', '/v1/community/posts'))[1].posts.length, 1);
  // admin sees it in the queue and restores it
  assert.equal((await call(B, 'GET', '/v1/admin/community/queue'))[0], 403);
  const q = (await call(E, 'GET', '/v1/admin/community/queue'))[1].posts;
  assert.equal(q[0].reports, 3);
  await call(E, 'POST', `/v1/admin/community/posts/${id}`, { action: 'restore' });
  assert.equal((await call(D, 'GET', '/v1/community/posts'))[1].posts.length, 1);
  // photos: only from installs at least 2 days old, no AI
  const img = 'A'.repeat(2000);
  assert.equal((await call(B, 'POST', '/v1/community/posts', { kind: 'photo', image: img, acceptedRules: true }))[1].error, 'photo_later');
  await users.put(memberKey(D), { firstSeen: Date.now() - 3 * 86400e3 });
  const ph = await call(D, 'POST', '/v1/community/posts', { kind: 'photo', image: img, acceptedRules: true });
  assert.equal(ph[0], 200); assert.equal(ph[1].pending, false);
  // banned users can't post
  await call(E, 'POST', `/v1/admin/community/posts/${ph[1].id}`, { action: 'delete', ban: true, banDays: 7 });
  await new Promise((r) => setTimeout(r, 5));
  assert.equal((await call(D, 'POST', '/v1/community/posts', { kind: 'preset', preset: 'water', acceptedRules: true }))[1].error, 'banned');
});

test('social: profiles, friend requests, messages only between friends, contact only if allowed', async () => {
  const { handleSocial, MemoryDms } = await import('../src/social.js');
  const { MemoryCommunity } = await import('../src/community.js');
  const { MemoryUsers, userCode } = await import('../src/users.js');
  const { memberKey } = await import('../src/groups.js');
  const users = new MemoryUsers(); const dms = new MemoryDms(); const community = new MemoryCommunity(); const out = [];
  const deps = { readJson: async (r) => r.body, send: (res, c, b) => out.push([c, b]) };
  const call = async (id, method, path, body = {}) => { await handleSocial({ method, body }, {}, new URL('http://x' + path), id, users, dms, community, deps); return out.at(-1); };
  const A = '123e4567-e89b-12d3-a456-426614174000', B = '223e4567-e89b-12d3-a456-426614174000', C = '323e4567-e89b-12d3-a456-426614174000';
  const [ca, cb] = [A, B].map((x) => userCode(memberKey(x)));
  assert.equal((await call(A, 'POST', '/v1/community/me/profile', { name: 'Ali', country: 'Egypt', email: 'ali@x.com', phone: '0100 123', showEmail: true, showPhone: false, female: false, stage: 4 }))[0], 200);
  await call(B, 'POST', '/v1/community/me/profile', { name: 'Mona', country: 'Egypt' });
  await users.put(memberKey(C), { name: 'C' });
  // not friends yet: no messages, no contact
  assert.equal((await call(B, 'POST', `/v1/community/dm/${ca}`, { text: 'hi' }))[0], 403);
  let prof = (await call(B, 'GET', `/v1/community/users/${ca}`))[1];
  assert.equal(prof.relation, 'none'); assert.equal(prof.email, ''); assert.equal(prof.country, 'Egypt');
  // request → accept
  assert.equal((await call(B, 'POST', '/v1/community/friends/request', { code: ca }))[1].relation, 'requested');
  const meA = (await call(A, 'GET', '/v1/community/me'))[1];
  assert.equal(meA.incoming[0].name, 'Mona'); assert.equal(meA.notifs[0].type, 'friend_request');
  assert.equal((await call(A, 'POST', '/v1/community/friends/accept', { code: cb }))[1].relation, 'friend');
  prof = (await call(B, 'GET', `/v1/community/users/${ca}`))[1];
  assert.equal(prof.relation, 'friend'); assert.equal(prof.email, 'ali@x.com'); assert.equal(prof.phone, '');
  // messages
  assert.equal((await call(B, 'POST', `/v1/community/dm/${ca}`, { text: 'Keep going 💪' }))[0], 200);
  assert.equal((await call(A, 'GET', '/v1/community/me'))[1].unread[cb], 1);
  const conv = (await call(A, 'GET', `/v1/community/dm/${cb}`))[1];
  assert.equal(conv.messages[0].text, 'Keep going 💪'); assert.equal(conv.messages[0].mine, false);
  assert.equal((await call(A, 'GET', '/v1/community/me'))[1].unread[cb], undefined);
  // a stranger can't message; removing a friend closes messages
  assert.equal((await call(C, 'POST', `/v1/community/dm/${ca}`, { text: 'hey' }))[0], 403);
  await call(A, 'POST', '/v1/community/friends/remove', { code: cb });
  assert.equal((await call(B, 'POST', `/v1/community/dm/${ca}`, { text: 'hi' }))[0], 403);
});

test('profile photo on the character: upload, fetch, remove', async () => {
  const { handleSocial, MemoryDms } = await import('../src/social.js');
  const { MemoryCommunity } = await import('../src/community.js');
  const { MemoryUsers, userCode } = await import('../src/users.js');
  const { memberKey } = await import('../src/groups.js');
  const users = new MemoryUsers(); const community = new MemoryCommunity(); const out = [];
  const deps = { readJson: async (r) => r.body, send: (res, c, b) => out.push([c, b]) };
  const call = async (id, method, path, body = {}) => { await handleSocial({ method, body }, {}, new URL('http://x' + path), id, users, new MemoryDms(), community, deps); return out.at(-1); };
  const A = '123e4567-e89b-12d3-a456-426614174000', B = '223e4567-e89b-12d3-a456-426614174000';
  const ca = userCode(memberKey(A));
  await users.put(memberKey(B), { name: 'B' });
  assert.equal((await call(B, 'GET', `/v1/community/users/${ca}/photo`))[0], 404);
  assert.equal((await call(A, 'POST', '/v1/community/me/photo', { image: 'Q'.repeat(1000) }))[0], 200);
  assert.equal((await call(B, 'GET', `/v1/community/users/${ca}/photo`))[1].data.length, 1000);
  await call(A, 'POST', '/v1/community/me/photo', { remove: true });
  assert.equal((await call(B, 'GET', `/v1/community/users/${ca}/photo`))[0], 404);
});
