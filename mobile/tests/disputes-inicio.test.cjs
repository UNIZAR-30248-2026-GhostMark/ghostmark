const assert = require('node:assert/strict');
const { afterEach, test } = require('@jest/globals');
const React = require('react');
const { act, create } = require('react-test-renderer');
const { loadSource } = require('./load-source.cjs');

global.IS_REACT_ACT_ENVIRONMENT = true;

const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Pressable: 'Pressable', ScrollView: 'ScrollView', Text: 'Text', View: 'View',
  StyleSheet: { create: (styles) => styles, absoluteFill: {} },
  Animated: { Value: class { interpolate() { return this; } }, View: 'AnimatedView', timing: () => ({ start() {} }) },
};
const colors = { background: '#000', border: '#333', danger: '#f55', ink: '#111', lime: '#bf3', limePale: '#eef', surface: '#222', surfaceRaised: '#222', text: '#eee', textMuted: '#aaa', white: '#fff' };
const navigation = () => ({ destinations: [], navigate(...args) { this.destinations.push(args); }, replace() {}, reset() {}, setParams() {} });
let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; });

function load(file, imports) {
  return loadSource(`src/${file}`, (id) => {
    if (id in imports) return imports[id];
    if (id.endsWith('.png')) return 1;
    return require(id);
  });
}

function text(value) { return [value].flat().join(''); }
function hasText(value) { return tree.root.findAllByType('Text').some((node) => text(node.props.children) === value); }
function game(id, changes = {}) {
  return { id, nombre: id, estado: 'EN_JUEGO', inicioEn: '2026-12-01T10:00:00Z', finEn: '2026-12-02T10:00:00Z', numInscritos: 4, soyMaster: false, soyJugador: true, motivoCancelacion: null, resultado: null, ...changes };
}

test('13b.2: Inicio pinta las marcas roja y verde en las tarjetas y deja compacta la secundaria', async () => {
  const games = [game('Disputa propia', { disputaAbierta: true }), game('Por arbitrar', { disputasPorArbitrar: 1 })];
  const { HomeScreen } = load('screens/HomeScreen.tsx', {
    'react-native': native,
    '@expo/vector-icons': { Ionicons: 'Ionicons' },
    'react-native-svg': { __esModule: true, default: 'Svg', Line: 'Line' },
    '@react-navigation/native': { useIsFocused: () => true },
    '../api/game': { getMyGames: async () => games },
    '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
    '../components/Screen': { Screen: 'Screen' },
    '../theme/colors': { colors }, '../theme/bangers': { bangers: () => ({}) },
    '../utils/gameDate': { formatGameDate: () => 'mañana' }, '../utils/gameResult': { resultSentence: () => '' },
    '../utils/serverWakeup': { serverWakeupMessage: '', useServerWakeupNotice: () => false },
  });
  await act(async () => { tree = create(React.createElement(HomeScreen, { navigation: navigation(), route: { params: {} } })); });
  assert.equal(hasText('DISPUTA ABIERTA'), true);
  assert.equal(hasText('DISPUTA POR ARBITRAR'), true);
  assert.equal(tree.root.findByProps({ accessibilityLabel: 'Disputa abierta' }).props.style.some((style) => style?.backgroundColor === colors.danger), true);
  assert.equal(tree.root.findByProps({ accessibilityLabel: '1 disputa por arbitrar' }).props.style.some((style) => style?.backgroundColor === colors.lime), true);
});

test('13b.2: la carta compacta conserva ELIMINAR y un árbitro eliminado ve su marca (R12-51)', async () => {
  const card = { estado: 'ELIMINADO', aliasObjetivo: null, mision: null, eliminaciones: 0, intentosRestantes: null, bloqueadoHasta: null, bloqueadoPorDisputa: false, disputarHasta: null, disputaAbierta: false, disputasPorArbitrar: 1 };
  const nav = navigation();
  const { MissionCardScreen } = load('screens/MissionCardScreen.tsx', {
    'react-native': native,
    '@react-navigation/native': { useFocusEffect: (effect) => React.useEffect(effect, [effect]) },
    '../api/client': { ApiError: class ApiError extends Error {} },
    '../api/game': { getMyGames: async () => [], getMyMissionCard: async () => card },
    '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' }, '../components/Screen': { Screen: 'Screen' },
    '../theme/colors': { colors }, '../theme/bangers': { bangers: () => ({}) },
    '../utils/caughtSeen': { hasSeenCaught: async () => true, clearCaughtSeen: async () => {} },
  });
  await act(async () => { tree = create(React.createElement(MissionCardScreen, { navigation: nav, route: { params: { gameId: 'p1' } } })); });
  assert.equal(hasText('1 DISPUTA POR ARBITRAR'), true);
  assert.equal(hasText('Sigues como espectador hasta que se resuelva la disputa.'), false);
  await act(async () => tree.root.findByProps({ accessibilityLabel: '1 DISPUTA POR ARBITRAR' }).props.onPress());
  assert.deepEqual(nav.destinations, [['DisputeList', { gameId: 'p1' }]]);
});

test('13b.2: con disputa propia la carta conserva ELIMINAR aunque esté bloqueado', async () => {
  const card = { estado: 'VIVO', aliasObjetivo: 'Marta', mision: 'Di hola', eliminaciones: 0, intentosRestantes: 3, bloqueadoHasta: null, bloqueadoPorDisputa: true, disputarHasta: null, disputaAbierta: true, disputasPorArbitrar: 0 };
  const { MissionCardScreen } = load('screens/MissionCardScreen.tsx', {
    'react-native': native,
    '@react-navigation/native': { useFocusEffect: (effect) => React.useEffect(effect, [effect]) },
    '../api/client': { ApiError: class ApiError extends Error {} },
    '../api/game': { getMyGames: async () => [], getMyMissionCard: async () => card },
    '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' }, '../components/Screen': { Screen: 'Screen' },
    '../theme/colors': { colors }, '../theme/bangers': { bangers: () => ({}) },
    '../utils/caughtSeen': { hasSeenCaught: async () => true, clearCaughtSeen: async () => {} },
  });
  await act(async () => { tree = create(React.createElement(MissionCardScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } })); });
  const remove = tree.root.findByProps({ accessibilityLabel: 'Eliminar objetivo' });
  assert.equal(remove.props.disabled, true);
  assert.equal(hasText('ELIMINAR'), true);
  assert.equal(hasText('Tienes una disputa abierta'), false);
});
