const assert = require("node:assert/strict");
const { beforeEach, test } = require("@jest/globals");
const { loadSource } = require("./load-source.cjs");

const routing = loadSource("src/utils/notificationRouting.ts", require);
let storage;
let permission;
let asked;
let registered;
let registerFails;

function loadService() {
  const notifications = {
    AndroidImportance: { DEFAULT: 3 },
    addNotificationResponseReceivedListener: () => ({ remove() {} }),
    getExpoPushTokenAsync: async () => ({ data: "ExponentPushToken[movil]" }),
    getLastNotificationResponseAsync: async () => null,
    getPermissionsAsync: async () => ({ granted: permission === "granted" }),
    requestPermissionsAsync: async () => { asked += 1; return { granted: permission === "granted" }; },
    setNotificationChannelAsync: async () => {},
    setNotificationHandler() {},
  };
  const secureStore = {
    getItemAsync: async (key) => storage.get(key) ?? null,
    setItemAsync: async (key, value) => { storage.set(key, value); },
  };
  const api = {
    notificationTokenStorageKey: "ghostmark_notification_token",
    registerNotificationDevice: async (token) => {
      if (registerFails) throw new Error("sin red");
      registered.push(token);
    },
  };
  const imports = {
    "expo-notifications": notifications,
    "expo-secure-store": secureStore,
    "react-native": { Platform: { OS: "android" } },
    "../api/notifications": api,
    "../utils/notificationRouting": routing,
  };
  return loadSource("src/notifications/notificationService.ts", (id) => imports[id]);
}

beforeEach(() => {
  storage = new Map();
  permission = "denied";
  asked = 0;
  registered = [];
  registerFails = false;
});

test("sin permiso no se registra el móvil y no se vuelve a preguntar", async () => {
  const service = loadService();
  assert.equal(await service.requestAndRegisterNotifications(), "denied");
  assert.equal(await service.requestAndRegisterNotifications(), "denied");
  assert.equal(asked, 1);
  assert.deepEqual(registered, []);
  assert.equal(storage.has("ghostmark_notification_token"), false);
});

test("con permiso se registra el token en el servidor y se guarda para borrarlo al cerrar sesión", async () => {
  permission = "granted";
  const service = loadService();
  assert.equal(await service.requestAndRegisterNotifications(), "registered");
  assert.deepEqual(registered, ["ExponentPushToken[movil]"]);
  assert.equal(storage.get("ghostmark_notification_token"), "ExponentPushToken[movil]");
});

test("si el registro falla, la app sigue sin avisos y no guarda el token", async () => {
  permission = "granted";
  registerFails = true;
  const service = loadService();
  assert.equal(await service.requestAndRegisterNotifications(), "unavailable");
  assert.equal(storage.has("ghostmark_notification_token"), false);
});
