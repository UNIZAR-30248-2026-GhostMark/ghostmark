const assert = require('node:assert/strict');
const { loadSource } = require('./load-source.cjs');
const { afterEach, test } = require('@jest/globals');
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

class ApiError extends Error { constructor(message, status = 400, code) { super(message); this.status = status; this.code = code; this.fieldErrors = []; } }
class AnimatedValue { constructor(value) { this.value = value; } interpolate() { return this; } }
let alerts = [];
const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Modal: 'Modal', Pressable: 'Pressable', ScrollView: 'ScrollView', Text: 'Text', View: 'View', useWindowDimensions: () => ({ height: 800 }),
  Alert: { alert: (...args) => alerts.push(args) },
  Animated: { Value: AnimatedValue, View: 'AnimatedView', timing: () => ({ start() {} }) },
  StyleSheet: { create: (styles) => styles, absoluteFillObject: {} },
};
const gameDate = load('utils/gameDate.ts');
const gameResult = load('utils/gameResult.ts');
const common = {
  'react-native': native,
  'react-native-svg': { __esModule: true, default: 'Svg', Line: 'Line' },
  '@expo/vector-icons': { Ionicons: 'Ionicons' },
  '@react-navigation/native': { useFocusEffect: (effect) => React.useEffect(effect, [effect]), useIsFocused: () => true },
  '../components/ConfirmDialog': { ConfirmDialog: 'ConfirmDialog' },
  '../api/client': { ApiError },
  '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
  '../utils/caughtSeen': { hasSeenCaught: async () => true, clearCaughtSeen: async () => {} },
  '../components/Screen': { Screen: 'Screen' },
  '../theme/bangers': { bangers: () => ({}) },
  '../theme/colors': { colors: {} },
  '../utils/gameDate': gameDate,
  '../utils/gameResult': gameResult,
  '../utils/serverWakeup': { serverWakeupMessage: '', useServerWakeupNotice: () => false },
};

const result = (tipo, aliasGanadores, eliminaciones, motivo = 'FECHA_FIN', cerradaEn = '2026-11-10T21:00:00+01:00') => ({ tipo, motivo, aliasGanadores, eliminaciones, cerradaEn });
const inPlay = { id: 'p1', nombre: 'Killer EINA', estado: 'EN_JUEGO', inicioEn: '2026-11-05T09:00:00+01:00', finEn: '2026-11-10T21:00:00+01:00', numInscritos: 7, soyMaster: true, soyJugador: false, motivoCancelacion: null, resultado: null };
const closedGame = (resultado) => ({ ...inPlay, estado: 'CERRADA', soyMaster: false, soyJugador: true, resultado });

let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; alerts = []; });
const shown = () => JSON.stringify(tree.toJSON());
const texts = () => tree.root.findAllByType('Text').map((node) => [node.props.children].flat().join('')).join(' | ');
const byLabel = (label) => tree.root.findAll((node) => node.props.accessibilityLabel === label && typeof node.props.onPress === 'function')[0];
const mount = async (component, props) => act(async () => { tree = create(React.createElement(component, props)); });

test('los textos del resultado son los de R11-6, con «cuenta eliminada» y «e» delante de «i»', () => {
  const { resultParts, resultSentence } = gameResult;
  assert.deepEqual(resultParts(result('GANADOR', ['Marta'], 4)), { title: 'Gana Marta', detail: 'con 4 eliminaciones' });
  assert.equal(resultSentence(result('GANADOR', ['Marta'], 1)), 'Gana Marta con 1 eliminación');
  assert.deepEqual(resultParts(result('SUPERVIVIENTE', ['Álex'], 2, 'ULTIMO_SUPERVIVIENTE')), { title: 'Álex', detail: 'último superviviente' });
  assert.equal(resultSentence(result('SUPERVIVIENTE', ['Álex'], 2, 'ULTIMO_SUPERVIVIENTE')), 'Álex, último superviviente');
  assert.equal(resultSentence(result('EMPATE', ['Marta', null], 3)), 'Empate entre Marta y cuenta eliminada');
  assert.equal(resultSentence(result('EMPATE', ['Marta', 'Inés'], 3)), 'Empate entre Marta e Inés');
  assert.deepEqual(resultParts(result('EMPATE', ['Marta', 'Sara', 'Hielo'], 3)), { title: 'Empate', detail: 'entre Marta, Sara y Hielo' });
});

