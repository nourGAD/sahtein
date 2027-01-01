// Sahtein AI proxy. Holds the Gemini key, enforces daily limits, and returns nutrition estimates.
import http from 'node:http';
import { PRODUCT, verifySubscription } from './billing.js';
import { COACH_IDS, COACH_SCHEMA, COACH_PROMPT, coachSelection } from './coach.js';
import crypto from 'node:crypto';
import { handleCommunity, MemoryCommunity, FirestoreCommunity } from './community.js';
import { verifyPlayIntegrity, verifyDeviceCheck, deviceCheckConfig, ATTEST_TTL_MS } from './attest.js';
import { dayKey, nextReset, MemoryStore, FirestoreStore } from './quota.js';
import { callGemini, postProcess, buildUserText, QuotaExhaustedError, GeminiTimeoutError } from './gemini.js';
import { handleGroups, MemoryGroups, FirestoreGroups, memberKey } from './groups.js';
import { handleUsers, MemoryUsers, FirestoreUsers, aiBonus } from './users.js';
import { handleAuth, MemoryAccounts, FirestoreAccounts } from './auth.js';

export const config = {
  port: Number(process.env.PORT || 8080),
  apiKey: process.env.GEMINI_API_KEY || '',
  model: process.env.GEMINI_MODEL || 'gemini-flash-latest',
  // Faster model used when the main one is too slow or failing (set to 'none' to disable).
  fallbackModel: process.env.GEMINI_FALLBACK_MODEL || 'gemini-flash-lite-latest',
  primaryTimeoutMs: Number(process.env.PRIMARY_TIMEOUT_MS || 25000),
  globalLimit: Number(process.env.DAILY_GLOBAL_LIMIT || 300),
  ipDailyLimit: Number(process.env.IP_DAILY_LIMIT || 200),
  // Installs first seen less than TRUST_AFTER_HOURS ago share this smaller pool (default 30% of the global limit).
  newInstallLimit: Number(process.env.NEW_INSTALL_DAILY_LIMIT || Math.round(Number(process.env.DAILY_GLOBAL_LIMIT || 300) * 0.3)),
  trustAfterMs: Number(process.env.TRUST_AFTER_HOURS || 24) * 3600e3,
  signingKey: process.env.APP_SIGNING_KEY || '',
  requireSignature: process.env.REQUIRE_APP_SIGNATURE === 'true',
  // off: attestation is recorded but not used. pool: installs not attested in the last days share the small
  // new-install pool. require: AI needs a recent attestation (only once old app versions are gone).
  attestMode: ['off', 'pool', 'require'].includes(process.env.ATTEST_MODE) ? process.env.ATTEST_MODE : 'off',
  userLimit: Number(process.env.PER_USER_LIMIT || 8),
  adminCode: process.env.ADMIN_CODE || '',
  billingEnabled: process.env.PLAY_BILLING_ENABLED === 'true',
  maxRefines: Number(process.env.MAX_REFINES || 2),
  tz: process.env.TZ_NAME || 'Africa/Cairo',
  sessionSecret: process.env.SESSION_SECRET || 'dev-only-secret',
  // On Cloud Run (K_SERVICE is set) the dev secret is refused for accounts; AI refine sessions use a random one instead.
  production: !!process.env.K_SERVICE,
  refineSecret: process.env.SESSION_SECRET || (process.env.K_SERVICE ? crypto.randomBytes(32).toString('hex') : 'dev-only-secret'),
  store: process.env.STORE || 'firestore',
  maxBodyBytes: 4 * 1024 * 1024,
  ipPerMinute: Number(process.env.IP_PER_MINUTE || 20),
  appleAudiences: (process.env.APPLE_AUDIENCES || 'com.nourgad.sahtein').split(',').map((s) => s.trim()).filter(Boolean),
  googleClientIds: (process.env.GOOGLE_CLIENT_IDS || '').split(',').map((s) => s.trim()).filter(Boolean),
};

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

