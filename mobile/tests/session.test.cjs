const assert = require('node:assert/strict');
const { loadSource } = require('./load-source.cjs');
const { test, expect } = require('@jest/globals');

const storage = new Map();
const secureStore = {
  getItemAsync: async (key) => storage.get(key) ?? null,
  setItemAsync: async (key, value) => { storage.set(key, value); },
  deleteItemAsync: async (key) => { storage.delete(key); },
};
function loadModule(name, imports) {
  return loadSource('src/api/' + name + '.ts', (id) => imports[id]);
}
const client = loadModule('client', {});
let unregisteredDeviceToken;
const notifications = {
  notificationTokenStorageKey: 'ghostmark_notification_token',
  unregisterNotificationDevice: async (token) => { unregisteredDeviceToken = token; },
};
const auth = loadModule('auth', {
  './client': client,
  './notifications': notifications,
  'expo-secure-store': secureStore,
});
const account = { id: '1', alias: 'test', email: 'test@example.test', ubicacionAceptada: true, avisoDisponibilidadAceptado: true };
const session = (tokenAcceso, tokenRefresco, expires) => ({ tokenAcceso, tokenRefresco, accesoCaducaEn: expires, cuenta: account });
const future = new Date(Date.now() + 600000).toISOString();
const past = new Date(Date.now() - 600000).toISOString();
let refreshes = 0;
let closedToken;
global.fetch = async (url, options) => {
  const endpoint = new URL(url).pathname;
  if (endpoint === '/api/v1/sesiones/refresco') {
    refreshes++;
    await new Promise((resolve) => setTimeout(resolve, 10));
    return Response.json(session('new-access', 'new-refresh', future));
  }
  if (endpoint === '/api/v1/sesiones/cierre') {
    closedToken = JSON.parse(options.body).tokenRefresco;
    return new Response(null, { status: 204 });
  }
  const authorization = options.headers.get('Authorization');
  if (authorization === 'Bearer new-access') return Response.json({ ok: true });
  if (authorization === 'Bearer valid') return new Response(null, { status: 403 });
  return new Response(null, { status: 401 });
};

test('la sesión refresca una sola vez, conserva los consentimientos y cierra el acceso', async () => {
  await auth.saveSession(session('expired', 'old-refresh', past));
  const results = await Promise.all([client.request('/private'), client.request('/private')]);
  expect(results).toEqual([{ ok: true }, { ok: true }]);
  assert.equal(refreshes, 1, 'concurrent requests share one refresh');
  assert.equal(storage.get('ghostmark_refresh_token'), 'new-refresh');
  assert.equal(auth.nextAccountScreen(), 'Home');
  auth.saveAccountConsents({ ubicacionAceptada: true, avisoDisponibilidadAceptado: false });
  assert.equal(auth.nextAccountScreen(), 'AvailabilityConsent');
  auth.saveAccountConsents({ ubicacionAceptada: false, avisoDisponibilidadAceptado: false });
  assert.equal(auth.nextAccountScreen(), 'LocationConsent');
  await secureStore.setItemAsync('ghostmark_notification_token', 'ExponentPushToken[test]');
  await auth.signOut();
  assert.equal(closedToken, 'new-refresh');
  assert.equal(unregisteredDeviceToken, 'ExponentPushToken[test]');
  assert.equal(storage.size, 0);
  await auth.saveSession(session('valid', 'old-refresh', future));
  await assert.rejects(client.request('/private'), (error) => error.status === 403);
  assert.equal(refreshes, 1, 'a genuine 403 does not trigger a refresh');
  await auth.clearSession();
});
