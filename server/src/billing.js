// Billing is disabled until a real Play subscription and API permissions are configured.
// Never trust a client-side "purchased" flag; query Google Play and bind the token to this installation.
const PACKAGE = 'com.nourgad.sahtein';
export const PRODUCT = 'sahtein_pro_monthly';
export function activeSubscription(purchase, account, now = Date.now()) {
  return ['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED'].includes(purchase?.subscriptionState)
    && purchase?.externalAccountIdentifiers?.obfuscatedExternalAccountId === account
    && Array.isArray(purchase.lineItems)
    && purchase.lineItems.some(x => x?.productId === PRODUCT && Date.parse(x.expiryTime) > now);
}
export async function verifySubscription(token, account) {
  const { GoogleAuth } = await import('google-auth-library');
  const auth = await new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/androidpublisher'] }).getClient();
  const base = 'https://androidpublisher.googleapis.com/androidpublisher/v3/applications/' + PACKAGE + '/purchases';
  const escaped = encodeURIComponent(token);
  const { data } = await auth.request({ url: base + '/subscriptionsv2/tokens/' + escaped, timeout: 15000 });
  if (!activeSubscription(data, account)) return false;
  if (data.acknowledgementState === 'ACKNOWLEDGEMENT_STATE_PENDING') {
    await auth.request({ url: base + '/subscriptions/' + PRODUCT + '/tokens/' + escaped + ':acknowledge', method: 'POST', data: {}, timeout: 15000 });
  }
  return true;
}
