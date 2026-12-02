import { request } from "./client";
import type { AiMission, AiMissionStatus, Dispute, DisputeType, Game, GameConfiguration, GameSummary, MissionBatch, MissionType, PublicGame, Report, ReportType, SafeZone, Wrapped } from "../types/game";
import type { ZoneResult } from "../utils/zoneCheck";

export type GameInvitation = {
  id: string;
  nombre: string;
  aliasInvitante: string | null;
  codigoInvitacion: string;
  inicioEn: string;
  finEn: string;
  numInscritos: number;
  creadaEn: string;
};

export type MissionCard = {
  estado: "VIVO" | "ELIMINADO";
  aliasObjetivo: string | null;
  mision: string | null;
  eliminaciones: number;
  /** Códigos que puede probar antes del bloqueo (3, 2 o 1); nulo si está eliminado o sin objetivo. */
  intentosRestantes: number | null;
  /** Hasta cuándo no puede eliminar tras 3 fallos seguidos; nulo si no está bloqueado. */
  bloqueadoHasta: string | null;
  /** El horario lectivo impide eliminar temporalmente, sin revelar el horario de nadie. */
  noDisponible?: { motivo: "CAZADOR" | "OBJETIVO"; disponibleEn: string } | null;
  bloqueadoPorDisputa: boolean;
  disputarHasta: string | null;
  disputaAbierta: boolean;
  disputasPorArbitrar: number;
};

export type LifeCode = {
  codigo: string;
  caducaEn: string;
};

export type FeedEntry = {
  tipo: "ELIMINACION" | "ANULACION" | "ABANDONO" | "EXPULSION";
  alias: string | null;
  ocurridoEn: string;
};

export type EliminationResult = {
  aliasVictima: string | null;
  carta: MissionCard;
};

export function createGame(configuration: GameConfiguration) {
  return request<Game>("/api/v1/partidas", { body: configuration, method: "POST" });
}

export function changeMissionType(gameId: string, tipoMisiones: MissionType) {
  return request<Game>(`/api/v1/partidas/${encodeURIComponent(gameId)}`, { body: { tipoMisiones }, method: "PATCH" });
}

export function getMyGames() {
  return request<GameSummary[]>("/api/v1/cuentas/yo/partidas");
}

/** Invitaciones todavía válidas: el servidor excluye partidas que ya no admiten inscripción. */
export function getMyInvitations() {
  return request<GameInvitation[]>("/api/v1/cuentas/yo/invitaciones");
}

export function getWrapped(gameId: string) {
  return request<Wrapped>(`/api/v1/partidas/${encodeURIComponent(gameId)}/wrapped`);
}

export function startGame(gameId: string) {
  return request<GameSummary>(`/api/v1/partidas/${encodeURIComponent(gameId)}/arranque`, { method: "POST" });
}

export function closeGame(gameId: string) {
  return request<GameSummary>(`/api/v1/partidas/${encodeURIComponent(gameId)}/cierre`, { method: "POST" });
}

export function abandonGame(gameId: string) {
  return request<void>(`/api/v1/partidas/${encodeURIComponent(gameId)}/abandono`, { method: "POST" });
}

export function expelPlayer(gameId: string, inscriptionId: string) {
  return request<void>(`/api/v1/partidas/${encodeURIComponent(gameId)}/expulsiones`, { body: { inscripcionId: inscriptionId }, method: "POST" });
}

export function getGameByCode(code: string) {
  return request<PublicGame>(`/api/v1/partidas/codigo/${encodeURIComponent(code)}`);
}

export function getMyMissionCard(gameId: string) {
  return request<MissionCard>(`/api/v1/partidas/${encodeURIComponent(gameId)}/yo/carta`);
}

export function getMyLifeCode(gameId: string) {
  return request<LifeCode>(`/api/v1/partidas/${encodeURIComponent(gameId)}/yo/codigo`);
}

// Solo viaja el resultado de zona, nunca la posición (diseño de la 10b).
export function eliminateTarget(gameId: string, codigo: string, resultadoZona: ZoneResult) {
  return request<EliminationResult>(`/api/v1/partidas/${encodeURIComponent(gameId)}/eliminaciones`, {
    body: { codigo, resultadoZona },
    method: "POST",
  });
}

export function getDisputes(gameId: string) {
  return request<Dispute[]>(`/api/v1/partidas/${encodeURIComponent(gameId)}/disputas`);
}

export function getDispute(gameId: string, disputeId: string) {
  return request<Dispute>(`/api/v1/partidas/${encodeURIComponent(gameId)}/disputas/${encodeURIComponent(disputeId)}`);
}

export function openDispute(gameId: string, tipo: DisputeType, texto: string) {
  return request<Dispute>(`/api/v1/partidas/${encodeURIComponent(gameId)}/disputas`, { body: { tipo, texto }, method: "POST" });
}

export function answerDispute(gameId: string, disputeId: string, texto: string) {
  return request<Dispute>(`/api/v1/partidas/${encodeURIComponent(gameId)}/disputas/${encodeURIComponent(disputeId)}/respuesta`, { body: { texto }, method: "POST" });
}

export function decideDispute(gameId: string, disputeId: string, razon: "CAZADOR" | "VICTIMA") {
  return request<Dispute>(`/api/v1/partidas/${encodeURIComponent(gameId)}/disputas/${encodeURIComponent(disputeId)}/decision`, { body: { razon }, method: "POST" });
}

export function requestAiMissionBatch(gameId: string, contexto: string) {
  return request<MissionBatch>(`/api/v1/partidas/${encodeURIComponent(gameId)}/misiones-ia/tandas`, { body: { contexto }, method: "POST" });
}

export function reviewAiMission(gameId: string, missionId: string, estado: Extract<AiMissionStatus, "APROBADA" | "RECHAZADA">) {
  return request<AiMission>(`/api/v1/partidas/${encodeURIComponent(gameId)}/misiones-ia/${encodeURIComponent(missionId)}`, { body: { estado }, method: "PATCH" });
}

export function getFeed(gameId: string) {
  return request<FeedEntry[]>(`/api/v1/partidas/${encodeURIComponent(gameId)}/feed`);
}

export function getSafeZones(gameId: string) {
  return request<{ zonas: SafeZone[] }>(`/api/v1/partidas/${encodeURIComponent(gameId)}/zonas`);
}

export function saveSafeZones(gameId: string, zonas: SafeZone[]) {
  return request<{ zonas: SafeZone[] }>(`/api/v1/partidas/${encodeURIComponent(gameId)}/zonas`, { body: { zonas }, method: "PUT" });
}

// 12b: reportar la propia misión o a otro jugador; el máster ve la lista y la marca como vista.
export function sendReport(gameId: string, tipo: ReportType, texto: string, inscripcionId?: string) {
  return request<Report>(`/api/v1/partidas/${encodeURIComponent(gameId)}/reportes`, { body: tipo === "JUGADOR" ? { tipo, inscripcionId, texto } : { tipo, texto }, method: "POST" });
}

export function getReports(gameId: string) {
  return request<Report[]>(`/api/v1/partidas/${encodeURIComponent(gameId)}/reportes`);
}

export function markReportsSeen(gameId: string) {
  return request<void>(`/api/v1/partidas/${encodeURIComponent(gameId)}/reportes/vistos`, { method: "POST" });
}
