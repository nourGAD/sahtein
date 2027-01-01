// Sahtein community: topic rooms, text / ready-made / photo posts, likes, comments.
// Safety (required by Apple 1.2 and Google Play UGC policy): word filter, no links or phone numbers,
// report (3 reports hide a post, 2 for photos), block a user, admin review and bans.
// Photos: only from installs at least 2 days old (stops throwaway accounts); no AI check.
import crypto from 'node:crypto';
import { memberKey } from './groups.js';
import { userCode } from './users.js';

export const ROOMS = ['general', 'weightloss', 'keto', 'muscle', 'ramadan', 'recipes', 'success'];
export const PRESETS = {
  streak7: 'حققت هدفي ٧ أيام ورا بعض 🔥 · 7 days on target in a row 🔥',
  first_kg: 'نزلت أول كيلو 🎉 · Lost my first kilo 🎉',
  five_kg: 'نزلت ٥ كيلو لحد دلوقتي 💪 · Down 5 kg so far 💪',
  workout: 'خلصت تمريني النهارده 🏋️ · Finished today\'s workout 🏋️',
  water: 'شربت ٨ كوبايات ماية النهارده 💧 · 8 glasses of water today 💧',
  need_help: 'محتاج تشجيع النهارده 🙏 · I need some encouragement today 🙏',
  restart: 'هبدأ من جديد من النهارده ✨ · Starting again today ✨',
};
const MAX_TEXT = 500, MAX_COMMENT = 300, POSTS_PER_DAY = 10, COMMENTS_PER_DAY = 40, HIDE_AT_REPORTS = 3, HIDE_PHOTO_AT = 2;
const PHOTO_MIN_AGE_MS = 2 * 86400e3;

/** Adds an in-app notification (like, comment, friend request, message…) to a user's list. */
export async function notify(users, toKey, n) {
  if (!toKey) return;
  const u = (await users.get(toKey)) || {};
  if ((u.blocked || []).includes(n.from)) return;
  await users.put(toKey, { notifs: [...(u.notifs || []), { ...n, at: Date.now(), read: false }].slice(-60) });
}

// Kept short and literal; the report button and admin review catch the rest.
const BAD = [
  'كس', 'كسم', 'كسمك', 'متناك', 'شرموط', 'شرموطة', 'عرص', 'خول', 'زب', 'طيز', 'منيوك', 'ابن الكلب', 'يلعن', 'وسخ', 'لبوة',
  'fuck', 'shit', 'bitch', 'cunt', 'dick', 'pussy', 'whore', 'slut', 'nigger', 'faggot', 'porn', 'nude',
];
const norm = (s) => String(s).toLowerCase().replace(/[ًٌٍَُِّْـ]/g, '').replace(/[أإآ]/g, 'ا').replace(/ة/g, 'ه').replace(/ى/g, 'ي');
const BAD_N = BAD.map(norm);

/** Returns a reason when the text can't be published, or null. */
export function textProblem(text) {
  const t = norm(text);
  const words = t.split(/[^\p{L}\p{N}]+/u).filter(Boolean);
  if (BAD_N.some((b) => (b.includes(' ') ? t.includes(b) : words.includes(b)))) return 'language';
  if (/(https?:\/\/|www\.|\.com\b|\.net\b|t\.me\/|wa\.me\/|bit\.ly)/i.test(text)) return 'links';
  if (/(\+?\d[\d\s-]{8,}\d)|([٠-٩][٠-٩\s-]{8,}[٠-٩])/.test(text)) return 'phone';
  return null;
}

const clean = (s, max) => String(s || '').replace(/[<>]/g, '').replace(/\s+\n/g, '\n').trim().slice(0, max);

function postView(p, meCode) {
  return {
    id: p.id, room: p.room, kind: p.kind, text: p.text, preset: p.preset || '', hasImage: !!p.hasImage,
    author: { code: p.authorCode, name: p.name, gender: p.gender || 'm', stage: p.stage || 3, level: p.level || 1, photoV: p.photoV || 0 },
    likes: (p.likers || []).length, liked: (p.likers || []).includes(meCode), comments: p.commentCount || 0,
    at: p.createdAt, mine: p.authorCode === meCode, pending: !!p.pending,
  };
}

