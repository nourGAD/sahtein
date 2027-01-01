// Device attestation: proves an install is the real app on a real phone.
// Android: Play Integrity (standard request). iPhone: Apple DeviceCheck.
// A verified install is trusted for ATTEST_TTL_DAYS; see ATTEST_MODE in server.js for how it's used.
import crypto from 'node:crypto';

const PACKAGE = 'com.nourgad.sahtein';
export const ATTEST_TTL_MS = Number(process.env.ATTEST_TTL_DAYS || 3) * 86400e3;

/** The requestHash the app puts in its Play Integrity request: binds the token to this install and today (UTC). */
export function integrityRequestHash(installId, dayIso) {
  return crypto.createHash('sha256').update(`${installId.toLowerCase()}:${dayIso}`).digest('hex');
}

async function googleAccessToken(fetchFn) {
  const r = await fetchFn('http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token?scopes=https://www.googleapis.com/auth/playintegrity',
    { headers: { 'Metadata-Flavor': 'Google' } });
  if (!r.ok) throw new Error('no_metadata_token');
  return (await r.json()).access_token;
}

/** Returns null when valid, or a short reason. */
export function checkIntegrityVerdict(payload, installId, now = new Date()) {
  const rd = payload?.requestDetails || {};
  if (rd.requestPackageName !== PACKAGE) return 'package';
  const today = now.toISOString().slice(0, 10);
  const yesterday = new Date(now.getTime() - 86400e3).toISOString().slice(0, 10);
  if (![today, yesterday].some((d) => rd.requestHash === integrityRequestHash(installId, d))) return 'hash';
  if (payload?.appIntegrity?.appRecognitionVerdict !== 'PLAY_RECOGNIZED') return 'app';
  const dev = payload?.deviceIntegrity?.deviceRecognitionVerdict || [];
  if (!dev.includes('MEETS_DEVICE_INTEGRITY') && !dev.includes('MEETS_BASIC_INTEGRITY')) return 'device';
  return null;
}

export async function verifyPlayIntegrity(token, installId, fetchFn = fetch) {
  const access = await googleAccessToken(fetchFn);
  const r = await fetchFn(`https://playintegrity.googleapis.com/v1/${PACKAGE}:decodeIntegrityToken`, {
    method: 'POST', headers: { authorization: `Bearer ${access}`, 'content-type': 'application/json' },
    body: JSON.stringify({ integrity_token: token }),
  });
  if (!r.ok) return `google_${r.status}`;
  return checkIntegrityVerdict((await r.json()).tokenPayloadExternal, installId);
}

const b64url = (b) => Buffer.from(b).toString('base64url');

/** ES256 JWT for Apple's DeviceCheck API (key with DeviceCheck enabled, from env). */
function appleJwt(cfg) {
  const header = b64url(JSON.stringify({ alg: 'ES256', kid: cfg.keyId }));
  const claims = b64url(JSON.stringify({ iss: cfg.teamId, iat: Math.floor(Date.now() / 1000) }));
  const sig = crypto.sign('sha256', Buffer.from(`${header}.${claims}`), { key: cfg.privateKey, dsaEncoding: 'ieee-p1363' });
  return `${header}.${claims}.${b64url(sig)}`;
}

export async function verifyDeviceCheck(token, cfg, fetchFn = fetch) {
  if (!cfg.keyId || !cfg.teamId || !cfg.privateKey) return 'not_configured';
  const r = await fetchFn('https://api.devicecheck.apple.com/v1/validate_device_token', {
    method: 'POST', headers: { authorization: `Bearer ${appleJwt(cfg)}`, 'content-type': 'application/json' },
    body: JSON.stringify({ device_token: token, transaction_id: crypto.randomUUID(), timestamp: Date.now() }),
  });
  return r.status === 200 ? null : `apple_${r.status}`;
}

export function deviceCheckConfig() {
  return {
    keyId: process.env.DEVICECHECK_KEY_ID || '', teamId: process.env.APPLE_TEAM_ID || '',
    privateKey: (process.env.DEVICECHECK_KEY || '').replace(/\\n/g, '\n'),
  };
}