test('la pantalla de fin dice quién gana, la duración y vuelve a Inicio', async () => {
  const { GameEndedScreen } = load('screens/GameEndedScreen.tsx', common);
  const resets = [];
  await mount(GameEndedScreen, { navigation: { reset: (value) => resets.push(value) }, route: { params: { game: closedGame(result('GANADOR', ['Marta'], 4)) } } });
  assert.match(texts(), /GANA MARTA \| con 4 eliminaciones/);
  assert.match(texts(), /Killer EINA · 7 jugadores · 6 días/);
  const back = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'VOLVER A MIS PARTIDAS'));
  await act(async () => back.props.onPress());
  assert.deepEqual(resets, [{ index: 0, routes: [{ name: 'Home' }] }]);
});

test('la pantalla de fin usa la hora real del cierre y no el fin previsto', async () => {
  const { GameEndedScreen } = load('screens/GameEndedScreen.tsx', common);
  const closedAt = '2026-11-07T18:00:00+01:00';
  const game = {
    ...closedGame(result('GANADOR', ['Marta'], 1, 'MASTER', closedAt)),
    inicioEn: '2026-11-07T10:19:00+01:00',
  };
  await mount(GameEndedScreen, { navigation: { reset() {} }, route: { params: { game } } });
  assert.match(texts(), new RegExp(gameDate.formatGameDate(closedAt)));
  assert.match(texts(), /Killer EINA · 7 jugadores · 1 día/);
});

test('la pantalla de fin dice el empate y el último superviviente', async () => {
  const { GameEndedScreen } = load('screens/GameEndedScreen.tsx', common);
  for (const [resultado, expected] of [[result('EMPATE', ['Marta', null], 3), /EMPATE \| entre Marta y cuenta eliminada/], [result('SUPERVIVIENTE', ['Álex'], 2, 'ULTIMO_SUPERVIVIENTE'), /ÁLEX \| último superviviente/]]) {
    await mount(GameEndedScreen, { navigation: { reset() {} }, route: { params: { game: closedGame(resultado) } } });
    assert.match(texts(), expected);
    await act(async () => tree.unmount()); tree = undefined;
  }
});

test('un empate de muchos muestra un resumen y deja abrir la lista completa', async () => {
  const { GameEndedScreen } = load('screens/GameEndedScreen.tsx', common);
  const aliases = ['Alias muy largo uno', 'Alias muy largo dos', 'Alias muy largo tres', 'Alias muy largo cuatro', 'Alias muy largo cinco', 'Alias muy largo seis'];
  await mount(GameEndedScreen, { navigation: { reset() {} }, route: { params: { game: closedGame(result('EMPATE', aliases, 0)) } } });
  assert.match(texts(), /entre Alias muy largo uno, Alias muy largo dos, Alias muy largo tres y 3 más/);
  const summary = byLabel('Ver lista completa del empate');
  await act(async () => summary.props.onPress());
  assert.match(texts(), /Alias muy largo seis/);
});

function gameTab({ games = [inPlay], players, disputes = [], close = async () => closedGame(result('GANADOR', ['Marta'], 4, 'MASTER')), abandon = async () => {}, expel = async () => {} } = {}) {
  const calls = [];
  const navigation = { destinations: [], replaced: [], resets: [], navigate(...args) { this.destinations.push(args); }, replace(...args) { this.replaced.push(args); }, reset(...args) { this.resets.push(args); } };
  const { GameTabScreen } = load('screens/GameTabScreen.tsx', { ...common,
    '../api/auth': { getCurrentAccount: () => ({ alias: 'fantasmilla' }) },
    '../api/game': { getMyGames: async () => games, getSafeZones: async () => ({ zonas: [] }), getDisputes: async () => disputes, closeGame: (...args) => { calls.push(['close', ...args]); return close(...args); }, abandonGame: (...args) => { calls.push(['abandon', ...args]); return abandon(...args); }, expelPlayer: (...args) => { calls.push(['expel', ...args]); return expel(...args); } },
    '../api/inscription': { getPlayers: async () => players ?? [{ id: 'i1', alias: 'fantasmilla', esMaster: true }, { id: 'i2', alias: 'Marta', esMaster: false }] },
    '../components/MapZones': { MapZones: 'MapZones' },
  });
  return { GameTabScreen, navigation, calls };
}

