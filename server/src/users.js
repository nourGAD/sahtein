// Users who opted into sharing, admins, per-user AI bonus, coach messages and announcements.
// Nothing here is stored unless the app syncs it, and food/weight data only when the user turned sharing on.
import crypto from 'node:crypto';
import { cleanName } from './groups.js';

export const userCode = (key) => crypto.createHash('sha256').update(`code:${key}`).digest('hex').slice(0, 8).toUpperCase();
const CODE = /^[0-9A-F]{8}$/;
const DAY = /^\d{4}-\d{2}-\d{2}$/;
const str = (s, n) => String(s ?? '').replace(/[\u0000-\u001f<>]/g, '').trim().slice(0, n);
const num = (v, lo, hi) => Math.max(lo, Math.min(hi, Math.round(Number(v) || 0)));
const expire = () => new Date(Date.now() + 180 * 86400e3);

/** Keeps only safe, bounded fields of one day summary. */
export function cleanDay(d, withMeals, withWeight) {
  if (!d || !DAY.test(String(d.d))) return null;
  const out = {
    d: String(d.d),
    kcal: num(d.kcal, 0, 20000), target: num(d.target, 0, 10000),
    protein: num(d.protein, 0, 1000), proteinTarget: num(d.proteinTarget, 0, 1000),
    water: num(d.water, 0, 20000), onTarget: !!d.onTarget,
    workouts: (Array.isArray(d.workouts) ? d.workouts : []).slice(0, 6).map((w) => ({ n: str(w.n, 40), sets: num(w.sets, 0, 200) })),
  };
  if (withMeals) {
    out.meals = (Array.isArray(d.meals) ? d.meals : []).slice(0, 8).map((m) => ({
      slot: str(m.slot, 30), kcal: num(m.kcal, 0, 10000),
      items: (Array.isArray(m.items) ? m.items : []).slice(0, 12).map((i) => ({ n: str(i.n, 50), k: num(i.k, 0, 5000) })),
    }));
  }
  if (withWeight && Number(d.weight) > 0) out.weight = Math.round(Number(d.weight) * 10) / 10;
  return out;
}

/** Public profile shown to group members. */
export function profileView(u) {
  if (!u) return {};
  const days = u.days || [];
  return {
    level: u.level || 1, streak: u.streak || 0,
    onTarget7: days.filter((d) => d.onTarget).length,
    workouts7: days.reduce((s, d) => s + (d.workouts?.length || 0), 0),
    sharesMeals: !!u.shareMeals,
  };
}

function listView(key, u) {
  return {
    code: u.code || userCode(key), name: u.name || '🙂', level: u.level || 1, streak: u.streak || 0,
    lastSeen: u.lastSeen || 0, shareAdmin: !!u.shareAdmin, shareMeals: !!u.shareMeals,
    aiBonus: u.aiBonus || 0, admin: !!u.admin,
    coachUntil: u.coachUntil || 0, coachName: u.coachName || '',
  };
}

export const isCoach = (u) => !!u && (u.coachUntil || 0) > Date.now();
export const COACH_MAX_CLIENTS = 150;

/** What a coach sees in the clients list: a light summary of the last 7 synced days. */
function clientSummary(key, u) {
  const days = u.days || [];
  const logged = days.filter((d) => (d.kcal || 0) > 0);
  const weights = days.filter((d) => d.weight > 0).map((d) => d.weight);
  return {
    code: u.code || userCode(key), name: u.name || '🙂', streak: u.streak || 0, lastSync: u.syncedAt || u.lastSeen || 0,
    daysLogged: logged.length, onTarget: days.filter((d) => d.onTarget).length,
    avgKcal: logged.length ? Math.round(logged.reduce((s, d) => s + d.kcal, 0) / logged.length) : 0,
    target: days.at(-1)?.target || 0,
    avgProtein: logged.length ? Math.round(logged.reduce((s, d) => s + (d.protein || 0), 0) / logged.length) : 0,
    proteinTarget: days.at(-1)?.proteinTarget || 0,
    weight: weights.at(-1) || 0, weightChange: weights.length >= 2 ? Math.round((weights.at(-1) - weights[0]) * 10) / 10 : 0,
    workouts: days.reduce((s, d) => s + (d.workouts?.length || 0), 0),
    note: u.coachNote || '',
  };
}

