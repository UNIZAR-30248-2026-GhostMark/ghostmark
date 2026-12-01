/* global __dirname */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const ts = require('typescript');

function loadHome() {
  const source = fs.readFileSync(path.join(__dirname, '../src/screens/HomeScreen.tsx'), 'utf8');
  const code = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS, jsx: ts.JsxEmit.ReactJSX, esModuleInterop: true } }).outputText;
  const module = { exports: {} };
  new Function('require', 'module', 'exports', code)((id) => {
    if (id === '@expo/vector-icons') return { Ionicons: 'Ionicons' };
    if (id === '@react-navigation/native') return { useIsFocused: () => true };
    if (id === 'react-native-svg') return { __esModule: true, default: 'Svg', Line: 'Line' };
    if (id === 'react-native') return { ActivityIndicator: 'ActivityIndicator', Image: 'Image', Pressable: 'Pressable', ScrollView: 'ScrollView', StyleSheet: { create: (styles) => styles }, Text: 'Text', View: 'View' };
    if (id === '../api/game') return { getMyGames: async () => [] };
    if (id === '../components/PrimaryButton') return { PrimaryButton: 'PrimaryButton' };
    if (id === '../components/Screen') return { Screen: 'Screen' };
    if (id === '../theme/colors') return { colors: {} };
    if (id === '../theme/bangers') return { bangers: () => ({}) };
    if (id === '../utils/gameDate') return { formatGameDate: () => '' };
    if (id === '../utils/gameResult') return { resultSentence: () => '' };
    if (id === '../utils/serverWakeup') return { serverWakeupMessage: '', useServerWakeupNotice: () => false };
    return require(id);
  }, module, module.exports);
  return module.exports;
}

const { selectHomeGames } = loadHome();
const game = (id, estado) => ({ id, estado, nombre: id, inicioEn: '2026-11-01T10:00:00Z', finEn: '2026-11-02T10:00:00Z', numInscritos: 1 });

test('Inicio destaca una partida en juego aunque una cancelada llegue antes', () => {
  const cancelled = game('cancelada', 'CANCELADA');
  const active = game('en-juego', 'EN_JUEGO');
  const waiting = game('inscripcion', 'EN_INSCRIPCION');

  const selected = selectHomeGames([cancelled, waiting, active]);

  assert.equal(selected.featuredGame, active);
  assert.deepEqual(selected.otherGames, [waiting, cancelled]);
});

test('Inicio no muestra una cancelada como tarjeta grande si existe otra partida abierta', () => {
  const cancelled = game('cancelada', 'CANCELADA');
  const waiting = game('inscripcion', 'EN_INSCRIPCION');

  const selected = selectHomeGames([cancelled, waiting]);

  assert.equal(selected.featuredGame, waiting);
  assert.deepEqual(selected.otherGames, [cancelled]);
});

test('Inicio coloca las demás partidas en juego antes que las cerradas', () => {
  const featured = game('destacada', 'EN_JUEGO');
  const closed = game('cerrada', 'CERRADA');
  const alsoActive = game('sigue-en-juego', 'EN_JUEGO');

  const selected = selectHomeGames([featured, closed, alsoActive]);

  assert.equal(selected.featuredGame, featured);
  assert.deepEqual(selected.otherGames, [alsoActive, closed]);
});

test('Inicio respeta en cada grupo el orden del servidor, no la fecha de inicio (R12-50)', () => {
  // El servidor manda primero la partida a la que el jugador se unió o que creó más tarde.
  const joinedToday = { ...game('biblioteca', 'EN_JUEGO'), inicioEn: '2026-12-02T10:00:00Z' };
  const joinedLastWeek = { ...game('eina', 'EN_JUEGO'), inicioEn: '2026-12-05T10:00:00Z' };
  const joinedBefore = { ...game('campus', 'EN_JUEGO'), inicioEn: '2026-12-09T10:00:00Z' };

  const selected = selectHomeGames([joinedToday, joinedLastWeek, joinedBefore]);

  assert.equal(selected.featuredGame, joinedToday, 'la última a la que se unió ocupa la tarjeta grande');
  assert.deepEqual(selected.otherGames, [joinedLastWeek, joinedBefore]);
});

test('Inicio pone en grande la partida en inscripción antes que una cerrada (R11-23)', () => {
  const closed = game('cerrada', 'CERRADA');
  const waiting = game('inscripcion', 'EN_INSCRIPCION');
  const cancelled = game('cancelada', 'CANCELADA');

  assert.equal(selectHomeGames([closed, cancelled, waiting]).featuredGame, waiting);
  assert.equal(selectHomeGames([cancelled, closed]).featuredGame, closed, 'sin activas, la cerrada');
  assert.equal(selectHomeGames([cancelled]).featuredGame, undefined, 'una cancelada nunca');
});
