// Daily AI quota: one limit for the whole app, one per install. Resets at midnight in TZ_NAME.

export function dayKey(tz, now = new Date()) {
  // en-CA gives YYYY-MM-DD
  return new Intl.DateTimeFormat('en-CA', { timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit' }).format(now);
}

/** ISO time of the next local midnight in tz. */
export function nextReset(tz, now = new Date()) {
  // Search for the first instant whose local date changes; handles 23/25-hour DST days.
  const day = dayKey(tz, now);
  let lo = Math.floor(now.getTime() / 1000);
  let hi = lo + 48 * 3600;
  while (hi - lo > 1) {
    const mid = Math.floor((lo + hi) / 2);
    if (dayKey(tz, new Date(mid * 1000)) === day) lo = mid;
    else hi = mid;
  }
  return new Date(hi * 1000).toISOString();
}

/** In-memory store, for local runs and tests only (not shared between Cloud Run instances). */
export class MemoryStore {
  constructor() { this.days = new Map(); this.users = new Map(); this.sessions = new Map(); this.fresh = new Map(); }

  /** Installs younger than a day share a smaller daily pool, so scripted fake installs can't use up everyone's AI. */
  async reserveNew(day, limit) {
    const n = this.fresh.get(day) ?? 0;
    if (n >= limit) return false;
    this.fresh.set(day, n + 1); return true;
  }
  async refundNew(day) { const n = this.fresh.get(day) ?? 0; if (n > 0) this.fresh.set(day, n - 1); }

  async reserve(day, user, globalLimit, userLimit, isRefine = false, sessionId = null, maxRefines = 2) {
    const d = this.days.get(day) ?? { count: 0, exhausted: false };
    const uKey = `${day}_${user}`;
    const u = this.users.get(uKey) ?? { count: 0 };
    if (d.exhausted || d.count >= globalLimit) return { ok: false, reason: 'global', userUsed: u.count };
    if (isRefine) {
      const s = this.sessions.get(sessionId) ?? { refines: 0 };
      if (s.refines >= maxRefines) return { ok: false, reason: 'session', userUsed: u.count };
      s.refines += 1; this.sessions.set(sessionId, s);
    } else {
      if (u.count >= userLimit) return { ok: false, reason: 'user', userUsed: u.count };
      u.count += 1; this.users.set(uKey, u);
    }
    d.count += 1; this.days.set(day, d);
    return { ok: true, userUsed: u.count };
  }

  async refund(day, user, isRefine, sessionId = null) {
    const d = this.days.get(day); if (d && d.count > 0) d.count -= 1;
    if (isRefine && sessionId) { const s = this.sessions.get(sessionId); if (s && s.refines > 0) s.refines -= 1; }
    if (!isRefine) { const u = this.users.get(`${day}_${user}`); if (u && u.count > 0) u.count -= 1; }
  }

  async markExhausted(day) {
    const d = this.days.get(day) ?? { count: 0 }; d.exhausted = true; this.days.set(day, d);
  }

  async dayCount(day) { return this.days.get(day)?.count ?? 0; }

  async status(day, user, globalLimit) {
    const d = this.days.get(day) ?? { count: 0, exhausted: false };
    const u = this.users.get(`${day}_${user}`) ?? { count: 0 };
    return { userUsed: u.count, globalExhausted: d.exhausted || d.count >= globalLimit };
  }
}

/** Firestore store: counters survive restarts and are shared by every Cloud Run instance. */
export class FirestoreStore {
  constructor(db) { this.db = db; }

  async reserve(day, user, globalLimit, userLimit, isRefine = false, sessionId = null, maxRefines = 2) {
    const dayRef = this.db.collection('ai_days').doc(day);
    const userRef = this.db.collection('ai_users').doc(`${day}_${user}`);
    const sessRef = sessionId ? this.db.collection('ai_sessions').doc(sessionId) : null;
    return this.db.runTransaction(async (tx) => {
      const [dSnap, uSnap, sSnap] = await Promise.all([
        tx.get(dayRef), tx.get(userRef), sessRef ? tx.get(sessRef) : Promise.resolve(null),
      ]);
      const d = dSnap.exists ? dSnap.data() : { count: 0, exhausted: false };
      const u = uSnap.exists ? uSnap.data() : { count: 0 };
      if (d.exhausted || d.count >= globalLimit) return { ok: false, reason: 'global', userUsed: u.count };
      if (isRefine) {
        const s = sSnap && sSnap.exists ? sSnap.data() : { refines: 0 };
        if (s.refines >= maxRefines) return { ok: false, reason: 'session', userUsed: u.count };
        tx.set(sessRef, { refines: s.refines + 1, day, expireAt: new Date(Date.now() + 2 * 86400e3) });
      } else {
        if (u.count >= userLimit) return { ok: false, reason: 'user', userUsed: u.count };
        tx.set(userRef, { count: u.count + 1, day, expireAt: new Date(Date.now() + 2 * 86400e3) });
      }
      tx.set(dayRef, { count: d.count + 1, exhausted: !!d.exhausted }, { merge: true });
      return { ok: true, userUsed: isRefine ? u.count : u.count + 1 };
    });
  }

  async refund(day, user, isRefine, sessionId = null) {
    const dayRef = this.db.collection('ai_days').doc(day);
    const userRef = this.db.collection('ai_users').doc(`${day}_${user}`);
    await this.db.runTransaction(async (tx) => {
      const sessRef = isRefine && sessionId ? this.db.collection('ai_sessions').doc(sessionId) : null;
      const [dSnap, uSnap, sSnap] = await Promise.all([tx.get(dayRef), tx.get(userRef), sessRef ? tx.get(sessRef) : Promise.resolve(null)]);
      if (sSnap?.exists && sSnap.data().refines > 0) tx.update(sessRef, { refines: sSnap.data().refines - 1 });
      if (dSnap.exists && dSnap.data().count > 0) tx.update(dayRef, { count: dSnap.data().count - 1 });
      if (!isRefine && uSnap.exists && uSnap.data().count > 0) tx.update(userRef, { count: uSnap.data().count - 1 });
    });
  }

  async markExhausted(day) {
    await this.db.collection('ai_days').doc(day).set({ exhausted: true }, { merge: true });
  }

  async reserveNew(day, limit) {
    const ref = this.db.collection('ai_days_new').doc(day);
    return this.db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      const n = snap.exists ? snap.data().count || 0 : 0;
      if (n >= limit) return false;
      tx.set(ref, { count: n + 1, expireAt: new Date(Date.now() + 2 * 86400e3) }, { merge: true });
      return true;
    });
  }

  async refundNew(day) {
    const ref = this.db.collection('ai_days_new').doc(day);
    await this.db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (snap.exists && (snap.data().count || 0) > 0) tx.update(ref, { count: snap.data().count - 1 });
    });
  }

  async dayCount(day) {
    const s = await this.db.collection('ai_days').doc(day).get();
    return s.exists ? s.data().count || 0 : 0;
  }

  async status(day, user, globalLimit) {
    const [dSnap, uSnap] = await Promise.all([
      this.db.collection('ai_days').doc(day).get(),
      this.db.collection('ai_users').doc(`${day}_${user}`).get(),
    ]);
    const d = dSnap.exists ? dSnap.data() : { count: 0, exhausted: false };
    return { userUsed: uSnap.exists ? uSnap.data().count : 0, globalExhausted: !!d.exhausted || d.count >= globalLimit };
  }
}