export class MemoryUsers {
  constructor() { this.users = new Map(); this.config = {}; }
  async get(key) { return this.users.get(key) || null; }
  async getMany(keys) { return new Map(keys.map((k) => [k, this.users.get(k) || null])); }
  async put(key, patch) {
    const u = { ...(this.users.get(key) || {}), ...patch, code: userCode(key) };
    this.users.set(key, u);
    return u;
  }
  async byCode(code) {
    for (const [k, u] of this.users) if ((u.code || userCode(k)) === code) return [k, u];
    return null;
  }
  async list(limit = 300) {
    return [...this.users.entries()].sort((a, b) => (b[1].lastSeen || 0) - (a[1].lastSeen || 0)).slice(0, limit);
  }
  async getConfig() { return this.config; }
  async setConfig(patch) { this.config = { ...this.config, ...patch }; }
}

export class FirestoreUsers {
  constructor(db) { this.db = db; this.col = db.collection('users'); this.cfg = db.collection('config').doc('app'); }
  async get(key) { const s = await this.col.doc(key).get(); return s.exists ? s.data() : null; }
  async getMany(keys) {
    if (!keys.length) return new Map();
    const snaps = await this.db.getAll(...keys.map((k) => this.col.doc(k)));
    return new Map(snaps.map((s) => [s.id, s.exists ? s.data() : null]));
  }
  async put(key, patch) {
    const data = { ...patch, code: userCode(key), expireAt: expire() };
    await this.col.doc(key).set(data, { merge: true });
    return { ...(await this.get(key)) };
  }
  async byCode(code) {
    const q = await this.col.where('code', '==', code).limit(1).get();
    return q.empty ? null : [q.docs[0].id, q.docs[0].data()];
  }
  async list(limit = 300) {
    const q = await this.col.orderBy('lastSeen', 'desc').limit(limit).get();
    return q.docs.map((d) => [d.id, d.data()]);
  }
  async getConfig() { const s = await this.cfg.get(); return s.exists ? s.data() : {}; }
  async setConfig(patch) { await this.cfg.set(patch, { mergeFields: Object.keys(patch) }); } // replace each top-level field whole
}

/** Extra AI analyses a day for this user (admins get a generous allowance). */
export async function aiBonus(users, key) {
  const u = await users.get(key).catch(() => null);
  if (!u) return 0;
  return (u.aiBonus || 0) + (u.admin ? 50 : 0);
}

const DATE = /^\d{4}-\d{2}-\d{2}$/;
const SOCIAL_KEYS = ['facebook', 'instagram', 'tiktok', 'youtube', 'x', 'whatsapp', 'telegram', 'website', 'email'];

