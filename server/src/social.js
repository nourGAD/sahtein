// Social layer of the community: profiles, friends (request → accept), direct messages between friends only,
// and in-app notifications. Contact details (email/phone) are shown only to friends, and only if the owner allows it.
import { memberKey } from './groups.js';
import { userCode } from './users.js';
import { textProblem, notify } from './community.js';

const CODE = /^[0-9A-F]{8}$/;
const MAX_FRIENDS = 500, DM_PER_DAY = 300, DM_KEEP = 200, MAX_DM = 1000;
const clean = (s, max) => String(s || '').replace(/[<>\u0000-\u0008]/g, '').trim().slice(0, max);
const dmId = (a, b) => [a, b].sort().join('_');

export class MemoryDms {
  constructor() { this.d = new Map(); }
  async get(id) { return this.d.get(id) || null; }
  async put(id, v) { this.d.set(id, v); }
}
export class FirestoreDms {
  constructor(db) { this.col = db.collection('community_dms'); }
  async get(id) { const s = await this.col.doc(id).get(); return s.exists ? s.data() : null; }
  async put(id, v) { await this.col.doc(id).set(v); }
}

function card(k, u) {
  return { code: u.code || userCode(k), name: u.name && u.name !== '🙂' ? u.name : '🙂', female: !!u.avatarF, stage: u.avatarStage || 3,
    level: u.level || 1, country: u.profile?.country || '', lastSeen: u.lastSeen || 0, photoV: u.photoV || 0 };
}