test('el máster cierra desde la pestaña Partida tras confirmar y se abre el fin (R11-24)', async () => {
  const { GameTabScreen, navigation, calls } = gameTab();
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.match(shown(), /TAREAS DE MÁSTER/);
  const dialog = () => tree.root.findByType('ConfirmDialog');
  assert.equal(dialog().props.visible, false);
  await act(async () => byLabel('Cerrar partida').props.onPress());
  assert.equal(calls.length, 0, 'no cierra sin confirmar');
  assert.equal(alerts.length, 0, 'no usa el aviso del sistema (R11-40)');
  assert.equal(dialog().props.visible, true);
  assert.equal(dialog().props.title, '¿Cerrar la partida?');
  assert.match(dialog().props.message, /no se puede deshacer/);
  assert.equal(dialog().props.destructive, true);
  await act(async () => dialog().props.onCancel());
  assert.equal(calls.length, 0, 'cancelar no cierra');
  assert.equal(dialog().props.visible, false);
  await act(async () => byLabel('Cerrar partida').props.onPress());
  await act(async () => dialog().props.onConfirm());
  assert.deepEqual(calls, [['close', 'p1']]);
  assert.deepEqual(navigation.replaced, [['GameEnded', { game: closedGame(result('GANADOR', ['Marta'], 4, 'MASTER')) }]]);
});

test('mientras se cierra, «Cerrar partida» no se puede volver a pulsar', async () => {
  let finish;
  const { GameTabScreen, navigation, calls } = gameTab({ close: () => new Promise((resolve) => { finish = resolve; }) });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  await act(async () => byLabel('Cerrar partida').props.onPress());
  await act(async () => tree.root.findByType('ConfirmDialog').props.onConfirm());
  const button = tree.root.findAll((node) => node.props.accessibilityLabel === 'Cerrar partida' && node.type === 'Pressable')[0];
  assert.equal(button.props.disabled, true);
  assert.match(shown(), /CERRANDO…/);
  await act(async () => finish(closedGame(result('GANADOR', ['Marta'], 4, 'MASTER'))));
  assert.equal(calls.length, 1);
});

test('un jugador que no es máster no ve las tareas ni «Cerrar partida» y vuelve a su misión', async () => {
  const { GameTabScreen, navigation } = gameTab({ games: [{ ...inPlay, soyMaster: false, soyJugador: true }] });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.doesNotMatch(shown(), /TAREAS DE MÁSTER/);
  // Se compara un booleano: con un nodo, node:assert recorre todo el árbol al fallar y agota la memoria.
  assert.equal(byLabel('Cerrar partida') === undefined, true, 'no debe verse «Cerrar partida»');
  await act(async () => byLabel('Ir a mi misión').props.onPress());
  assert.deepEqual(navigation.destinations, [['MissionCard', { gameId: 'p1' }]]);
});

test('si la partida ya está cerrada, la pestaña Partida abre el fin', async () => {
  const closed = closedGame(result('GANADOR', ['Marta'], 4));
  const { GameTabScreen, navigation } = gameTab({ games: [closed] });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.deepEqual(navigation.replaced, [['GameEnded', { game: closed }]]);
});

test('los estados y el contador de vivos solo salen cuando el servidor los manda', async () => {
  const sinEstado = gameTab();
  await mount(sinEstado.GameTabScreen, { navigation: sinEstado.navigation, route: { params: { gameId: 'p1' } } });
  assert.doesNotMatch(texts(), /vivos de|VIVO|ELIMINADO/);
  await act(async () => tree.unmount()); tree = undefined;
  const conEstado = gameTab({ players: [{ id: 'i1', alias: 'fantasmilla', esMaster: true, estado: 'VIVO' }, { id: 'i2', alias: 'Marta', esMaster: false, estado: 'VIVO' }, { id: 'i3', alias: null, esMaster: false, estado: 'ELIMINADO' }] });
  await mount(conEstado.GameTabScreen, { navigation: conEstado.navigation, route: { params: { gameId: 'p1' } } });
  assert.match(texts(), /2 vivos de 3/);
  assert.match(texts(), /Cuenta eliminada \| EXPULSAR \| ELIMINADO/);
});