/** Seasonal banners and social links the admin edits without a new app build. */
export function cleanRemoteConfig(body) {
  const seasons = (Array.isArray(body.seasons) ? body.seasons : []).slice(0, 30).map((x) => ({
    id: str(x.id, 30).replace(/[^a-z0-9_-]/gi, '') || crypto.randomUUID().slice(0, 8),
    start: DATE.test(String(x.start)) ? String(x.start) : '', end: DATE.test(String(x.end)) ? String(x.end) : '',
    emoji: str(x.emoji, 8), titleAr: str(x.titleAr, 80), titleEn: str(x.titleEn, 80),
    bodyAr: str(x.bodyAr, 400), bodyEn: str(x.bodyEn, 400),
    buttonAr: str(x.buttonAr, 30), buttonEn: str(x.buttonEn, 30),
    // "app:<feature id>" opens a screen; "https://..." opens a link.
    action: /^(app:[a-z_]{2,30}|https:\/\/[^\s<>"]{4,300})$/.test(String(x.action || '')) ? String(x.action) : '',
    off: !!x.off,
  })).filter((x) => x.start && x.end && x.start <= x.end && (x.titleAr || x.titleEn));
  const social = {};
  for (const k of SOCIAL_KEYS) {
    const v = str(body.social?.[k], 200);
    if (!v) continue;
    if (k === 'email' ? /^[^\s@<>]+@[^\s@<>]+\.[a-z]{2,}$/i.test(v) : /^https:\/\/[^\s<>"]+$/.test(v)) social[k] = v;
  }
  return { seasons, social, hideBuiltIn: !!body.hideBuiltIn, updatedAt: Date.now() };
}

/** Handles /v1/me*, /v1/config and /v1/admin*. Returns true when handled. */
export async function handleUsers(req, res, url, key, users, deps) {
  const { readJson, send, cfg, aiUsedToday } = deps;
  const path = url.pathname;
  if (!path.startsWith('/v1/me') && !path.startsWith('/v1/admin') && path !== '/v1/config') return false;
  const body = req.method === 'POST' ? await readJson(req, 64 * 1024) : {};

  // Public remote config (no personal data): seasonal banners + social links.
  if (path === '/v1/config' && req.method === 'GET') {
    const conf = await users.getConfig();
    send(res, 200, conf.remote || { seasons: [], social: {}, hideBuiltIn: false, updatedAt: 0 });
    return true;
  }

  // ---------- the user's own record ----------
  if (path === '/v1/me' && req.method === 'GET') {
    const u = (await users.get(key)) || {};
    const conf = await users.getConfig();
    send(res, 200, {
      code: userCode(key), admin: !!u.admin, aiLimit: cfg.userLimit + (u.aiBonus || 0) + (u.admin ? 50 : 0),
      shareAdmin: !!u.shareAdmin, shareMeals: !!u.shareMeals,
      messages: (u.messages || []).filter((m) => !m.read).slice(-5),
      announcement: conf.announcement || null,
      isCoach: isCoach(u), coachUntil: u.coachUntil || 0, coachName: u.coachName || '',
      coach: u.coachKey ? await (async () => { const c = await users.get(u.coachKey); return c ? { code: c.code || userCode(u.coachKey), name: c.coachName || c.name || '' } : null; })() : null,
    });
    return true;
  }

  // ---------- linking to a coach (the user's choice; the coach then sees the last 7 days in detail) ----------
  if (path === '/v1/me/coach-link' && req.method === 'POST') {
    const code = String(body.code || '').trim().toUpperCase();
    if (!code) {
      await users.put(key, { coachKey: null });
      send(res, 200, { ok: true, coach: null });
      return true;
    }
    if (!CODE.test(code)) { send(res, 400, { error: 'bad_code' }); return true; }
    const found = await users.byCode(code);
    if (!found || !isCoach(found[1]) || found[0] === key) { send(res, 404, { error: 'no_coach' }); return true; }
    const count = (await users.list(5000)).filter(([, x]) => x.coachKey === found[0]).length;
    if (count >= (found[1].coachMax || COACH_MAX_CLIENTS)) { send(res, 409, { error: 'coach_full' }); return true; }
    await users.put(key, { coachKey: found[0] });
    send(res, 200, { ok: true, coach: { code, name: found[1].coachName || found[1].name || '' } });
    return true;
  }

  // ---------- coach dashboard ----------
  if (path.startsWith('/v1/me/clients')) {
    const meU = await users.get(key);
    if (!isCoach(meU)) { send(res, 402, { error: 'not_coach', coachUntil: meU?.coachUntil || 0 }); return true; }
    const mine = (await users.list(5000)).filter(([, x]) => x.coachKey === key);
    if (path === '/v1/me/clients' && req.method === 'GET') {
      send(res, 200, { coachName: meU.coachName || meU.name || '', coachUntil: meU.coachUntil, clients: mine.map(([k, x]) => clientSummary(k, x)) });
      return true;
    }
    const cm = path.match(/^\/v1\/me\/clients\/([0-9A-Fa-f]{8})$/);
    const hit = cm && mine.find(([k, x]) => (x.code || userCode(k)) === cm[1].toUpperCase());
    if (!hit) { send(res, 404, { error: 'not_found' }); return true; }
    const [ck, cu] = hit;
    if (req.method === 'POST') {
      const patch = {};
      if (body.note !== undefined) patch.coachNote = str(body.note, 1000);
      const text = str(body.message, 500);
      if (text) patch.messages = [...(cu.messages || []), { id: crypto.randomUUID().slice(0, 8), text, from: meU.coachName || meU.name || 'Coach', at: Date.now(), read: false }].slice(-20);
      const nu = await users.put(ck, patch);
      send(res, 200, clientSummary(ck, nu));
      return true;
    }
    send(res, 200, { ...clientSummary(ck, cu), days: cu.days || [], messages: (cu.messages || []).slice(-10) });
    return true;
  }
  // Anonymous "app opened" signal so the admin can see how many people use the app (no name, no content).
  if (path === '/v1/me/ping' && req.method === 'POST') {
    const u = (await users.get(key)) || {};
    const platform = ['android', 'ios'].includes(body.platform) ? body.platform : 'other';
    const now = Date.now();
    await users.put(key, {
      lastSeen: now, firstSeen: u.firstSeen || now, platform,
      appVersion: str(body.version, 20), lang: body.lang === 'ar' ? 'ar' : 'en',
      opens: Math.min((u.opens || 0) + 1, 1e6),
    });
    send(res, 200, { ok: true });
    return true;
  }
  if (path === '/v1/me/sync' && req.method === 'POST') {
    const shareAdmin = !!body.shareAdmin;
    const shareMeals = !!body.shareMeals;
    const linked = !!(await users.get(key))?.coachKey;
    const full = shareAdmin || linked;
    const days = (Array.isArray(body.days) ? body.days : []).slice(0, 7)
      .map((d) => cleanDay(d, full || shareMeals, full)).filter(Boolean);
    const u = await users.put(key, {
      name: cleanName(body.name), level: num(body.level, 1, 999), xp: num(body.xp, 0, 1e7), streak: num(body.streak, 0, 3650),
      lastSeen: Date.now(), syncedAt: Date.now(), shareAdmin, shareMeals,
      // Without any sharing we keep only the light stats used by group profiles.
      days: full || shareMeals ? days : days.map(({ d, onTarget, workouts }) => ({ d, onTarget, workouts })),
    });
    send(res, 200, { ok: true, code: u.code });
    return true;
  }
  if (path === '/v1/me/read' && req.method === 'POST') {
    const ids = new Set((Array.isArray(body.ids) ? body.ids : []).map(String));
    const u = (await users.get(key)) || {};
    await users.put(key, { messages: (u.messages || []).map((m) => (ids.has(m.id) ? { ...m, read: true } : m)) });
    send(res, 200, { ok: true });
    return true;
  }
  if (path === '/v1/me/delete' && req.method === 'POST') {
    await users.put(key, { days: [], shareAdmin: false, shareMeals: false, messages: [], coachKey: null });
    send(res, 200, { ok: true });
    return true;
  }

  // ---------- becoming an admin ----------
  if (path === '/v1/admin/claim' && req.method === 'POST') {
    // Guessing protection: 5 wrong codes per install per day and 30 for the whole app per day, then claims pause.
    const day = new Date().toISOString().slice(0, 10);
    const conf = await users.getConfig();
    const gFails = conf.claimFailDay === day ? conf.claimFails || 0 : 0;
    const meU = (await users.get(key)) || {};
    const uFails = meU.claimFailDay === day ? meU.claimFails || 0 : 0;
    if (gFails >= 30 || uFails >= 5) { send(res, 429, { error: 'try_tomorrow' }); return true; }
    const ok = cfg.adminCode && cfg.adminCode.length >= 8 &&
      crypto.timingSafeEqual(Buffer.from(String(body.code || '').padEnd(64).slice(0, 64)), Buffer.from(cfg.adminCode.padEnd(64).slice(0, 64)));
    if (!ok) {
      await users.put(key, { claimFailDay: day, claimFails: uFails + 1 });
      await users.setConfig({ claimFailDay: day, claimFails: gFails + 1 });
      send(res, 403, { error: 'wrong_code' }); return true;
    }
    await users.put(key, { admin: true, lastSeen: Date.now() });
    send(res, 200, { ok: true });
    return true;
  }

  // ---------- admin only ----------
  const me = await users.get(key);
  if (!me?.admin) { send(res, 403, { error: 'not_admin' }); return true; }

  if (path === '/v1/admin/stats' && req.method === 'GET') {
    const all = await users.list(5000);
    const now = Date.now();
    const count = (pick) => { const m = new Map(); for (const [, u] of all) { const k = pick(u); if (k) m.set(k, (m.get(k) || 0) + 1); } return m; };
    const recent = all.filter(([, u]) => now - (u.lastSeen || 0) < 30 * 86400e3).map(([k, u]) => [k, u]);
    const byPlatform = Object.fromEntries(count((u) => (now - (u.lastSeen || 0) < 30 * 86400e3 ? u.platform || 'android' : null)));
    const byVersion = [...count((u) => (now - (u.lastSeen || 0) < 30 * 86400e3 ? u.appVersion : null)).entries()]
      .sort((a, b) => b[1] - a[1]).slice(0, 5).map(([version, users]) => ({ version, users }));
    const foods = new Map();
    for (const [, u] of all) {
      if (!u.shareAdmin) continue;
      for (const d of u.days || []) for (const m of d.meals || []) for (const i of m.items || []) {
        const n = i.n.split('|')[0];
        foods.set(n, (foods.get(n) || 0) + 1);
      }
    }
    send(res, 200, {
      users: all.length,
      active1: all.filter(([, u]) => now - (u.lastSeen || 0) < 86400e3).length,
      active7: all.filter(([, u]) => now - (u.lastSeen || 0) < 7 * 86400e3).length,
      active30: recent.length,
      new7: all.filter(([, u]) => u.firstSeen && now - u.firstSeen < 7 * 86400e3).length,
      byPlatform, byVersion,
      arabic: recent.filter(([, u]) => u.lang === 'ar').length,
      sharing: all.filter(([, u]) => u.shareAdmin).length,
      coaches: all.filter(([, u]) => isCoach(u)).length,
      coached: all.filter(([, u]) => u.coachKey).length,
      admins: all.filter(([, u]) => u.admin).length,
      aiToday: await aiUsedToday(),
      aiDailyLimit: cfg.globalLimit,
      topFoods: [...foods.entries()].sort((a, b) => b[1] - a[1]).slice(0, 10).map(([name, count]) => ({ name, count })),
    });
    return true;
  }
  if (path === '/v1/admin/users' && req.method === 'GET') {
    const q = String(url.searchParams.get('q') || '').trim().toLowerCase();
    const list = (await users.list(500)).map(([k, u]) => listView(k, u))
      .filter((u) => !q || u.name.toLowerCase().includes(q) || u.code.toLowerCase() === q);
    send(res, 200, { users: list.slice(0, 100) });
    return true;
  }
  const m = path.match(/^\/v1\/admin\/users\/([0-9A-Fa-f]{8})$/);
  if (m) {
    const found = await users.byCode(m[1].toUpperCase());
    if (!found) { send(res, 404, { error: 'not_found' }); return true; }
    const [k, u] = found;
    if (req.method === 'POST') {
      const patch = {};
      if (body.aiBonus !== undefined) patch.aiBonus = num(body.aiBonus, 0, 200);
      if (body.admin !== undefined && k !== key) patch.admin = !!body.admin;
      // Coach plan: coachDays from today (0 ends it), optional display name and client limit.
      if (body.coachDays !== undefined) patch.coachUntil = num(body.coachDays, 0, 3660) > 0 ? Date.now() + num(body.coachDays, 0, 3660) * 86400e3 : 0;
      if (body.coachName !== undefined) patch.coachName = cleanName(body.coachName);
      if (body.coachMax !== undefined) patch.coachMax = num(body.coachMax, 1, 1000);
      const text = str(body.message, 500);
      if (text) {
        patch.messages = [...(u.messages || []), { id: crypto.randomUUID().slice(0, 8), text, from: me.name || 'Sahtein', at: Date.now(), read: false }].slice(-20);
      }
      const nu = await users.put(k, patch);
      send(res, 200, { ...listView(k, nu) });
      return true;
    }
    send(res, 200, {
      ...listView(k, u),
      aiLimit: cfg.userLimit + (u.aiBonus || 0) + (u.admin ? 50 : 0),
      // Food, weight and daily details only for users who agreed to share them with the coach.
      days: u.shareAdmin ? (u.days || []) : [],
      messages: (u.messages || []).slice(-10),
    });
    return true;
  }
  if (path === '/v1/admin/config' && req.method === 'POST') {
    const remote = cleanRemoteConfig(body);
    await users.setConfig({ remote });
    send(res, 200, remote);
    return true;
  }
  if (path === '/v1/admin/announce' && req.method === 'POST') {
    const ar = str(body.ar, 300);
    const en = str(body.en, 300);
    await users.setConfig({ announcement: ar || en ? { id: crypto.randomUUID().slice(0, 8), ar: ar || en, en: en || ar, at: Date.now() } : null });
    send(res, 200, { ok: true });
    return true;
  }
  send(res, 404, { error: 'not_found' });
  return true;
}

/** Recent shared meals of group members (today and yesterday). */
export function feedFor(members, profiles, me) {
  const items = [];
  for (const [k, m] of Object.entries(members)) {
    const u = profiles.get(k);
    if (!u?.shareMeals) continue;
    for (const d of (u.days || []).slice(-2)) {
      for (const meal of d.meals || []) {
        if (!meal.items?.length) continue;
        items.push({ name: m.name, me: k === me, d: d.d, slot: meal.slot, kcal: meal.kcal, items: meal.items });
      }
    }
  }
  return items.sort((a, b) => (a.d < b.d ? 1 : a.d > b.d ? -1 : 0)).slice(0, 60);
}
