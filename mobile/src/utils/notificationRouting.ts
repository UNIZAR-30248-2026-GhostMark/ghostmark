export const notificationKinds = [
  "PARTIDA_ARRANCADA",
  "PARTIDA_CANCELADA",
  "DISPUTA_BLOQUEA_CAZADOR",
  "CAZADOR_PUEDE_ELIMINAR",
  "DISPUTA_PENDIENTE_MASTER",
  "DISPUTA_ARBITRO_SORTEADO",
  "DISPUTA_RESUELTA",
  "OBJETIVO_O_MISION_CAMBIADA",
  "MISIONES_IA_PENDIENTES",
  "JUGADOR_EXPULSADO",
  "REPORTE_RECIBIDO",
  "PARTIDA_CERRADA",
  "OBJETIVO_NO_DISPONIBLE",
  "OBJETIVO_DISPONIBLE",
  "PLAZO_DISPUTA_PROXIMO",
] as const;

export type NotificationKind = (typeof notificationKinds)[number];

export type NotificationData = {
  tipo: NotificationKind;
  partidaId?: string;
  disputaId?: string;
};

export type NotificationDestination =
  | { screen: "Home" }
  | { screen: "GameEnded"; gameId: string }
  | { screen: "GameTab"; gameId: string }
  | { screen: "MissionCard"; gameId: string }
  | { screen: "DisputeList"; gameId: string }
  | { screen: "Dispute"; gameId: string; disputeId: string };

export function notificationData(value: unknown): NotificationData | undefined {
  if (!value || typeof value !== "object") return undefined;
  const data = value as Record<string, unknown>;
  if (typeof data.tipo !== "string" || !notificationKinds.includes(data.tipo as NotificationKind)) return undefined;
  return {
    tipo: data.tipo as NotificationKind,
    partidaId: typeof data.partidaId === "string" ? data.partidaId : undefined,
    disputaId: typeof data.disputaId === "string" ? data.disputaId : undefined,
  };
}

export function notificationDestination(data: NotificationData): NotificationDestination {
  if (!data.partidaId) return { screen: "Home" };
  if (data.tipo === "JUGADOR_EXPULSADO") return { screen: "Home" };
  if (data.tipo === "PARTIDA_CERRADA") return { screen: "GameEnded", gameId: data.partidaId };
  if (data.tipo === "OBJETIVO_DISPONIBLE") return { screen: "MissionCard", gameId: data.partidaId };
  if (data.disputaId) return { screen: "Dispute", gameId: data.partidaId, disputeId: data.disputaId };
  if (data.tipo.includes("DISPUTA") || data.tipo === "PLAZO_DISPUTA_PROXIMO") {
    return { screen: "DisputeList", gameId: data.partidaId };
  }
  return { screen: "GameTab", gameId: data.partidaId };
}