test('#368: el máster expulsa con confirmación GhostMark y los vivos se mantienen arriba', async () => {
  const players = [
    { id: 'i3', alias: 'Lucía', esMaster: false, estado: 'ABANDONADO' },
    { id: 'i1', alias: 'fantasmilla', esMaster: true, estado: 'VIVO' },
    { id: 'i4', alias: 'Dani', esMaster: false, estado: 'EXPULSADO' },
    { id: 'i2', alias: 'Marta', esMaster: false, estado: 'VIVO' },
  ];
  const { GameTabScreen, calls } = gameTab({ players });
  await mount(GameTabScreen, { navigation: { navigate() {}, replace() {}, reset() {} }, route: { params: { gameId: 'p1' } } });
  const shownPlayers = texts();
  assert.ok(shownPlayers.indexOf('fantasmilla') < shownPlayers.indexOf('Lucía'));
  assert.ok(shownPlayers.indexOf('Marta') < shownPlayers.indexOf('Dani'));
  await act(async () => byLabel('Expulsar a Marta').props.onPress());
  const dialog = tree.root.findByType('ConfirmDialog');
  assert.equal(dialog.props.title, '¿Expulsar a Marta?');
  assert.match(dialog.props.message, /No se puede deshacer/);
  await act(async () => dialog.props.onConfirm());
  assert.deepEqual(calls, [['expel', 'p1', 'i2']]);
});

test('#368: abandonar confirma y vuelve a Inicio tras llamar a la API', async () => {
  const { GameTabScreen, navigation, calls } = gameTab({ games: [{ ...inPlay, soyMaster: false, soyJugador: true }] });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.equal(Boolean(byLabel('Abandonar').props.disabled), false, 'quien juega puede abandonar');
  await act(async () => byLabel('Abandonar').props.onPress());
  const dialog = tree.root.findByType('ConfirmDialog');
  assert.equal(dialog.props.title, '¿Abandonar la partida?');
  await act(async () => dialog.props.onConfirm());
  assert.deepEqual(calls, [['abandon', 'p1']]);
  assert.deepEqual(navigation.resets, [[{ index: 0, routes: [{ name: 'Home' }] }]]);
});

test('12a: el máster también puede expulsar a un eliminado, pero no a quien ya se fue ni a sí mismo (R12-69)', async () => {
  const players = [
    { id: 'i1', alias: 'fantasmilla', esMaster: true, estado: 'VIVO' },
    { id: 'i2', alias: 'Marta', esMaster: false, estado: 'VIVO' },
    { id: 'i3', alias: 'Pablo', esMaster: false, estado: 'ELIMINADO' },
    { id: 'i4', alias: 'Dani', esMaster: false, estado: 'EXPULSADO' },
    { id: 'i5', alias: 'Lucía', esMaster: false, estado: 'ABANDONADO' },
  ];
  const { GameTabScreen } = gameTab({ players });
  await mount(GameTabScreen, { navigation: { navigate() {}, replace() {}, reset() {} }, route: { params: { gameId: 'p1' } } });
  assert.equal(byLabel('Expulsar a Marta') !== undefined, true);
  assert.equal(byLabel('Expulsar a Pablo') !== undefined, true);
  assert.equal(byLabel('Expulsar a Dani') === undefined, true);
  assert.equal(byLabel('Expulsar a Lucía') === undefined, true);
  assert.equal(byLabel('Expulsar a fantasmilla') === undefined, true);
});

test('12a: quien no es máster no ve «Expulsar»', async () => {
  const players = [{ id: 'i1', alias: 'Ana', esMaster: true, estado: 'VIVO' }, { id: 'i2', alias: 'Marta', esMaster: false, estado: 'VIVO' }];
  const { GameTabScreen } = gameTab({ games: [{ ...inPlay, soyMaster: false, soyJugador: true }], players });
  await mount(GameTabScreen, { navigation: { navigate() {}, replace() {}, reset() {} }, route: { params: { gameId: 'p1' } } });
  assert.equal(byLabel('Expulsar a Marta') === undefined, true);
});

