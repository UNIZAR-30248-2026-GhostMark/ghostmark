// 12b.2: reportar la misión propia o a un jugador, y la lista de reportes del máster con su contador.
// Los assert comparan solo booleanos, números y textos: nunca nodos del árbol.
const assert = require('node:assert/strict');
const { afterEach, test } = require('@jest/globals');
const { loadSource } = require('./load-source.cjs');
const React = require('react');
const { act, create } = require('react-test-renderer');

global.IS_REACT_ACT_ENVIRONMENT = true;

function load(file, imports = {}) {
  return loadSource('src/' + file, (id) => {
    if (id in imports) return imports[id];
    if (id.endsWith('.png')) return 1;
    return require(id);
  });
}

class ApiError extends Error { constructor(message, status = 409, code) { super(message); this.status = status; this.code = code; } }
const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Modal: 'Modal', Pressable: 'Pressable', ScrollView: 'ScrollView', Text: 'Text', TextInput: 'TextInput', View: 'View',
  StyleSheet: { create: (styles) => styles }, useWindowDimensions: () => ({ height: 780, width: 360 }),
};
const gameDate = load('utils/gameDate.ts');
const report = load('utils/report.ts', { './gameDate': gameDate });
const common = {
  'react-native': native,
  'react-native-svg': { __esModule: true, default: 'Svg', Line: 'Line' },
  '@expo/vector-icons': { Ionicons: 'Ionicons' },
  '../api/client': { ApiError },
  '../api/auth': { getCurrentAccount: () => ({ alias: 'imad' }) },
  '../components/PrimaryButton': { PrimaryButton: (props) => React.createElement('PrimaryButton', props) },
  '../components/Screen': { Screen: 'Screen' },
  '../theme/bangers': { bangers: () => ({}) },
  '../theme/colors': { colors: {} },
  '../utils/report': report,
};

let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; });
const mount = async (component, props) => act(async () => { tree = create(React.createElement(component, props)); });
const textOf = (node) => [node.props.children].flat().join('');
const texts = () => tree.root.findAllByType('Text').map(textOf).join(' | ');
const pressableWith = (text) => tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((child) => textOf(child) === text));
const press = (text) => act(async () => pressableWith(text).props.onPress());
const submit = () => act(async () => tree.root.findByType('PrimaryButton').props.onPress());
const type = (value) => act(async () => tree.root.findByType('TextInput').props.onChangeText(value));
const nav = () => ({ calls: [], navigate(...args) { this.calls.push(['navigate', ...args]); }, goBack() { this.calls.push(['back']); }, replace() {} });

const players = [
  { id: 'i-imad', alias: 'imad', esMaster: false, estado: 'VIVO' },
  { id: 'i-master', alias: 'alejo', esMaster: true, estado: 'VIVO' },
  { id: 'i-ana', alias: 'ana', esMaster: false, estado: 'VIVO' },
  { id: 'i-luis', alias: 'luis', esMaster: false, estado: 'ELIMINADO' },
];

function reportScreen({ mission = 'Que te pida un boli', sendError } = {}) {
  const sent = [];
  const { ReportScreen } = load('screens/ReportScreen.tsx', { ...common,
    '../api/inscription': { getPlayers: async () => players },
    '../api/game': {
      getMyMissionCard: async () => { if (mission === null) throw new ApiError('Has abandonado la partida', 409, 'JUGADOR_FUERA'); return { mision: mission }; },
      sendReport: async (...args) => { if (sendError) throw sendError; sent.push(args); return { id: 'r1' }; },
    },
  });
  return { ReportScreen, sent };
}

test('un reporte admite 280 caracteres, como el servidor', () => {
  assert.equal(report.REPORT_MAX_LENGTH, 280);
});

test('a quién se puede reportar: a otros jugadores en cualquier estado, nunca al máster ni a uno mismo (R12-73)', () => {
  assert.deepEqual(report.reportablePlayers(players, 'imad').map((player) => player.alias), ['ana', 'luis']);
});

test('no se envía sin elegir qué se reporta, sin jugador o sin texto', () => {
  assert.equal(report.reportProblem(undefined, undefined, 'algo'), 'Elige si reportas tu misión o a un jugador.');
  assert.equal(report.reportProblem('JUGADOR', undefined, 'algo'), 'Elige a qué jugador reportas.');
  assert.equal(report.reportProblem('MISION', undefined, '   '), 'Cuenta qué ha pasado para que el máster pueda decidir.');
  assert.equal(report.reportProblem('MISION', undefined, 'Pide entrar en un aula con clase.') === undefined, true);
});

test('reportar mi misión envía el tipo MISION y el texto sin espacios de los extremos (criterio 1)', async () => {
  const { ReportScreen, sent } = reportScreen();
  const navigation = nav();
  await mount(ReportScreen, { navigation, route: { params: { gameId: 'p1' } } });
  await press('MI MISIÓN');
  assert.match(texts(), /Tu misión \| Que te pida un boli/);
  await type('  Pide entrar en un aula con clase.  ');
  await submit();
  assert.deepEqual(sent, [['p1', 'MISION', 'Pide entrar en un aula con clase.', undefined]]);
  assert.match(texts(), /REPORTE ENVIADO/);
  await act(async () => tree.root.findByType('PrimaryButton').props.onPress());
  assert.deepEqual(navigation.calls, [['back']]);
});