// ---------- session tokens (let a user answer questions without spending another daily credit) ----------
function sign(payload, secret) {
  const data = Buffer.from(JSON.stringify(payload)).toString('base64url');
  const mac = crypto.createHmac('sha256', secret).update(data).digest('base64url');
  return `${data}.${mac}`;
}
function verify(token, secret) {
  if (typeof token !== 'string' || token.length > 2048) return null;
  const parts = token.split('.');
  if (parts.length !== 2) return null;
  const [data, mac] = parts;
  if (!/^[A-Za-z0-9_-]+$/.test(data) || !/^[A-Za-z0-9_-]+$/.test(mac)) return null;
  const expected = crypto.createHmac('sha256', secret).update(data).digest('base64url');
  if (mac.length !== expected.length || !crypto.timingSafeEqual(Buffer.from(mac), Buffer.from(expected))) return null;
  try { return JSON.parse(Buffer.from(data, 'base64url').toString('utf8')); } catch { return null; }
}

// ---------- tiny per-IP rate limiter (per instance) ----------
const ipHits = new Map();
// Daily AI calls per network address (high, because mobile carriers share addresses between many people).
const ipDay = new Map();
function ipDailyAllowed(ip, day, limit) {
  if (!limit) return true;
  const k = `${day}|${ip}`;
  const n = (ipDay.get(k) || 0) + 1;
  if (ipDay.size > 100_000) ipDay.clear();
  ipDay.set(k, n);
  return n <= limit;
}

/** Optional app signature: HMAC-SHA256(installId) with APP_SIGNING_KEY, sent as x-sahtein-sig. */
export function appSignature(installId, key) {
  return crypto.createHmac('sha256', key).update(installId.toLowerCase()).digest('hex').slice(0, 32);
}

function ipAllowed(ip, perMinute) {
  const now = Date.now();
  const arr = (ipHits.get(ip) || []).filter((t) => now - t < 60_000);
  if (arr.length >= perMinute) { ipHits.set(ip, arr); return false; }
  arr.push(now); ipHits.set(ip, arr);
  if (ipHits.size > 50_000) ipHits.clear();
  return true;
}

function send(res, status, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(status, { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' });
  res.end(body);
}

function readJson(req, max) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > max) { chunks.length = 0; reject(Object.assign(new Error('too large'), { status: 413 })); return; }
      chunks.push(c);
    });
    req.on('end', () => {
      if (size > max) return;
      try {
        const value = chunks.length ? JSON.parse(Buffer.concat(chunks).toString('utf8')) : {};
        if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error('bad json');
        resolve(value);
      }
      catch { reject(Object.assign(new Error('bad json'), { status: 400 })); }
    });
    req.on('error', reject);
  });
}

function restPayload(cfg, reason, userUsed, limit = cfg.userLimit) {
  return {
    error: 'ai_resting',
    reason, // "global" = app-wide limit reached, "user" = this user's daily limit reached
    message_en: 'The AI is resting for today 😴 Come back tomorrow. You can still log normally.',
    message_ar: 'الذكاء الاصطناعي بيرتاح النهارده 😴 عدي علينا بكره. تقدر تكمل تسجيل عادي.',
    quota: { used: userUsed, limit, resets_at: nextReset(cfg.tz) },
  };
}