export class MemoryCommunity {
  constructor() { this.posts = new Map(); this.comments = new Map(); this.images = new Map(); }
  async putPost(id, patch) { const p = { ...(this.posts.get(id) || {}), ...patch }; this.posts.set(id, p); return p; }
  async getPost(id) { return this.posts.get(id) || null; }
  async deletePost(id) { this.posts.delete(id); this.images.delete(id); for (const [k, c] of this.comments) if (c.postId === id) this.comments.delete(k); }
  async latest(n) { return [...this.posts.values()].sort((a, b) => b.createdAt - a.createdAt).slice(0, n); }
  async addComment(c) { this.comments.set(c.id, c); }
  async commentsOf(postId) { return [...this.comments.values()].filter((c) => c.postId === postId).sort((a, b) => a.at - b.at); }
  async putImage(id, data) { this.images.set(id, data); }
  async getImage(id) { return this.images.get(id) || null; }
}

export class FirestoreCommunity {
  constructor(db) { this.db = db; this.p = db.collection('community_posts'); this.c = db.collection('community_comments'); this.i = db.collection('community_images'); }
  async putPost(id, patch) { await this.p.doc(id).set(patch, { merge: true }); return (await this.p.doc(id).get()).data(); }
  async getPost(id) { const s = await this.p.doc(id).get(); return s.exists ? s.data() : null; }
  async deletePost(id) {
    await this.p.doc(id).delete(); await this.i.doc(id).delete().catch(() => {});
    const cs = await this.c.where('postId', '==', id).get(); await Promise.all(cs.docs.map((d) => d.ref.delete()));
  }
  async latest(n) { return (await this.p.orderBy('createdAt', 'desc').limit(n).get()).docs.map((d) => d.data()); }
  async addComment(c) { await this.c.doc(c.id).set(c); }
  async commentsOf(postId) { return (await this.c.where('postId', '==', postId).get()).docs.map((d) => d.data()).sort((a, b) => a.at - b.at); }
  async putImage(id, data) { await this.i.doc(id).set({ data }); }
  async getImage(id) { const s = await this.i.doc(id).get(); return s.exists ? s.data().data : null; }
}

/**
 * Handles /v1/community* and /v1/admin/community*.
 */
