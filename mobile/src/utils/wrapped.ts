import type { Wrapped } from "../types/game";

type FinalState = NonNullable<Wrapped["misCifras"]>["estadoFinal"];

const UNITS = [
  { seconds: 86_400, short: "D", one: "día", many: "días" },
  { seconds: 3_600, short: "H", one: "hora", many: "horas" },
  { seconds: 60, short: "MIN", one: "minuto", many: "minutos" },
  { seconds: 1, short: "S", one: "segundo", many: "segundos" },
] as const;

/** Un tiempo en la mayor unidad que cabe entera: «4 MIN» y «4 minutos» (R12-89, R12-90). */
export function wrappedDuration(seconds: number) {
  const safe = Math.max(0, Math.floor(seconds));
  const unit = UNITS.find((candidate) => safe >= candidate.seconds) ?? UNITS[UNITS.length - 1]!;
  const value = Math.floor(safe / unit.seconds);
  return { short: `${value} ${unit.short}`, words: `${value} ${value === 1 ? unit.one : unit.many}` };
}

/** Texto bajo el tiempo vivo de «Tus cifras», según cómo acabó el jugador (R12-89). */
export function aliveLabel(state: FinalState) {
  if (state === "VIVO") return "vivo hasta el final";
  if (state === "ELIMINADO") return "aguantaste vivo";
  return "en la partida";
}

export function wrappedAlias(value: string | null) {
  return value ?? "cuenta eliminada";
}