export function createHandler(cfg, store, gemini = callGemini, groups = new MemoryGroups(), users = new MemoryUsers(), accounts = new MemoryAccounts(), community = new MemoryCommunity()) {
  // AI safety check for community photos (own daily budget, separate from the food AI).
  const modDay = { day: '', n: 0 };
  async function moderateImage(imageBase64) {
    const d = new Date().toISOString().slice(0, 10);
    if (modDay.day !== d) { modDay.day = d; modDay.n = 0; }
    if (!cfg.apiKey || ++modDay.n > (cfg.photoChecksPerDay ?? 300)) return null;
    const out = await gemini({
      apiKey: cfg.apiKey, model: cfg.model, imageBase64, timeoutMs: 25000,
      userText: 'Is this photo OK to show in a family-friendly health and diet community app? Food, drinks, gym, workouts, scales and clothed progress photos are OK. Not OK: nudity or underwear, sexual content, violence, gore, drugs, hate symbols, or ads with contact details.',
      systemPrompt: 'You review photos for a community app. Reply only with JSON.',
      responseSchema: { type: 'object', properties: { safe: { type: 'boolean' } }, required: ['safe'] },
    });
    return out?.safe === true;
  }
  /** true = allowed; new installs (not seen by /v1/me/ping for a day yet) draw from their own smaller pool. */
  async function reserveNewPool(day, installId) {
    if (!store.reserveNew || !(cfg.newInstallLimit >= 0)) return { ok: true, fresh: false };
    const u = await users.get(memberKey(installId)).catch(() => null);
    const attested = (u?.attestedUntil || 0) > Date.now();
    const fresh = cfg.attestMode === 'pool' ? !attested : (!attested && (!u?.firstSeen || Date.now() - u.firstSeen < cfg.trustAfterMs));
    if (!fresh) return { ok: true, fresh: false };
    return { ok: await store.reserveNew(day, cfg.newInstallLimit), fresh: true };
  }
  return async function handler(req, res) {
    try {
      const url = new URL(req.url, 'http://x');
      // Note: Cloud Run reserves paths ending in "z" (like /healthz), so /health is the public check.
      if (req.method === 'GET' && (url.pathname === '/health' || url.pathname === '/healthz')) return send(res, 200, { ok: true, model: cfg.model });

      const installId = String(req.headers['x-install-id'] || '');
      if (!UUID.test(installId)) return send(res, 400, { error: 'bad_install_id' });
      const ip = String(req.headers['x-forwarded-for'] || req.socket.remoteAddress || '').split(',')[0].trim();
      if (!ipAllowed(ip, cfg.ipPerMinute)) return send(res, 429, { error: 'slow_down', retry_after_s: 60 });
      const day = dayKey(cfg.tz);
      if (await handleAuth(req, res, url, installId, accounts, {
        readJson, send, cfg, isAdmin: async () => !!(await users.get(memberKey(installId)))?.admin,
      })) return;
      if (req.method === 'POST' && url.pathname === '/v1/attest') {
        const b = await readJson(req, 16 * 1024);
        const token = String(b.token || '');
        if (token.length < 20 || token.length > 8000) return send(res, 400, { error: 'bad_token' });
        let why;
        try {
          why = b.platform === 'ios' ? await verifyDeviceCheck(token, deviceCheckConfig()) : await verifyPlayIntegrity(token, installId);
        } catch (e) { why = 'error'; console.error('attest_error', e.message); }
        if (why) return send(res, 403, { error: 'not_attested', why });
        const until = Date.now() + ATTEST_TTL_MS;
        await users.put(memberKey(installId), { attestedUntil: until, attestedPlatform: b.platform === 'ios' ? 'ios' : 'android' });
        return send(res, 200, { ok: true, until });
      }
      if (await handleGroups(req, res, url, installId, groups, readJson, send, users)) return;
      if (await handleCommunity(req, res, url, installId, community, users, { readJson, send, moderateImage })) return;
      if (await handleUsers(req, res, url, memberKey(installId), users, { readJson, send, cfg, aiUsedToday: () => store.dayCount(day) })) return;
      const userLimit = cfg.userLimit + await aiBonus(users, memberKey(installId));
      if (req.method === 'GET' && url.pathname === '/v1/billing/status') {
        return send(res, 200, { enabled: cfg.billingEnabled === true, product: PRODUCT });
      }
      if (req.method === 'POST' && url.pathname === '/v1/billing/verify') {
        if (!cfg.billingEnabled) return send(res, 503, { error: 'billing_disabled' });
        const body = await readJson(req, 8192);
        if (typeof body.token !== 'string' || body.token.length < 10 || body.token.length > 4096) return send(res, 400, { error: 'bad_token' });
        try {
          const account = crypto.createHash('sha256').update(installId).digest('hex');
          return send(res, 200, { active: await verifySubscription(body.token, account) });
        } catch (_) { return send(res, 503, { error: 'verification_unavailable' }); }
      }

      if (req.method === 'GET' && url.pathname === '/v1/quota') {
        const s = await store.status(day, installId, cfg.globalLimit);
        return send(res, 200, {
          used: s.userUsed, limit: userLimit, available: !s.globalExhausted && s.userUsed < userLimit,
          resets_at: nextReset(cfg.tz),
        });
      }

      if (req.method === 'POST' && url.pathname === '/v1/coach') {
        const body = await readJson(req, 4096);
        const question = typeof body.question === 'string' ? body.question.trim() : '';
        if (question.length < 2 || question.length > 400) return send(res, 400, { error: 'bad_question' });
        const np = await reserveNewPool(day, installId);
        if (!np.ok) return send(res, 429, restPayload(cfg, 'global', 0, userLimit));
        const r = await store.reserve(day, installId, cfg.globalLimit, userLimit, false, null, cfg.maxRefines);
        if (!r.ok) { if (np.fresh) await store.refundNew(day).catch(() => {}); return send(res, 429, restPayload(cfg, r.reason, r.userUsed, userLimit)); }
        try {
          const raw = await gemini({ apiKey: cfg.apiKey, model: cfg.model, userText: JSON.stringify({ question, allowed: COACH_IDS }),
            imageBase64: null, timeoutMs: cfg.primaryTimeoutMs, systemPrompt: COACH_PROMPT, responseSchema: COACH_SCHEMA });
          const topic = coachSelection(raw);
          if (!topic) throw new Error('invalid coach topic');
          return send(res, 200, { topic, quota: { used: r.userUsed, limit: userLimit, resets_at: nextReset(cfg.tz) } });
        } catch (e) {
          await store.refund(day, installId, false, null).catch(() => {});
          if (np.fresh) await store.refundNew(day).catch(() => {});
          if (e instanceof QuotaExhaustedError && e.daily) await store.markExhausted(day).catch(() => {});
          return send(res, 503, { error: 'coach_unavailable' });
        }
      }

      const isAnalyze = req.method === 'POST' && url.pathname === '/v1/analyze';
      const isRefine = req.method === 'POST' && url.pathname === '/v1/refine';
      if (!isAnalyze && !isRefine) return send(res, 404, { error: 'not_found' });
      if (cfg.signingKey && cfg.requireSignature) {
        const sig = String(req.headers['x-sahtein-sig'] || '');
        if (sig !== appSignature(installId, cfg.signingKey)) return send(res, 403, { error: 'update_app' });
      }
      if (cfg.attestMode === 'require' && !isRefine) {
        const u = await users.get(memberKey(installId)).catch(() => null);
        if (!((u?.attestedUntil || 0) > Date.now())) return send(res, 403, { error: 'attest_required' });
      }
      if (!ipDailyAllowed(ip, day, cfg.ipDailyLimit)) return send(res, 429, restPayload(cfg, 'network', 0));

      const body = await readJson(req, cfg.maxBodyBytes);
      const mode = body.mode === 'photo' ? 'photo' : 'text';
      const text = String(body.text || '').slice(0, 600);
      const image = mode === 'photo' ? String(body.image || '') : '';
      if (mode === 'photo' && (image.length < 100 || image.length > 3_500_000)) return send(res, 400, { error: 'bad_image' });
      if (mode === 'text' && text.trim().length < 2) return send(res, 400, { error: 'empty_text' });

      let sessionId = null;
      if (isRefine) {
        const tok = verify(body.session, cfg.refineSecret || cfg.sessionSecret);
        if (!tok || tok.u !== installId || tok.d !== day || !UUID.test(tok.n || '')) return send(res, 400, { error: 'bad_session' });
        sessionId = tok.n;
      }

      const np = isRefine ? { ok: true, fresh: false } : await reserveNewPool(day, installId);
      if (!np.ok) return send(res, 429, restPayload(cfg, 'global', 0, userLimit));
      const r = await store.reserve(day, installId, cfg.globalLimit, userLimit, isRefine, sessionId, cfg.maxRefines);
      if (!r.ok) {
        if (np.fresh) await store.refundNew(day).catch(() => {});
        if (r.reason === 'session') return send(res, 429, { error: 'too_many_refines' });
        return send(res, 429, restPayload(cfg, r.reason, r.userUsed, userLimit));
      }

      let out;
      let raw;
      try {
        const answers = Array.isArray(body.answers)
          ? body.answers.filter((a) => a && typeof a === 'object').slice(0, 3).map((a) => ({ question: String(a.question || '').slice(0, 160), answer: String(a.answer || '').slice(0, 80) }))
          : [];
        const previous = isRefine && Array.isArray(body.previous) ? body.previous.slice(0, 15) : null;
        const kind = body.kind === 'label' ? 'label' : 'meal';
        const userText = buildUserText({ mode, text, mealName: String(body.meal || '').slice(0, 40), answers, previous, kind });
        const hasFallback = cfg.fallbackModel && cfg.fallbackModel !== 'none' && cfg.fallbackModel !== cfg.model;
        try {
          raw = await gemini({
            apiKey: cfg.apiKey, model: cfg.model, userText, imageBase64: image || null,
            timeoutMs: hasFallback ? cfg.primaryTimeoutMs : 55000,
          });
        } catch (e) {
          // Slow, failing or out of quota: the fallback model has its own (separate) free quota.
          if (!hasFallback) throw e;
          console.warn('gemini_fallback', e.message);
          raw = await gemini({ apiKey: cfg.apiKey, model: cfg.fallbackModel, userText, imageBase64: image || null, timeoutMs: 28000 });
        }
        out = postProcess(raw);
      } catch (e) {
        await store.refund(day, installId, isRefine, sessionId).catch(() => {});
        if (np.fresh) await store.refundNew(day).catch(() => {});
        if (e instanceof QuotaExhaustedError) {
          if (e.daily) {
            await store.markExhausted(day).catch(() => {});
            return send(res, 429, restPayload(cfg, 'global', Math.max(0, r.userUsed - (isRefine ? 0 : 1)), userLimit));
          }
          return send(res, 503, { error: 'busy', retry_after_s: 30 });
        }
        console.error('gemini_error', e.message);
        if (e instanceof GeminiTimeoutError) return send(res, 503, { error: 'busy', retry_after_s: 10 });
        return send(res, 502, { error: 'ai_failed' });
      }

      const session = isRefine ? body.session : sign({ u: installId, d: day, n: crypto.randomUUID() }, cfg.refineSecret || cfg.sessionSecret);
      return send(res, 200, { ...out, session, quota: { used: r.userUsed, limit: userLimit, resets_at: nextReset(cfg.tz) } });
    } catch (e) {
      if (e.status) return send(res, e.status, { error: e.message });
      console.error('server_error', e);
      return send(res, 500, { error: 'server_error' });
    }
  };
}

async function main() {
  let store;
  let groups;
  let users;
  let accounts = new MemoryAccounts();
  let community = new MemoryCommunity();
  if (config.store === 'memory') {
    store = new MemoryStore();
    groups = new MemoryGroups();
    users = new MemoryUsers();
  } else {
    const { Firestore } = await import('@google-cloud/firestore');
    const db = new Firestore();
    store = new FirestoreStore(db);
    groups = new FirestoreGroups(db);
    users = new FirestoreUsers(db);
    accounts = new FirestoreAccounts(db);
    community = new FirestoreCommunity(db);
  }
  if (!config.apiKey) console.warn('GEMINI_API_KEY is not set');
  http.createServer(createHandler(config, store, callGemini, groups, users, accounts, community)).listen(config.port, () => {
    console.log(`sahtein-ai listening on ${config.port} (model ${config.model}, global ${config.globalLimit}/day, user ${config.userLimit}/day)`);
  });
}

if (import.meta.url === `file://${process.argv[1]}`) main();
