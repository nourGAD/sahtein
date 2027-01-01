// Optional sign-in (Apple / Google) and per-account cloud backup.
import crypto from 'node:crypto';

const JWKS = {
  apple: { url: 'https://appleid.apple.com/auth/keys', iss: ['https://appleid.apple.com'] },
  google: { url: 'https://www.googleapis.com/oauth2/v3/certs', iss: ['accounts.google.com', 'https://accounts.google.com'] },
};
const keyCache = new Map(); // url -> { at, keys }

async function keysFor(url, fetchImpl) {
  const c = keyCache.get(url);
  if (c && Date.now() - c.at < 3600e3) return c.keys;
  const r = await fetchImpl(url);
  if (!r.ok) throw new Error('jwks ' + r.status);
  const keys = (await r.json()).keys || [];
  keyCache.set(url, { at: Date.now(), keys });
  return keys;
}

const b64 = (s) => Buffer.from(s, 'base64url');

/** Verifies an RS256 ID token from Apple or Google. Returns its claims or throws. */
export async function verifyIdToken(provider, token, audiences, { fetchImpl = fetch, now = Date.now() } = {}) {
  const p = JWKS[provider];
  const [h, b, sig] = String(token || '').split('.');
  if (!h || !b || !sig) throw new Error('malformed');
  const header = JSON.parse(b64(h).toString('utf8'));
  const claims = JSON.parse(b64(b).toString('utf8'));
  if (header.alg !== 'RS256') throw new Error('alg');
  const jwk = (await keysFor(p.url, fetchImpl)).find((k) => k.kid === header.kid);
  if (!jwk) throw new Error('kid');
  const ok = crypto.verify('RSA-SHA256', Buffer.from(`${h}.${b}`), crypto.createPublicKey({ key: jwk, format: 'jwk' }), b64(sig));
  if (!ok) throw new Error('signature');
  if (!p.iss.includes(claims.iss)) throw new Error('iss');
  const aud = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  if (!aud.some((a) => audiences.includes(a))) throw new Error('aud');
  if (!claims.exp || claims.exp * 1000 < now - 60e3) throw new Error('expired');
  if (!claims.sub) throw new Error('sub');
  return claims;
}

function signToken(payload, secret) {
  const data = Buffer.from(JSON.stringify(payload)).toString('base64url');
  return `${data}.${crypto.createHmac('sha256', secret).update('acct:' + data).digest('base64url')}`;
}
function readToken(token, secret) {
  const [data, mac] = String(token || '').split('.');
  if (!data || !mac) return null;
  const want = crypto.createHmac('sha256', secret).update('acct:' + data).digest('base64url');
  if (want.length !== mac.length || !crypto.timingSafeEqual(Buffer.from(want), Buffer.from(mac))) return null;
  let p; try { p = JSON.parse(Buffer.from(data, 'base64url').toString('utf8')); } catch { return null; }
  if (p?.exp && p.exp < Date.now()) return null; // expired session: sign in again
  return p;
}
const TOKEN_TTL_MS = 180 * 86400e3;

export const accountId = (provider, sub) => crypto.createHash('sha256').update(`${provider}:${sub}`).digest('hex').slice(0, 24);

export class MemoryAccounts {
  constructor() { this.a = new Map(); this.b = new Map(); }
  async get(id) { return this.a.get(id) || null; }
  async put(id, patch) { this.a.set(id, { ...(this.a.get(id) || {}), ...patch }); return this.a.get(id); }
  async remove(id) { this.a.delete(id); for (const k of [...this.b.keys()]) if (k.startsWith(id + '_')) this.b.delete(k); }
  async list(limit = 500) { return [...this.a.entries()].sort((x, y) => (y[1].lastSeen || 0) - (x[1].lastSeen || 0)).slice(0, limit); }
  async count() { return this.a.size; }
  async getBackup(id, platform) { return this.b.get(`${id}_${platform}`) || null; }
  async putBackup(id, platform, data) { this.b.set(`${id}_${platform}`, { data, at: Date.now() }); }
}

export class FirestoreAccounts {
  constructor(db) { this.col = db.collection('accounts'); this.bk = db.collection('account_backups'); }
  async get(id) { const s = await this.col.doc(id).get(); return s.exists ? s.data() : null; }
  async put(id, patch) { await this.col.doc(id).set(patch, { merge: true }); return this.get(id); }
  async remove(id) {
    await this.col.doc(id).delete();
    for (const p of ['android', 'ios']) await this.bk.doc(`${id}_${p}`).delete().catch(() => {});
  }
  async list(limit = 500) { const q = await this.col.orderBy('lastSeen', 'desc').limit(limit).get(); return q.docs.map((d) => [d.id, d.data()]); }
  async count() { const c = await this.col.count().get(); return c.data().count; }
  async getBackup(id, platform) { const s = await this.bk.doc(`${id}_${platform}`).get(); return s.exists ? s.data() : null; }
  async putBackup(id, platform, data) { await this.bk.doc(`${id}_${platform}`).set({ data, at: Date.now() }); }
}

