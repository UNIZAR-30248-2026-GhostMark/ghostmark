/* global __dirname */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const ts = require('typescript');

function loadIcs() {
  const source = fs.readFileSync(path.join(__dirname, '../src/utils/icsSchedule.ts'), 'utf8');
  const code = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS } }).outputText;
  const module = { exports: {} };
  new Function('require', 'module', 'exports', code)((id) => {
    if (id === '../types/schedule') return {};
    return require(id);
  }, module, module.exports);
  return module.exports;
}

const { IcsScheduleError, importIcsSchedule } = loadIcs();
const calendar = (events) => `BEGIN:VCALENDAR\nVERSION:2.0\n${events}\nEND:VCALENDAR`;
const weeklyEvent = (extra = '') => `BEGIN:VEVENT\nDTSTART;TZID=Europe/Madrid:20261207T090000\nDTEND;TZID=Europe/Madrid:20261207T103000\nRRULE:FREQ=WEEKLY;BYDAY=MO,WE\n${extra}END:VEVENT`;

test('importa las clases semanales ICS a franjas editables de media hora', () => {
  assert.deepEqual(importIcsSchedule(calendar(weeklyEvent())).franjas, [
    { dia: 1, horaInicio: '09:00' }, { dia: 1, horaInicio: '09:30' }, { dia: 1, horaInicio: '10:00' },
    { dia: 3, horaInicio: '09:00' }, { dia: 3, horaInicio: '09:30' }, { dia: 3, horaInicio: '10:00' },
  ]);
});

test('acepta eventos recurrentes sin BYDAY usando el día de DTSTART y pliega líneas ICS', () => {
  const result = importIcsSchedule(calendar(`BEGIN:VEVENT\nDTSTART:20261208T153000\nDTEND:20261208T170000\nRRULE:FREQ=WEEKLY;COUNT=\n 12\nEND:VEVENT`));
  assert.deepEqual(result.franjas, [
    { dia: 2, horaInicio: '15:30' }, { dia: 2, horaInicio: '16:00' }, { dia: 2, horaInicio: '16:30' },
  ]);
});

test('acepta el formato CRLF y TZID de un exportador de calendario habitual', () => {
  const exported = calendar(weeklyEvent()).replace(/\n/g, '\r\n');
  assert.equal(importIcsSchedule(exported).franjas.length, 6);
});

test('rechaza un fichero que no es ICS o que no contiene clases semanales válidas', () => {
  assert.throws(() => importIcsSchedule('no es un calendario'), { message: 'El fichero no es un calendario .ics válido.' });
  assert.throws(() => importIcsSchedule(weeklyEvent()), { message: 'El fichero no es un calendario .ics válido.' }, 'un evento suelto sin VCALENDAR no vale');
  assert.throws(() => importIcsSchedule(calendar('BEGIN:VEVENT\nDTSTART:20261207T090000\nDTEND:20261207T100000\nRRULE:FREQ=DAILY\nEND:VEVENT')), IcsScheduleError, 'solo cuentan las series semanales');
  assert.throws(() => importIcsSchedule(calendar('BEGIN:VEVENT\nDTSTART:20261207T090000\nDTEND:20261207T100000\nEND:VEVENT')), IcsScheduleError);
});

test('marca toda franja de media hora que toque la clase (R12-63)', () => {
  const result = importIcsSchedule(calendar('BEGIN:VEVENT\nDTSTART:20261207T091500\nDTEND:20261207T104500\nRRULE:FREQ=WEEKLY;BYDAY=MO\nEND:VEVENT'));
  assert.deepEqual(result.franjas.map((slot) => slot.horaInicio), ['09:00', '09:30', '10:00', '10:30']);
});

test('no importa las asignaturas cuya serie ya terminó (R12-64)', () => {
  const ended = 'BEGIN:VEVENT\nDTSTART:20260914T090000\nDTEND:20260914T100000\nRRULE:FREQ=WEEKLY;BYDAY=MO;UNTIL=20270120T225959Z\nEND:VEVENT';
  const current = 'BEGIN:VEVENT\nDTSTART:20270201T160000\nDTEND:20270201T170000\nRRULE:FREQ=WEEKLY;BYDAY=TU;UNTIL=20270530\nEND:VEVENT';
  const february = new Date(Date.UTC(2027, 1, 10, 12));
  assert.deepEqual(importIcsSchedule(calendar(`${ended}\n${current}`), february).franjas, [
    { dia: 2, horaInicio: '16:00' }, { dia: 2, horaInicio: '16:30' },
  ]);
  assert.throws(() => importIcsSchedule(calendar(ended), february), IcsScheduleError, 'si solo hay asignaturas terminadas, error y la rejilla no cambia');
  assert.equal(importIcsSchedule(calendar(ended), new Date(Date.UTC(2026, 10, 30, 12))).franjas.length, 2, 'antes del fin sí se importa');
});

test('la pantalla de horario ofrece importar ICS antes de guardar en todos los flujos', () => {
  const screen = fs.readFileSync(path.join(__dirname, '../src/screens/ScheduleScreen.tsx'), 'utf8');
  assert.match(screen, /import \{ File \} from "expo-file-system"/);
  assert.match(screen, /File\.pickFileAsync/);
  assert.match(screen, /mimeTypes: "\*\/\*"/);
  assert.match(screen, /IMPORTAR CALENDARIO \(\.ICS\)/);
  assert.match(screen, /setSelectedSlots\(scheduleToSelectedSlots\(importIcsSchedule\(contents\)\)\)/);
});