test('12a: el último vivo no puede abandonar y la app le dice que la partida se cierra sola (R12-77)', async () => {
  const { GameTabScreen, navigation } = gameTab({ games: [{ ...inPlay, soyMaster: false, soyJugador: true }], abandon: async () => { throw new ApiError('Conflict', 409, 'ULTIMO_VIVO'); } });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  await act(async () => byLabel('Abandonar').props.onPress());
  await act(async () => tree.root.findByType('ConfirmDialog').props.onConfirm());
  assert.match(texts(), /Eres el único vivo: la partida se cierra sola en unos minutos\./);
  assert.equal(tree.root.findByType('ConfirmDialog').props.visible, false, 'la confirmación se cierra');
  assert.equal(navigation.resets.length, 0);
});

test('12a: expulsar al último vivo o a quien ya se fue explica el motivo', async () => {
  const players = [{ id: 'i1', alias: 'fantasmilla', esMaster: true, estado: 'VIVO' }, { id: 'i2', alias: 'Marta', esMaster: false, estado: 'VIVO' }];
  for (const [code, message] of [['ULTIMO_VIVO', /Es el único vivo: la partida se cierra sola en unos minutos\./], ['JUGADOR_FUERA', /Ese jugador ya no está en la partida\./]]) {
    const { GameTabScreen } = gameTab({ players, expel: async () => { throw new ApiError('Conflict', 409, code); } });
    await mount(GameTabScreen, { navigation: { navigate() {}, replace() {}, reset() {} }, route: { params: { gameId: 'p1' } } });
    await act(async () => byLabel('Expulsar a Marta').props.onPress());
    await act(async () => tree.root.findByType('ConfirmDialog').props.onConfirm());
    assert.match(texts(), message);
    await act(async () => tree.unmount());
    tree = undefined;
  }
});

const outGame = (miEstado, extra = {}) => ({ ...inPlay, id: 'p9', nombre: 'Killer Fuera', soyMaster: false, soyJugador: true, miEstado, ...extra });

test('12a: la partida que abandoné va con las terminadas, dice «Has abandonado» y abre su pantalla (R12-70, R12-88)', async () => {
  const active = { ...inPlay, id: 'p1', soyMaster: false, soyJugador: true, miEstado: 'VIVO' };
  const left = outGame('ABANDONADO');
  const closed = { ...closedGame(result('GANADOR', ['Marta'], 4)), id: 'p2', nombre: 'Killer Teleco' };
  const destinations = [];
  const { HomeScreen, selectHomeGames } = load('screens/HomeScreen.tsx', { ...common, '../api/game': { getMyGames: async () => [left, closed, active] } });
  const waiting = { ...inPlay, id: 'p3', estado: 'EN_INSCRIPCION', soyMaster: false, soyJugador: true, miEstado: null };
  const selected = selectHomeGames([left, waiting, closed, active]);
  assert.equal(selected.featuredGame.id, 'p1');
  assert.deepEqual(selected.otherGames.map((game) => game.id), ['p3', 'p9', 'p2'], 'después de las activas, con las terminadas');
  await mount(HomeScreen, { navigation: { navigate: (...args) => destinations.push(args) }, route: { params: undefined } });
  assert.match(texts(), /Has abandonado/);
  const card = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'Killer Fuera'));
  await act(async () => card.props.onPress());
  assert.deepEqual(destinations, [['OutOfGame', { game: left }]]);
});

test('12a: expulsado, en Inicio «Te han expulsado»; al cerrarse la partida ve el resultado como todos', async () => {
  const { HomeScreen, selectHomeGames, isOutOfGame } = load('screens/HomeScreen.tsx', { ...common, '../api/game': { getMyGames: async () => [outGame('EXPULSADO')] } });
  await mount(HomeScreen, { navigation: { navigate() {} }, route: { params: undefined } });
  assert.match(texts(), /Te han expulsado/);
  assert.equal(isOutOfGame(outGame('EXPULSADO')), true);
  assert.equal(isOutOfGame(outGame('EXPULSADO', { estado: 'CERRADA' })), false, 'cerrada: resultado y Wrapped');
  assert.equal(isOutOfGame(outGame('ABANDONADO', { soyMaster: true })), false, 'el máster que juega y abandona sigue siendo máster');
  assert.equal(isOutOfGame(outGame('ELIMINADO')), false);
  assert.equal(selectHomeGames([outGame('EXPULSADO')]).featuredGame.id, 'p9', 'si es la única, sale en grande');
});