test('reportar a un jugador lista solo a los demás jugadores y envía su inscripción', async () => {
  const { ReportScreen, sent } = reportScreen();
  await mount(ReportScreen, { navigation: nav(), route: { params: { gameId: 'p1' } } });
  await press('UN JUGADOR');
  assert.equal(texts().includes('alejo'), false, 'el máster no sale');
  assert.equal(texts().includes('| imad |'), false, 'uno mismo no sale');
  await submit();
  assert.match(texts(), /Elige a qué jugador reportas\./);
  await press('luis');
  await type('Se ríe de los que elimina.');
  await submit();
  assert.deepEqual(sent, [['p1', 'JUGADOR', 'Se ríe de los que elimina.', 'i-luis']]);
});

test('sin misión (fuera de la partida, eliminado o único vivo) solo se puede reportar a un jugador', async () => {
  const { ReportScreen } = reportScreen({ mission: null });
  await mount(ReportScreen, { navigation: nav(), route: { params: { gameId: 'p1' } } });
  assert.equal(pressableWith('MI MISIÓN').props.disabled, true);
  assert.match(texts(), /Ahora no tienes misión: solo puedes reportar a un jugador\./);
});

test('si el servidor rechaza el reporte, se ve su mensaje y no se da por enviado', async () => {
  const { ReportScreen } = reportScreen({ sendError: new ApiError('No tienes misión que reportar', 409, 'SIN_MISION') });
  await mount(ReportScreen, { navigation: nav(), route: { params: { gameId: 'p1' } } });
  await press('MI MISIÓN');
  await type('No se puede hacer.');
  await submit();
  assert.match(texts(), /No tienes misión que reportar/);
  assert.equal(texts().includes('REPORTE ENVIADO'), false);
});

const reports = [
  { id: 'r2', tipo: 'JUGADOR', aliasAutor: null, aliasReportado: 'luis', mision: null, origenMision: null, texto: 'Insulta en el grupo.', creadoEn: '2026-12-02T11:30:00Z', visto: false },
  { id: 'r1', tipo: 'MISION', aliasAutor: 'ana', aliasReportado: null, mision: 'Que te cante una canción', origenMision: 'BIBLIOTECA', texto: 'Da vergüenza en clase.', creadoEn: '2026-12-01T09:00:00Z', visto: true },
];

function reportList(items) {
  let seen = 0;
  const { ReportListScreen } = load('screens/ReportListScreen.tsx', { ...common,
    '../api/game': { getReports: async () => items, markReportsSeen: async () => { seen += 1; } },
  });
  return { ReportListScreen, seen: () => seen };
}

test('el máster ve cada reporte con su tipo, sobre qué es, el texto y quién lo envió (criterios 1 y 2)', async () => {
  const { ReportListScreen, seen } = reportList(reports);
  await mount(ReportListScreen, { navigation: nav(), route: { params: { gameId: 'p1' } } });
  const all = texts();
  assert.match(all, /JUGADOR \| NUEVO \| Sobre luis \| Insulta en el grupo\. \| De cuenta eliminada · /);
  assert.match(all, /MISIÓN DE LA BIBLIOTECA \| Que te cante una canción \| Da vergüenza en clase\. \| De ana · /);
  assert.equal(seen(), 1, 'abrir la lista la marca como vista (R12-75)');
});

test('si todos estaban vistos, abrir la lista no vuelve a marcarlos', async () => {
  const { ReportListScreen, seen } = reportList([reports[1]]);
  await mount(ReportListScreen, { navigation: nav(), route: { params: { gameId: 'p1' } } });
  assert.equal(seen(), 0);
  assert.equal(texts().includes('NUEVO'), false);
});

function gameTab(game) {
  const { GameTabScreen } = load('screens/GameTabScreen.tsx', { ...common,
    '@react-navigation/native': { useIsFocused: () => true },
    '../api/game': { getMyGames: async () => [game], closeGame: async () => game, getDisputes: async () => [], getSafeZones: async () => ({ zonas: [] }) },
    '../api/inscription': { getPlayers: async () => players },
    '../components/ConfirmDialog': { ConfirmDialog: 'ConfirmDialog' },
    '../components/MapZones': { MapZones: 'MapZones' },
  });
  return GameTabScreen;
}
const inPlay = (fields) => ({ id: 'p1', nombre: 'Killer EINA', estado: 'EN_JUEGO', inicioEn: '2026-12-01T09:00:00+01:00', finEn: '2026-12-08T21:00:00+01:00', numInscritos: 4, motivoCancelacion: null, resultado: null, disputasPorArbitrar: 0, ...fields });

test('el contador «Reportes» del máster marca los no vistos y, al tocarlo, abre la lista y vuelve a 0', async () => {
  const GameTabScreen = gameTab(inPlay({ soyMaster: true, soyJugador: false, reportesSinVer: 3 }));
  const navigation = nav();
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.match(texts(), /0 \| Disputas \| 3 \| Reportes/);
  await act(async () => tree.root.findAllByType('Pressable').find((node) => node.props.accessibilityLabel === 'Ver reportes: 3 sin ver').props.onPress());
  assert.deepEqual(navigation.calls, [['navigate', 'ReportList', { gameId: 'p1' }]]);
  assert.match(texts(), /0 \| Disputas \| 0 \| Reportes/);
  assert.equal(pressableWith('REPORTAR') === undefined, true, 'el máster que no juega no reporta (R12-74)');
});

test('un jugador tiene «Reportar» y lleva a la pantalla de reportar', async () => {
  const GameTabScreen = gameTab(inPlay({ soyMaster: false, soyJugador: true }));
  const navigation = nav();
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  await press('REPORTAR');
  assert.deepEqual(navigation.calls, [['navigate', 'Report', { gameId: 'p1' }]]);
});
