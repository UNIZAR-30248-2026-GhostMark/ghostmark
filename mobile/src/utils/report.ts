import type { Report, ReportType } from "../types/game";
import type { Player } from "../types/inscription";
import { formatGameDate } from "./gameDate";

export const REPORT_MAX_LENGTH = 280;

/** A quién se puede reportar: otro jugador de la partida, en cualquier estado, nunca el máster (R12-73, B27). */
export function reportablePlayers(players: Player[], currentAlias?: string | null) {
  return players.filter((player) => !player.esMaster && !(currentAlias && player.alias === currentAlias));
}

/** Mensaje que impide enviar el reporte, o undefined si se puede enviar. */
export function reportProblem(tipo: ReportType | undefined, playerId: string | undefined, texto: string) {
  if (!tipo) return "Elige si reportas tu misión o a un jugador.";
  if (tipo === "JUGADOR" && !playerId) return "Elige a qué jugador reportas.";
  if (!texto.trim()) return "Cuenta qué ha pasado para que el máster pueda decidir.";
  if (texto.trim().length > REPORT_MAX_LENGTH) return `Como mucho ${REPORT_MAX_LENGTH} caracteres.`;
  return undefined;
}

/** Título de un reporte en la lista del máster. */
export function reportHeading(report: Report) {
  if (report.tipo === "MISION") return report.mision ?? "Misión";
  return `Sobre ${report.aliasReportado ?? "cuenta eliminada"}`;
}

/** Etiqueta del tipo: de dónde sale la misión o «Jugador». */
export function reportLabel(report: Report) {
  if (report.tipo === "JUGADOR") return "JUGADOR";
  return report.origenMision === "IA" ? "MISIÓN DE IA" : "MISIÓN DE LA BIBLIOTECA";
}

/** Quién lo envió y cuándo. */
export function reportMeta(report: Report) {
  return `De ${report.aliasAutor ?? "cuenta eliminada"} · ${formatGameDate(report.creadoEn)}`;
}