/** Handles /v1/community/me, /users/:code, /friends/*, /dm/*, /notifs/read. */
export async function handleSocial(req, res, url, installId, users, dms, community, deps) {
  const path = url.pathname;
  const ok = path === '/v1/community/me' || path.startsWith('/v1/community/users/') || path.startsWith('/v1/community/friends/')
    || path.startsWith('/v1/community/dm/') || path === '/v1/community/notifs/read' || path === '/v1/community/me/profile' || path === '/v1/community/me/photo';
  if (!ok) return false;
  const { readJson, send } = deps;
  const key = memberKey(installId);
  const me = (await users.get(key)) || {};
  const meCode = me.code || userCode(key);
  const body = req.method === 'POST' ? await readJson(req, 800 * 1024) : {};
  const friends = new Set(me.friends || []);
  const blocked = new Set(me.blocked || []);

  // ---------- my profile ----------
  if (path === '/v1/community/me/profile' && req.method === 'POST') {
    const name = clean(body.name, 24).replace(/\n/g, ' ');
    if (name.length < 2 || textProblem(name)) { send(res, 400, { error: 'bad_name' }); return true; }
    const bio = clean(body.bio, 160);
    if (bio && textProblem(bio) === 'language') { send(res, 400, { error: 'bad_bio' }); return true; }
    const email = clean(body.email, 80);
    if (email && !/^[^\s@<>]+@[^\s@<>]+\.[a-z]{2,}$/i.test(email)) { send(res, 400, { error: 'bad_email' }); return true; }
    const phone = clean(body.phone, 20).replace(/[^\d+ ]/g, '');
    const profile = { bio, country: clean(body.country, 40), email, phone, showEmail: !!body.showEmail, showPhone: !!body.showPhone };
    await users.put(key, { name, profile, avatarF: !!body.female, avatarStage: Math.max(1, Math.min(5, Number(body.stage) || 3)), level: Math.max(1, Math.min(99, Number(body.level) || me.level || 1)) });
    send(res, 200, { ok: true, code: meCode });
    return true;
  }

  // ---------- my face photo on the character (shown to everyone in the community; reportable) ----------
  if (path === '/v1/community/me/photo' && req.method === 'POST') {
    if (body.remove) { await users.put(key, { photoV: 0 }); send(res, 200, { ok: true, photoV: 0 }); return true; }
    const img = String(body.image || '');
    if (img.length < 500 || img.length > 700 * 1024 || !/^[A-Za-z0-9+/=]+$/.test(img)) { send(res, 400, { error: 'bad_image' }); return true; }
    if ((me.bannedUntil || 0) > Date.now()) { send(res, 403, { error: 'banned' }); return true; }
    await community.putImage(`u_${meCode}`, img);
    const v = Date.now();
    await users.put(key, { photoV: v });
    send(res, 200, { ok: true, photoV: v });
    return true;
  }

  // ---------- my social state: friends, requests, notifications, unread messages ----------
  if (path === '/v1/community/me' && req.method === 'GET') {
    const codes = [...friends, ...(me.reqIn || []), ...(me.reqOut || [])];
    const found = new Map();
    for (const c of [...new Set(codes)].slice(0, 600)) { const f = await users.byCode(c); if (f) found.set(c, card(f[0], f[1])); }
    const list = (cs) => (cs || []).map((c) => found.get(c)).filter(Boolean);
    send(res, 200, {
      code: meCode, name: me.name && me.name !== '🙂' ? me.name : '', profile: me.profile || {},
      friends: list([...friends]), incoming: list(me.reqIn), outgoing: list(me.reqOut),
      notifs: (me.notifs || []).slice(-50).reverse(), unread: me.dmUnread || {}, blocked: [...blocked],
    });
    return true;
  }
  if (path === '/v1/community/notifs/read' && req.method === 'POST') {
    await users.put(key, { notifs: (me.notifs || []).map((n) => ({ ...n, read: true })) });
    send(res, 200, { ok: true });
    return true;
  }

  // ---------- someone's profile ----------
  const ph = path.match(/^\/v1\/community\/users\/([0-9A-F]{8})\/photo$/);
  if (ph && req.method === 'GET') {
    const f = await users.byCode(ph[1]);
    const data = f && f[1].photoV && !blocked.has(ph[1]) ? await community.getImage(`u_${ph[1]}`) : null;
    if (!data) { send(res, 404, { error: 'not_found' }); return true; }
    send(res, 200, { data, v: f[1].photoV });
    return true;
  }
  const um = path.match(/^\/v1\/community\/users\/([0-9A-F]{8})$/);
  if (um && req.method === 'GET') {
    const f = await users.byCode(um[1]);
    if (!f || blocked.has(um[1])) { send(res, 404, { error: 'not_found' }); return true; }
    const [k, u] = f;
    const isFriend = friends.has(um[1]) && (u.friends || []).includes(meCode);
    const rel = um[1] === meCode ? 'me' : isFriend ? 'friend' : (me.reqOut || []).includes(um[1]) ? 'requested' : (me.reqIn || []).includes(um[1]) ? 'incoming' : 'none';
    const p = u.profile || {};
    const posts = (await community.latest(300)).filter((x) => x.authorCode === um[1] && !x.hidden && !x.pending).slice(0, 20)
      .map((x) => ({ id: x.id, text: x.text, room: x.room, hasImage: !!x.hasImage, likes: (x.likers || []).length, comments: x.commentCount || 0, at: x.createdAt }));
    send(res, 200, {
      ...card(k, u), bio: p.bio || '', relation: rel, friendsCount: (u.friends || []).length, posts,
      email: (rel === 'friend' && p.showEmail) || rel === 'me' ? p.email || '' : '',
      phone: (rel === 'friend' && p.showPhone) || rel === 'me' ? p.phone || '' : '',
    });
    return true;
  }

  // ---------- friends ----------
  const fm = path.match(/^\/v1\/community\/friends\/(request|accept|decline|remove)$/);
  if (fm && req.method === 'POST') {
    const code = String(body.code || '').toUpperCase();
    if (!CODE.test(code) || code === meCode) { send(res, 400, { error: 'bad_code' }); return true; }
    const f = await users.byCode(code);
    if (!f) { send(res, 404, { error: 'not_found' }); return true; }
    const [k, u] = f;
    const del = (arr, c) => (arr || []).filter((x) => x !== c);
    if (fm[1] === 'request') {
      if ((u.blocked || []).includes(meCode) || blocked.has(code)) { send(res, 404, { error: 'not_found' }); return true; }
      if (friends.size >= MAX_FRIENDS) { send(res, 409, { error: 'too_many_friends' }); return true; }
      if ((me.reqIn || []).includes(code)) fm[1] = 'accept'; // they already asked me: just accept
      else {
        if ((u.reqIn || []).length >= 200) { send(res, 409, { error: 'their_list_full' }); return true; }
        await users.put(key, { reqOut: [...new Set([...(me.reqOut || []), code])].slice(-200) });
        await users.put(k, { reqIn: [...new Set([...(u.reqIn || []), meCode])].slice(-200) });
        await notify(users, k, { type: 'friend_request', from: meCode, fromName: me.name || '🙂' });
        send(res, 200, { relation: 'requested' });
        return true;
      }
    }
    if (fm[1] === 'accept') {
      if (!(me.reqIn || []).includes(code)) { send(res, 400, { error: 'no_request' }); return true; }
      await users.put(key, { friends: [...new Set([...friends, code])], reqIn: del(me.reqIn, code), reqOut: del(me.reqOut, code) });
      await users.put(k, { friends: [...new Set([...(u.friends || []), meCode])], reqOut: del(u.reqOut, meCode), reqIn: del(u.reqIn, meCode) });
      await notify(users, k, { type: 'friend_accepted', from: meCode, fromName: me.name || '🙂' });
      send(res, 200, { relation: 'friend' });
      return true;
    }
    if (fm[1] === 'decline') {
      await users.put(key, { reqIn: del(me.reqIn, code) });
      await users.put(k, { reqOut: del(u.reqOut, meCode) });
      send(res, 200, { relation: 'none' });
      return true;
    }
    // remove (also cancels my pending request)
    await users.put(key, { friends: del(me.friends, code), reqOut: del(me.reqOut, code) });
    await users.put(k, { friends: del(u.friends, meCode), reqIn: del(u.reqIn, meCode) });
    send(res, 200, { relation: 'none' });
    return true;
  }

  // ---------- direct messages (friends only) ----------
  const dm = path.match(/^\/v1\/community\/dm\/([0-9A-F]{8})$/);
  if (dm) {
    const code = dm[1];
    const f = await users.byCode(code);
    const mutual = f && friends.has(code) && (f[1].friends || []).includes(meCode);
    if (!mutual || blocked.has(code) || (f[1].blocked || []).includes(meCode)) { send(res, 403, { error: 'friends_only' }); return true; }
    const id = dmId(meCode, code);
    const conv = (await dms.get(id)) || { a: meCode < code ? meCode : code, b: meCode < code ? code : meCode, messages: [] };
    if (req.method === 'GET') {
      const unread = { ...(me.dmUnread || {}) }; delete unread[code];
      await users.put(key, { dmUnread: unread });
      send(res, 200, { with: card(f[0], f[1]), messages: conv.messages.slice(-100).map((m) => ({ text: m.text, mine: m.from === meCode, at: m.at })) });
      return true;
    }
    if (req.method === 'POST') {
      if ((me.bannedUntil || 0) > Date.now()) { send(res, 403, { error: 'banned' }); return true; }
      const day = new Date().toISOString().slice(0, 10);
      const used = me.dmDay === day ? me.dmCount || 0 : 0;
      if (used >= DM_PER_DAY) { send(res, 429, { error: 'too_many' }); return true; }
      const text = clean(body.text, MAX_DM);
      if (!text) { send(res, 400, { error: 'empty' }); return true; }
      if (textProblem(text) === 'language') { send(res, 400, { error: 'not_allowed', why: 'language' }); return true; }
      conv.messages = [...conv.messages, { from: meCode, text, at: Date.now() }].slice(-DM_KEEP);
      await dms.put(id, conv);
      await users.put(key, { dmDay: day, dmCount: used + 1 });
      const other = f[1];
      await users.put(f[0], { dmUnread: { ...(other.dmUnread || {}), [meCode]: ((other.dmUnread || {})[meCode] || 0) + 1 } });
      send(res, 200, { ok: true });
      return true;
    }
  }
  send(res, 404, { error: 'not_found' });
  return true;
}
