// Friends' weekly challenge groups. Only nicknames, weekly points and streaks are stored.
import crypto from 'node:crypto';
import { profileView, feedFor } from './users.js';

export const MAX_MEMBERS = 20;
export const MAX_POINTS = 400; // 7 days × 50, with some room
const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const WEEK = /^\d{4}-\d{2}-\d{2}$/;
const CODE = /^[A-Z2-9]{6}$/;

export const memberKey = (installId) => crypto.createHash('sha256').update(`grp:${installId}`).digest('base64url').slice(0, 22);
export const cleanName = (s) => String(s || '').replace(/[\u0000-\u001f<>]/g, '').trim().slice(0, 20) || '🙂';
export const cleanCode = (s) => String(s || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
export const validWeek = (w) => WEEK.test(String(w || ''));
export function newCode() {
  const b = crypto.randomBytes(6);
  return Array.from(b, (x) => CODE_CHARS[x % CODE_CHARS.length]).join('');
}

/** A short id for a member inside one group (never the install id itself). */
export const memberId = (code, k) => crypto.createHash('sha256').update(`${code}:${k}`).digest('hex').slice(0, 12);

/** Preset encouragements only (no free text between strangers). */
export const CHEERS = {
  clap: (n) => `👏 ${n}: كمّل يا بطل! · Keep going!`,
  fire: (n) => `🔥 ${n}: التزامك جامد · Great streak!`,
  gym: (n) => `💪 ${n}: يلا على التمرين! · Time to train!`,
  water: (n) => `💧 ${n}: متنساش تشرب ماية · Drink some water!`,
  star: (n) => `⭐ ${n}: فخور بيك · Proud of you!`,
};
const CHEERS_PER_DAY = 20;

/** Public view of a group for one member. */
export function view(code, g, me, week, profiles = new Map()) {
  const scores = (g.scores && g.scores[week]) || {};
  const members = Object.entries(g.members || {}).map(([k, m]) => ({
    name: m.name,
    points: scores[k]?.p || 0,
    streak: scores[k]?.s || 0,
    me: k === me,
    id: memberId(code, k),
    ...profileView(profiles.get(k)),
  })).sort((a, b) => b.points - a.points);
  return { code, title: g.title || '', members };
}

/** Keep only the last 6 weeks of scores. */
function prune(scores) {
  const keys = Object.keys(scores || {}).sort().reverse();
  const out = {};
  for (const k of keys.slice(0, 6)) out[k] = scores[k];
  return out;
}

const expire = () => new Date(Date.now() + 90 * 86400e3);

export class MemoryGroups {
  constructor() { this.groups = new Map(); }
  async create(me, name, title) {
    let code = newCode();
    while (this.groups.has(code)) code = newCode();
    const g = { title: title ? cleanName(title) : '', members: { [me]: { name: cleanName(name) } }, scores: {}, expireAt: expire() };
    this.groups.set(code, g);
    return { code, g };
  }
  async join(code, me, name) {
    const g = this.groups.get(code);
    if (!g) return { error: 'not_found' };
    if (!g.members[me] && Object.keys(g.members).length >= MAX_MEMBERS) return { error: 'full' };
    g.members[me] = { name: cleanName(name) };
    return { g };
  }
  async leave(code, me) {
    const g = this.groups.get(code);
    if (!g) return { error: 'not_found' };
    delete g.members[me];
    if (!Object.keys(g.members).length) this.groups.delete(code);
    return { g };
  }
  async get(code) { return this.groups.get(code) || null; }
  async score(codes, me, week, points, streak, name) {
    for (const code of codes) {
      const g = this.groups.get(code);
      if (!g || !g.members[me]) continue;
      if (name) g.members[me].name = cleanName(name);
      g.scores[week] = { ...(g.scores[week] || {}), [me]: { p: points, s: streak } };
      g.scores = prune(g.scores);
    }
  }
}

export class FirestoreGroups {
  constructor(db) { this.db = db; this.col = db.collection('groups'); }
  async create(me, name, title) {
    for (let i = 0; i < 5; i++) {
      const code = newCode();
      const ref = this.col.doc(code);
      const g = { title: title ? cleanName(title) : '', members: { [me]: { name: cleanName(name) } }, scores: {}, expireAt: expire() };
      try { await ref.create(g); return { code, g }; } catch { /* code taken, try another */ }
    }
    throw new Error('no_code');
  }
  async join(code, me, name) {
    const ref = this.col.doc(code);
    return this.db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) return { error: 'not_found' };
      const g = snap.data();
      if (!g.members[me] && Object.keys(g.members).length >= MAX_MEMBERS) return { error: 'full' };
      g.members[me] = { name: cleanName(name) };
      tx.update(ref, { members: g.members, expireAt: expire() });
      return { g };
    });
  }
  async leave(code, me) {
    const ref = this.col.doc(code);
    return this.db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) return { error: 'not_found' };
      const g = snap.data();
      delete g.members[me];
      if (!Object.keys(g.members).length) tx.delete(ref); else tx.update(ref, { members: g.members });
      return { g };
    });
  }
  async get(code) {
    const snap = await this.col.doc(code).get();
    return snap.exists ? snap.data() : null;
  }
  async score(codes, me, week, points, streak, name) {
    for (const code of codes) {
      const ref = this.col.doc(code);
      await this.db.runTransaction(async (tx) => {
        const snap = await tx.get(ref);
        if (!snap.exists) return;
        const g = snap.data();
        if (!g.members[me]) return;
        if (name) g.members[me].name = cleanName(name);
        const scores = prune({ ...g.scores, [week]: { ...(g.scores?.[week] || {}), [me]: { p: points, s: streak } } });
        tx.update(ref, { members: g.members, scores, expireAt: expire() });
      });
    }
  }
}