test('12a: el máster que juega y abandona sigue entrando en la pestaña Partida', async () => {
  const destinations = [];
  const master = outGame('ABANDONADO', { soyMaster: true });
  const { HomeScreen } = load('screens/HomeScreen.tsx', { ...common, '../api/game': { getMyGames: async () => [master] } });
  await mount(HomeScreen, { navigation: { navigate: (...args) => destinations.push(args) }, route: { params: undefined } });
  const card = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'KILLER FUERA'));
  await act(async () => card.props.onPress());
  assert.deepEqual(destinations, [['GameTab', { gameId: 'p9' }]]);
});

test('12a: la pantalla de quien ya no juega lo explica sin carta ni feed y vuelve a Inicio', async () => {
  const { OutOfGameScreen } = load('screens/OutOfGameScreen.tsx', common);
  const resets = [];
  await mount(OutOfGameScreen, { navigation: { reset: (...args) => resets.push(args) }, route: { params: { game: outGame('EXPULSADO') } } });
  assert.match(texts(), /TE HAN\nEXPULSADO/);
  assert.match(texts(), /Killer Fuera/);
  assert.match(texts(), /Cuando se cierre, verás aquí el resultado/);
  await act(async () => tree.root.findByType('PrimaryButton').props.onPress());
  assert.deepEqual(resets, [[{ index: 0, routes: [{ name: 'Home' }] }]]);
  await act(async () => tree.unmount());
  await mount(OutOfGameScreen, { navigation: { reset() {} }, route: { params: { game: outGame('ABANDONADO') } } });
  assert.match(texts(), /HAS\nABANDONADO/);
});

test('el cliente cierra con POST a la ruta del cierre del contrato', async () => {
  const calls = [];
  const { closeGame } = load('api/game.ts', { './client': { request: async (...args) => { calls.push(args); return {}; } } });
  await closeGame('p 1');
  assert.deepEqual(calls, [['/api/v1/partidas/p%201/cierre', { method: 'POST' }]]);
});

test('#368: el cliente usa las rutas de abandono y expulsión del contrato', async () => {
  const calls = [];
  const { abandonGame, expelPlayer } = load('api/game.ts', { './client': { request: async (...args) => { calls.push(args); return {}; } } });
  await abandonGame('p 1');
  await expelPlayer('p 1', 'i 2');
  assert.deepEqual(calls, [
    ['/api/v1/partidas/p%201/abandono', { method: 'POST' }],
    ['/api/v1/partidas/p%201/expulsiones', { body: { inscripcionId: 'i 2' }, method: 'POST' }],
  ]);
});

test('Inicio enseña el resultado de la cerrada y la abre en el fin', async () => {
  const closed = { ...closedGame(result('GANADOR', ['Marta'], 4)), id: 'p2', nombre: 'Killer Teleco' };
  const destinations = [];
  const { HomeScreen } = load('screens/HomeScreen.tsx', { ...common, '../api/game': { getMyGames: async () => [{ ...inPlay, soyMaster: false, soyJugador: true }, closed] } });
  await mount(HomeScreen, { navigation: { navigate: (...args) => destinations.push(args) }, route: { params: undefined } });
  assert.match(texts(), /Cerrada · Gana Marta con 4 eliminaciones/);
  const card = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'Killer Teleco'));
  await act(async () => card.props.onPress());
  assert.deepEqual(destinations, [['GameEnded', { game: closed }]]);
});

