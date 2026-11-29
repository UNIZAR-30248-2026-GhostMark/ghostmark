import type { Schedule, Weekday } from "../types/schedule";

type CalendarEvent = { start: Date; end: Date; weekdays: Weekday[] };

const WEEKDAYS: Record<string, Weekday> = { MO: 1, TU: 2, WE: 3, TH: 4, FR: 5 };
const SLOT_MINUTES = 30;
const FIRST_MINUTE = 8 * 60;
const LAST_MINUTE = 21 * 60;

export class IcsScheduleError extends Error {}

/** Convierte eventos recurrentes semanales de un ICS a la rejilla local de GhostMark. */
export function importIcsSchedule(source: string, now: Date = new Date()): Schedule {
  const unfolded = source.replace(/\r?\n[ \t]/g, "");
  if (!/BEGIN:VCALENDAR/i.test(unfolded) || !/END:VCALENDAR/i.test(unfolded)) {
    throw new IcsScheduleError("El fichero no es un calendario .ics válido.");
  }

  const events = unfolded.match(/BEGIN:VEVENT[\s\S]*?END:VEVENT/gi) ?? [];
  if (!events.length) throw new IcsScheduleError("El calendario no contiene clases.");

  const selected = new Set<string>();
  let weeklyEvents = 0;
  for (const event of events) {
    const parsed = parseWeeklyEvent(event, now);
    if (!parsed) continue;
    weeklyEvents += 1;
    addEventSlots(parsed, selected);
  }

  if (!weeklyEvents || !selected.size) {
    throw new IcsScheduleError("El calendario no contiene clases semanales de lunes a viernes dentro del horario de la rejilla.");
  }

  return {
    franjas: Array.from(selected)
      .map((key) => {
        const [dayText, minuteText] = key.split("-");
        return { dia: Number(dayText) as Weekday, horaInicio: formatTime(Number(minuteText)) };
      })
      .sort((left, right) => left.dia - right.dia || left.horaInicio.localeCompare(right.horaInicio)),
  };
}

function parseWeeklyEvent(event: string, now: Date): CalendarEvent | undefined {
  const startValue = propertyValue(event, "DTSTART");
  const endValue = propertyValue(event, "DTEND");
  const recurrence = propertyValue(event, "RRULE");
  if (!startValue || !endValue || !recurrence || !/FREQ=WEEKLY(?:;|$)/i.test(recurrence)) return undefined;

  const start = parseIcsDate(startValue);
  const end = parseIcsDate(endValue);
  if (!start || !end || end.getTime() <= start.getTime()) return undefined;
  // Una asignatura de un cuatrimestre ya terminado no entra en la rejilla (R12-64).
  const until = recurrence.match(/(?:^|;)UNTIL=([^;]+)/i)?.[1];
  const untilDate = until ? parseIcsDate(/T/i.test(until) ? until : `${until}T235959`) : undefined;
  if (untilDate && untilDate.getTime() < now.getTime()) return undefined;

  const byDay = recurrence.match(/(?:^|;)BYDAY=([^;]+)/i)?.[1];
  const weekdays = (byDay ? byDay.split(",") : [toIcsWeekday(start)])
    .map((value) => WEEKDAYS[value.replace(/^[+-]?\d+/, "").toUpperCase()])
    .filter((day): day is Weekday => day !== undefined);
  return weekdays.length ? { start, end, weekdays } : undefined;
}

function propertyValue(event: string, property: string) {
  const match = event.match(new RegExp(`^${property}(?:;[^:]*)?:(.+)$`, "im"));
  return match?.[1]?.trim();
}

function parseIcsDate(value: string) {
  const match = value.match(/^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})?(Z)?$/);
  if (!match) return undefined;
  const [, year, month, day, hour, minute, second = "00", utc] = match;
  if (!year || !month || !day || !hour || !minute) return undefined;
  const date = utc
    ? new Date(Date.UTC(Number(year), Number(month) - 1, Number(day), Number(hour), Number(minute), Number(second)))
    : new Date(Number(year), Number(month) - 1, Number(day), Number(hour), Number(minute), Number(second));
  return Number.isNaN(date.getTime()) ? undefined : date;
}

function toIcsWeekday(date: Date) {
  return ["SU", "MO", "TU", "WE", "TH", "FR", "SA"][date.getDay()] ?? "";
}

function addEventSlots(event: CalendarEvent, selected: Set<string>) {
  const startsAt = event.start.getHours() * 60 + event.start.getMinutes();
  const endsAt = event.end.getHours() * 60 + event.end.getMinutes();
  // Se marca toda franja que toque la clase: 9:15-10:45 ocupa de 9:00 a 11:00 (R12-63).
  const first = Math.max(FIRST_MINUTE, Math.floor(startsAt / SLOT_MINUTES) * SLOT_MINUTES);
  const last = Math.min(LAST_MINUTE, Math.ceil(endsAt / SLOT_MINUTES) * SLOT_MINUTES);
  for (const day of event.weekdays) {
    for (let minute = first; minute < last; minute += SLOT_MINUTES) selected.add(`${day}-${minute}`);
  }
}

function formatTime(minutes: number) {
  return `${String(Math.floor(minutes / 60)).padStart(2, "0")}:${String(minutes % 60).padStart(2, "0")}`;
}