/** Handles /v1/groups*. Returns true when the request was handled. */
export async function handleGroups(req, res, url, installId, groups, readJson, send, users = null) {
  if (!url.pathname.startsWith('/v1/groups')) return false;
  const me = memberKey(installId);
  const path = url.pathname;

  if (req.method === 'GET' && /^\/v1\/groups\/[A-Za-z0-9]+$/.test(path)) {
    const code = cleanCode(path.split('/').pop());
    const week = url.searchParams.get('week');
    if (!CODE.test(code) || !validWeek(week)) { send(res, 400, { error: 'bad_request' }); return true; }
    const g = await groups.get(code);
    if (!g || !g.members[me]) { send(res, 404, { error: 'not_found' }); return true; }
    const profiles = users ? await users.getMany(Object.keys(g.members)) : new Map();
    send(res, 200, view(code, g, me, week, profiles));
    return true;
  }
  if (req.method === 'GET' && /^\/v1\/groups\/[A-Za-z0-9]+\/feed$/.test(path)) {
    const code = cleanCode(path.split('/')[3]);
    const g = CODE.test(code) ? await groups.get(code) : null;
    if (!g || !g.members[me]) { send(res, 404, { error: 'not_found' }); return true; }
    const profiles = users ? await users.getMany(Object.keys(g.members)) : new Map();
    send(res, 200, { feed: feedFor(g.members, profiles, me) });
    return true;
  }
  if (req.method !== 'POST') { send(res, 404, { error: 'not_found' }); return true; }
  const body = await readJson(req, 16 * 1024);
  const week = String(body.week || '');

  if (path === '/v1/groups') {
    const { code, g } = await groups.create(me, body.name, body.title);
    send(res, 200, view(code, g, me, ''));
    return true;
  }
  if (path === '/v1/groups/join' || path === '/v1/groups/leave') {
    const code = cleanCode(body.code);
    if (!CODE.test(code)) { send(res, 404, { error: 'not_found' }); return true; }
    const r = path.endsWith('join') ? await groups.join(code, me, body.name) : await groups.leave(code, me);
    if (r.error === 'not_found') { send(res, 404, r); return true; }
    if (r.error === 'full') { send(res, 409, r); return true; }
    send(res, 200, view(code, r.g, me, ''));
    return true;
  }
  if (path === '/v1/groups/cheer') {
    const code = cleanCode(body.code);
    const make = CHEERS[String(body.kind)];
    const g = CODE.test(code) ? await groups.get(code) : null;
    if (!g || !g.members[me] || !make || !users) { send(res, 404, { error: 'not_found' }); return true; }
    const target = Object.keys(g.members).find((k) => k !== me && memberId(code, k) === String(body.to));
    if (!target) { send(res, 404, { error: 'not_found' }); return true; }
    const day = new Date().toISOString().slice(0, 10);
    const sender = (await users.get(me)) || {};
    const used = sender.cheerDay === day ? sender.cheerCount || 0 : 0;
    if (used >= CHEERS_PER_DAY) { send(res, 429, { error: 'too_many' }); return true; }
    await users.put(me, { cheerDay: day, cheerCount: used + 1 });
    const to = (await users.get(target)) || {};
    const from = g.members[me].name || '🙂';
    const msg = { id: crypto.randomUUID().slice(0, 8), text: make(from), from, at: Date.now(), read: false, kind: 'cheer' };
    await users.put(target, { messages: [...(to.messages || []), msg].slice(-20) });
    send(res, 200, { ok: true });
    return true;
  }
  if (path === '/v1/groups/score') {
    const codes = (Array.isArray(body.codes) ? body.codes : []).map(cleanCode).filter((c) => CODE.test(c)).slice(0, 5);
    if (!validWeek(week)) { send(res, 400, { error: 'bad_week' }); return true; }
    const points = Math.max(0, Math.min(MAX_POINTS, Math.round(Number(body.points) || 0)));
    const streak = Math.max(0, Math.min(3650, Math.round(Number(body.streak) || 0)));
    await groups.score(codes, me, week, points, streak, body.name ? cleanName(body.name) : '');
    send(res, 200, { ok: true });
    return true;
  }
  send(res, 404, { error: 'not_found' });
  return true;
}