export async function handleCommunity(req, res, url, installId, community, users, deps) {
  const path = url.pathname;
  if (!path.startsWith('/v1/community') && !path.startsWith('/v1/admin/community')) return false;
  const { readJson, send } = deps;
  const key = memberKey(installId);
  const me = (await users.get(key)) || {};
  const meCode = me.code || userCode(key);
  const body = req.method === 'POST' ? await readJson(req, 900 * 1024) : {};
  const day = new Date().toISOString().slice(0, 10);
  const blocked = new Set(me.blocked || []);

  // ---------- admin ----------
  if (path.startsWith('/v1/admin/community')) {
    if (!me.admin) { send(res, 403, { error: 'not_admin' }); return true; }
    if (path === '/v1/admin/community/queue' && req.method === 'GET') {
      const all = await community.latest(500);
      const q = all.filter((p) => p.hidden || p.pending || (p.reports || []).length);
      send(res, 200, { posts: q.map((p) => ({ ...postView(p, meCode), reports: (p.reports || []).length, reasons: p.reasons || [], hidden: !!p.hidden })) });
      return true;
    }
    const m = path.match(/^\/v1\/admin\/community\/posts\/([a-z0-9]{10,20})$/);
    if (m && req.method === 'POST') {
      const p = await community.getPost(m[1]);
      if (!p) { send(res, 404, { error: 'not_found' }); return true; }
      if (body.action === 'delete') await community.deletePost(p.id);
      else if (body.action === 'restore') await community.putPost(p.id, { hidden: false, pending: false, reports: [], reasons: [] });
      else if (body.action === 'hide') await community.putPost(p.id, { hidden: true });
      if (body.ban) await users.put(p.authorKey, { bannedUntil: Date.now() + Math.min(365, Number(body.banDays) || 30) * 86400e3 });
      send(res, 200, { ok: true });
      return true;
    }
    send(res, 404, { error: 'not_found' });
    return true;
  }

  // ---------- feed ----------
  if (path === '/v1/community/posts' && req.method === 'GET') {
    const room = ROOMS.includes(url.searchParams.get('room')) ? url.searchParams.get('room') : null;
    const before = Number(url.searchParams.get('before')) || Infinity;
    const all = await community.latest(300);
    const list = all.filter((p) => (!room || p.room === room) && p.createdAt < before && !blocked.has(p.authorCode)
      && ((!p.hidden && !p.pending) || p.authorCode === meCode)).slice(0, 30);
    send(res, 200, { rooms: ROOMS, presets: PRESETS, posts: list.map((p) => postView(p, meCode)) });
    return true;
  }

  if (path === '/v1/community/posts' && req.method === 'POST') {
    if ((me.bannedUntil || 0) > Date.now()) { send(res, 403, { error: 'banned' }); return true; }
    if (!me.name || me.name === '🙂') { send(res, 400, { error: 'need_name' }); return true; }
    if (!body.acceptedRules) { send(res, 400, { error: 'need_rules' }); return true; }
    const used = me.postDay === day ? me.postCount || 0 : 0;
    if (used >= POSTS_PER_DAY) { send(res, 429, { error: 'too_many' }); return true; }
    if (Date.now() - (me.lastPostAt || 0) < 30_000) { send(res, 429, { error: 'slow_down' }); return true; }
    const room = ROOMS.includes(body.room) ? body.room : 'general';
    const kind = ['text', 'preset', 'photo'].includes(body.kind) ? body.kind : 'text';
    let text = '';
    let preset = '';
    if (kind === 'preset') {
      if (!PRESETS[body.preset]) { send(res, 400, { error: 'bad_preset' }); return true; }
      preset = body.preset; text = PRESETS[preset];
    } else {
      text = clean(body.text, MAX_TEXT);
      if (kind === 'text' && text.length < 2) { send(res, 400, { error: 'empty' }); return true; }
      const why = text && textProblem(text);
      if (why) { send(res, 400, { error: 'not_allowed', why }); return true; }
    }
    const id = crypto.randomBytes(8).toString('hex');
    let pending = false;
    if (kind === 'photo') {
      const img = String(body.image || '');
      if (img.length < 1000 || img.length > 800 * 1024 || !/^[A-Za-z0-9+/=]+$/.test(img)) { send(res, 400, { error: 'bad_image' }); return true; }
      if (!me.firstSeen || Date.now() - me.firstSeen < PHOTO_MIN_AGE_MS) { send(res, 400, { error: 'photo_later' }); return true; }
      await community.putImage(id, img);
    }
    const a = body.avatar || {};
    await community.putPost(id, {
      id, room, kind, text, preset, hasImage: kind === 'photo', pending, hidden: false,
      authorKey: key, authorCode: meCode, name: me.name, level: Number(me.level) || 1, photoV: me.photoV || 0,
      gender: a.gender === 'f' ? 'f' : 'm', stage: Math.max(1, Math.min(5, Number(a.stage) || 3)),
      likers: [], reports: [], reasons: [], commentCount: 0, createdAt: Date.now(),
    });
    await users.put(key, { postDay: day, postCount: used + 1, lastPostAt: Date.now(), avatarF: a.gender === 'f', avatarStage: Math.max(1, Math.min(5, Number(a.stage) || 3)) });
    send(res, 200, { ok: true, id, pending });
    return true;
  }

  const pm = path.match(/^\/v1\/community\/posts\/([a-z0-9]{10,20})(\/[a-z]+)?$/);
  if (pm) {
    const p = await community.getPost(pm[1]);
    const action = pm[2] || '';
    if (!p || ((p.hidden || p.pending) && p.authorCode !== meCode)) { send(res, 404, { error: 'not_found' }); return true; }
    if (action === '/image' && req.method === 'GET') {
      const data = await community.getImage(p.id);
      if (!data) { send(res, 404, { error: 'not_found' }); return true; }
      send(res, 200, { data });
      return true;
    }
    if (action === '' && req.method === 'GET') {
      const cs = (await community.commentsOf(p.id)).filter((c) => !blocked.has(c.authorCode) && !c.hidden);
      send(res, 200, { post: postView(p, meCode), comments: cs.map((c) => ({ id: c.id, text: c.text, name: c.name, code: c.authorCode, gender: c.gender, stage: c.stage, at: c.at, mine: c.authorCode === meCode, photoV: c.photoV || 0 })) });
      return true;
    }
    if (action === '/like' && req.method === 'POST') {
      const likers = new Set(p.likers || []);
      const adding = !likers.has(meCode);
      if (adding) likers.add(meCode); else likers.delete(meCode);
      await community.putPost(p.id, { likers: [...likers] });
      if (adding && p.authorCode !== meCode) await notify(users, p.authorKey, { type: 'like', from: meCode, fromName: me.name || '🙂', postId: p.id });
      send(res, 200, { likes: likers.size, liked: likers.has(meCode) });
      return true;
    }
    if (action === '/comment' && req.method === 'POST') {
      if ((me.bannedUntil || 0) > Date.now()) { send(res, 403, { error: 'banned' }); return true; }
      if (!me.name || me.name === '🙂') { send(res, 400, { error: 'need_name' }); return true; }
      const used = me.commentDay === day ? me.commentCount || 0 : 0;
      if (used >= COMMENTS_PER_DAY) { send(res, 429, { error: 'too_many' }); return true; }
      const text = clean(body.text, MAX_COMMENT);
      if (text.length < 1) { send(res, 400, { error: 'empty' }); return true; }
      const why = textProblem(text);
      if (why) { send(res, 400, { error: 'not_allowed', why }); return true; }
      const a = body.avatar || {};
      await community.addComment({ id: crypto.randomBytes(8).toString('hex'), postId: p.id, text, name: me.name, authorKey: key, authorCode: meCode, photoV: me.photoV || 0,
        gender: a.gender === 'f' ? 'f' : 'm', stage: Math.max(1, Math.min(5, Number(a.stage) || 3)), at: Date.now() });
      await community.putPost(p.id, { commentCount: (p.commentCount || 0) + 1 });
      if (p.authorCode !== meCode) await notify(users, p.authorKey, { type: 'comment', from: meCode, fromName: me.name || '🙂', postId: p.id, text: text.slice(0, 80) });
      await users.put(key, { commentDay: day, commentCount: used + 1 });
      send(res, 200, { ok: true });
      return true;
    }
    if (action === '/report' && req.method === 'POST') {
      const reports = new Set(p.reports || []);
      reports.add(meCode);
      const reasons = [...(p.reasons || []), clean(body.reason, 60) || 'other'].slice(-20);
      await community.putPost(p.id, { reports: [...reports], reasons, hidden: p.hidden || reports.size >= (p.hasImage ? HIDE_PHOTO_AT : HIDE_AT_REPORTS) });
      send(res, 200, { ok: true });
      return true;
    }
    if (action === '/delete' && req.method === 'POST') {
      if (p.authorCode !== meCode && !me.admin) { send(res, 403, { error: 'not_yours' }); return true; }
      await community.deletePost(p.id);
      send(res, 200, { ok: true });
      return true;
    }
  }

  if (path === '/v1/community/profile' && req.method === 'POST') {
    const name = clean(body.name, 24).replace(/\n/g, ' ');
    if (name.length < 2 || textProblem(name)) { send(res, 400, { error: 'bad_name' }); return true; }
    await users.put(key, { name, level: Math.max(1, Math.min(99, Number(body.level) || me.level || 1)) });
    send(res, 200, { ok: true, name, code: meCode, blocked: [...blocked] });
    return true;
  }
  if (path === '/v1/community/profile' && req.method === 'GET') {
    send(res, 200, { name: me.name && me.name !== '🙂' ? me.name : '', code: meCode, banned: (me.bannedUntil || 0) > Date.now(), blocked: [...blocked] });
    return true;
  }
  if (path === '/v1/community/block' && req.method === 'POST') {
    const code = String(body.code || '').toUpperCase();
    if (!/^[0-9A-F]{8}$/.test(code) || code === meCode) { send(res, 400, { error: 'bad_code' }); return true; }
    const list = body.unblock ? [...blocked].filter((c) => c !== code) : [...new Set([...blocked, code])].slice(-500);
    await users.put(key, { blocked: list });
    send(res, 200, { ok: true, blocked: list.length });
    return true;
  }

  send(res, 404, { error: 'not_found' });
  return true;
}
