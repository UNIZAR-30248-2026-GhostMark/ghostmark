import * as Notifications from "expo-notifications";
import * as SecureStore from "expo-secure-store";
import { Platform } from "react-native";

import { notificationTokenStorageKey, registerNotificationDevice } from "../api/notifications";
import { notificationData, type NotificationData } from "../utils/notificationRouting";

const easProjectId = "c091aa49-6c50-4e7e-a7df-625224efe8e8";
const permissionAskedKey = "ghostmark_notification_permission_asked";

Notifications.setNotificationHandler({
  handleNotification: async () => ({ shouldPlaySound: false, shouldSetBadge: false, shouldShowBanner: true, shouldShowList: true }),
});

export type NotificationSetup = "registered" | "denied" | "unavailable";

async function prepareAndroidChannel() {
  if (Platform.OS === "android") {
    await Notifications.setNotificationChannelAsync("ghostmark", {
      name: "GhostMark",
      importance: Notifications.AndroidImportance.DEFAULT,
      vibrationPattern: [0, 180, 90, 180],
    });
  }
}

/** El permiso o el registro nunca bloquean el juego: los avisos son solo una ayuda. */
export async function requestAndRegisterNotifications(): Promise<NotificationSetup> {
  await prepareAndroidChannel();
  let permission = await Notifications.getPermissionsAsync();
  if (!permission.granted) {
    const askedBefore = await SecureStore.getItemAsync(permissionAskedKey);
    if (askedBefore) return "denied";
    await SecureStore.setItemAsync(permissionAskedKey, "true");
    permission = await Notifications.requestPermissionsAsync();
  }
  if (!permission.granted) return "denied";
  try {
    const token = (await Notifications.getExpoPushTokenAsync({ projectId: easProjectId })).data;
    await registerNotificationDevice(token);
    await SecureStore.setItemAsync(notificationTokenStorageKey, token);
    return "registered";
  } catch {
    // La 13a.2 puede no estar desplegada aún o Expo puede no dar token en Expo Go.
    return "unavailable";
  }
}

export function listenForNotificationResponses(onOpen: (data: NotificationData) => void) {
  const handle = (response: Notifications.NotificationResponse) => {
    const data = notificationData(response.notification.request.content.data);
    if (data) onOpen(data);
  };
  const subscription = Notifications.addNotificationResponseReceivedListener(handle);
  void Notifications.getLastNotificationResponseAsync().then((response) => { if (response) handle(response); }).catch(() => undefined);
  return () => subscription.remove();
}

