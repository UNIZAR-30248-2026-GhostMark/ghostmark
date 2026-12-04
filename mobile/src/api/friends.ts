import { request } from "./client";

export type Friend = { alias: string };

const friendsPath = "/api/v1/cuentas/yo/amigos";

export function getMyFriends() {
  return request<Friend[]>(friendsPath);
}

export function addFriend(alias: string) {
  return request<Friend>(friendsPath, { method: "POST", body: { alias } });
}

export function removeFriend(alias: string) {
  return request<void>(`${friendsPath}/${encodeURIComponent(alias)}`, { method: "DELETE" });
}

export function inviteFriends(gameId: string, aliases: string[]) {
  return request<void>(`/api/v1/partidas/${encodeURIComponent(gameId)}/invitaciones`, {
    method: "POST",
    body: { aliases },
  });
}
