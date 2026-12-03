import { request } from "./client";

/** Se conserva solo en el dispositivo para poder desregistrarlo al cerrar sesión. */
export const notificationTokenStorageKey = "ghostmark_notification_token";

export function registerNotificationDevice(token: string) {
  return request<void>("/api/v1/cuentas/yo/dispositivos", { body: { token }, method: "POST" });
}

export function unregisterNotificationDevice(token: string) {
  return request<void>(`/api/v1/cuentas/yo/dispositivos/${encodeURIComponent(token)}`, { method: "DELETE" });
}