const view = (a) => ({ name: a.name || '', email: a.email || '', provider: a.provider, since: a.firstSeen || 0 });

/** Handles /v1/auth/* and /v1/account*. Returns true when handled. */
export async function handleAuth(req, res, url, installId, accounts, deps) {
  const { readJson, send, cfg, isAdmin, fetchImpl = fetch } = deps;
  const path = url.pathname;
  if (!path.startsWith('/v1/auth/') && !path.startsWith('/v1/account') && path !== '/v1/admin/accounts') return false;
  // Accounts need a real SESSION_SECRET (same on every instance); without it sign-in stays off instead of being forgeable.
  if (!cfg.sessionSecret || cfg.sessionSecret === 'dev-only-secret' && cfg.production) { send(res, 503, { error: 'accounts_not_configured' }); return true; }
  const body = req.method === 'POST' ? await readJson(req, 1024 * 1024) : {};

  const m = path.match(/^\/v1\/auth\/(apple|google)$/);
  if (m && req.method === 'POST') {
    const provider = m[1];
    const audiences = provider === 'apple' ? cfg.appleAudiences : cfg.googleClientIds;
    if (!audiences.length) { send(res, 503, { error: 'not_configured' }); return true; }
    let claims;
    try { claims = await verifyIdToken(provider, body.idToken, audiences, { fetchImpl }); }
    catch (e) { send(res, 401, { error: 'bad_token', detail: e.message }); return true; }
    const id = accountId(provider, claims.sub);
    const old = (await accounts.get(id)) || {};
    const now = Date.now();
    const platform = ['android', 'ios'].includes(body.platform) ? body.platform : 'other';
    const name = String(body.name || claims.name || old.name || '').slice(0, 60);
    const a = await accounts.put(id, {
      provider, email: String(claims.email || old.email || '').slice(0, 120), name,
      firstSeen: old.firstSeen || now, lastSeen: now, platform, installId,
    });
    const backups = {};
    for (const p of ['android', 'ios']) { const b = await accounts.getBackup(id, p); if (b) backups[p] = b.at; }
    send(res, 200, { token: signToken({ a: id, exp: Date.now() + TOKEN_TTL_MS }, cfg.sessionSecret), account: view(a), backups });
    return true;
  }

  if (path === '/v1/admin/accounts' && req.method === 'GET') {
    if (!(await isAdmin())) { send(res, 403, { error: 'not_admin' }); return true; }
    const list = await accounts.list(500);
    send(res, 200, {
      total: await accounts.count(),
      accounts: list.slice(0, 200).map(([, a]) => ({ ...view(a), platform: a.platform || '', lastSeen: a.lastSeen || 0 })),
    });
    return true;
  }

  const tok = readToken(String(req.headers.authorization || '').replace(/^Bearer /, ''), cfg.sessionSecret);
  const id = tok?.a;
  const acct = id ? await accounts.get(id) : null;
  if (!acct) { send(res, 401, { error: 'signed_out' }); return true; }

  if (path === '/v1/account' && req.method === 'GET') {
    await accounts.put(id, { lastSeen: Date.now() });
    const backups = {};
    for (const p of ['android', 'ios']) { const b = await accounts.getBackup(id, p); if (b) backups[p] = b.at; }
    send(res, 200, { account: view(acct), backups });
    return true;
  }
  if (path === '/v1/account/backup' && req.method === 'POST') {
    const platform = body.platform === 'ios' ? 'ios' : 'android';
    const data = String(body.data || '');
    if (data.length < 10 || data.length > 900_000) { send(res, 400, { error: 'bad_backup' }); return true; }
    await accounts.putBackup(id, platform, data);
    await accounts.put(id, { lastSeen: Date.now() });
    send(res, 200, { ok: true, at: Date.now() });
    return true;
  }
  if (path === '/v1/account/backup' && req.method === 'GET') {
    const platform = url.searchParams.get('platform') === 'ios' ? 'ios' : 'android';
    const b = await accounts.getBackup(id, platform);
    if (!b) { send(res, 404, { error: 'no_backup' }); return true; }
    send(res, 200, b);
    return true;
  }
  if (path === '/v1/account/delete' && req.method === 'POST') {
    await accounts.remove(id);
    send(res, 200, { ok: true });
    return true;
  }
  send(res, 404, { error: 'not_found' });
  return true;
}
