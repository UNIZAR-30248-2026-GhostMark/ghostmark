/** Quien invita; si el máster borró su cuenta, el servidor devuelve null (criterio 4 de la PBI 15). */
export function inviterLabel(alias: string | null) {
  return alias ?? "cuenta eliminada";
}

export function dateRange(start: string, end: string) {
  const format = (value: string) => new Date(value).toLocaleDateString("es-ES", { day: "numeric", month: "short" });
  return `${format(start)} – ${format(end)}`;
}

export function memberLabel(count: number) {
  return `${count} ${count === 1 ? "inscrito" : "inscritos"}`;
}