test('la tarjeta grande de una partida cerrada dice cuándo se cerró realmente', async () => {
  const closedAt = '2026-11-07T18:00:00+01:00';
  const closed = {
    ...closedGame(result('GANADOR', ['Marta'], 1, 'MASTER', closedAt)),
    id: 'p3',
    inicioEn: '2026-11-07T10:19:00+01:00',
  };
  const { HomeScreen } = load('screens/HomeScreen.tsx', { ...common, '../api/game': { getMyGames: async () => [closed] } });
  await mount(HomeScreen, { navigation: { navigate() {} }, route: { params: undefined } });
  assert.match(texts(), new RegExp(`Cerrada el ${gameDate.formatGameDate(closedAt)}`));
});

function missionCard(error, games) {
  const navigation = { replaced: [], navigate() {}, replace(...args) { this.replaced.push(args); } };
  const { MissionCardScreen } = load('screens/MissionCardScreen.tsx', { ...common, '../api/game': { getDisputes: async () => [], getMyMissionCard: async () => { throw error; }, getMyGames: async () => games } });
  return { MissionCardScreen, navigation };
}

test('si la partida se cierra con la carta abierta, la carta lleva al fin', async () => {
  const closed = closedGame(result('GANADOR', ['Marta'], 4));
  const { MissionCardScreen, navigation } = missionCard(new ApiError('La partida no está en juego', 409, 'PARTIDA_NO_EN_JUEGO'), [closed]);
  await mount(MissionCardScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.deepEqual(navigation.replaced, [['GameEnded', { game: closed }]]);
});

test('si la partida aún no ha arrancado, la carta enseña el error', async () => {
  const { MissionCardScreen, navigation } = missionCard(new ApiError('La partida no está en juego', 409, 'PARTIDA_NO_EN_JUEGO'), [{ ...inPlay, estado: 'EN_INSCRIPCION' }]);
  await mount(MissionCardScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.deepEqual(navigation.replaced, []);
  assert.match(texts(), /La partida no está en juego/);
});

test('la pestaña Partida de la carta abre la de esa partida', async () => {
  const navigation = { destinations: [], navigate(...args) { this.destinations.push(args); }, replace() {} };
  const { MissionCardScreen } = load('screens/MissionCardScreen.tsx', { ...common, '../api/game': { getDisputes: async () => [], getMyMissionCard: async () => ({ aliasObjetivo: 'Pablo', mision: 'Di compilador' }), getMyGames: async () => [] } });
  await mount(MissionCardScreen, { navigation, route: { params: { gameId: 'p7' } } });
  await act(async () => byLabel('Ir a la pestaña Partida').props.onPress());
  assert.deepEqual(navigation.destinations, [['GameTab', { gameId: 'p7' }]]);
});

test('la pestaña Feed de Partida abre el feed y dice si quien mira juega', async () => {
  for (const soyJugador of [false, true]) {
    const { GameTabScreen, navigation } = gameTab({ games: [{ ...inPlay, soyJugador }] });
    await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
    await act(async () => byLabel('Ir al feed').props.onPress());
    assert.deepEqual(navigation.destinations, [['Feed', { gameId: 'p1', isPlayer: soyJugador }]]);
    await act(async () => tree.unmount());
    tree = undefined;
  }
});

test('«Tareas de máster» solo informa y «Ver disputas» abre la lista (11a.4, #339, #340)', async () => {
  const { GameTabScreen, navigation } = gameTab({ games: [{ ...inPlay, disputasPorArbitrar: 2 }] });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  assert.match(texts(), /2 \| Disputas/);
  const button = byLabel('Ver disputas');
  assert.equal(button !== undefined, true);
  await act(async () => button.props.onPress());
  assert.deepEqual(navigation.destinations, [['DisputeList', { gameId: 'p1' }]]);
});

test('un implicado consulta también una disputa cerrada desde Partida (#339)', async () => {
  const { GameTabScreen, navigation } = gameTab({
    games: [{ ...inPlay, soyMaster: false, soyJugador: true }],
    disputes: [{ id: 'd1', estado: 'SIN_OBJETO' }],
  });
  await mount(GameTabScreen, { navigation, route: { params: { gameId: 'p1' } } });
  const button = byLabel('Ver disputas');
  assert.equal(button !== undefined, true);
  await act(async () => button.props.onPress());
  assert.deepEqual(navigation.destinations, [['DisputeList', { gameId: 'p1' }]]);
});
