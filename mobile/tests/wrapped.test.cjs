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

const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Modal: 'Modal', Pressable: 'Pressable', ScrollView: 'ScrollView', Text: 'Text', View: 'View',
  StyleSheet: { create: (styles) => styles, absoluteFillObject: {} },
};
const wrappedUtils = load('utils/wrapped.ts');
const common = {
  'react-native': native,
  '@expo/vector-icons': { Ionicons: 'Ionicons' },
  '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
  '../components/Screen': { Screen: 'Screen' },
  '../theme/bangers': { bangers: () => ({}) },
  '../theme/colors': { colors: {} },
  '../utils/wrapped': wrappedUtils,
  '../api/auth': { getCurrentAccount: () => ({ alias: 'fantasmilla' }) },
};

const full = {
  nombre: 'Killer Bienvenida EINA',
  inicioEn: '2026-11-05T09:00:00+01:00',
  cerradaEn: '2026-11-10T21:00:00+01:00',
  resultado: { tipo: 'GANADOR', motivo: 'FECHA_FIN', aliasGanadores: ['Marta'], eliminaciones: 3, cerradaEn: '2026-11-10T21:00:00+01:00' },
  masRapida: { aliasCazador: 'Marta', aliasVictima: null, segundos: 240 },
  misionMasDificil: { texto: 'Que te cante el estribillo de una canción', veces: 3 },
  datoCurioso: { desde: '13:00', hasta: '15:00', porcentaje: 60 },
  podio: [{ puesto: 1, alias: 'Marta', eliminaciones: 3 }, { puesto: 2, alias: 'fantasmilla', eliminaciones: 2 }, { puesto: 3, alias: null, eliminaciones: 1 }],
  numJugadores: 7,
  misCifras: { puesto: 2, eliminaciones: 2, estadoFinal: 'ELIMINADO', segundosVivo: 3 * 3600 + 20 * 60, misiones: ['Que te diga «compilador»', 'Que te preste un boli'] },
};

function screen({ wrapped = full, getWrapped, sharing = { isAvailableAsync: async () => true, shareAsync: async () => {} }, captureRef = async () => 'file:///wrapped.png' } = {}) {
  const calls = [];
  const { WrappedScreen } = load('screens/WrappedScreen.tsx', { ...common,
    '../api/game': { getWrapped: getWrapped ?? (async (id) => { calls.push(['wrapped', id]); return wrapped; }) },
    'expo-sharing': { isAvailableAsync: sharing.isAvailableAsync, shareAsync: async (...args) => { calls.push(['share', ...args]); return sharing.shareAsync(...args); } },
    'react-native-view-shot': { captureRef: async (...args) => { calls.push(['capture', args[1]]); return captureRef(...args); } },
  });
  return { WrappedScreen, calls };
}

let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; });
// createNodeMock: la tarjeta necesita una referencia para hacer la imagen.
const mount = async (component, props, createNodeMock = () => ({})) =>
  act(async () => { tree = create(React.createElement(component, props), { createNodeMock }); });
const texts = () => tree.root.findAllByType('Text').map((node) => [node.props.children].flat().join('')).join(' | ');
const byLabel = (label) => tree.root.findAll((node) => node.props.accessibilityLabel === label && typeof node.props.onPress === 'function')[0];
const next = () => act(async () => byLabel('Siguiente historia del Wrapped').props.onPress());
const navigation = (log = []) => ({ goBack() { log.push('back'); }, navigate(...args) { log.push(args); }, reset(...args) { log.push(['reset', ...args]); } });

test('14.3: los tiempos van en la mayor unidad entera, en corto y en palabras (R12-89, R12-90)', () => {
  const { wrappedDuration, aliveLabel, wrappedAlias } = wrappedUtils;
  assert.deepEqual(wrappedDuration(45), { short: '45 S', words: '45 segundos' });
  assert.deepEqual(wrappedDuration(240), { short: '4 MIN', words: '4 minutos' });
  assert.deepEqual(wrappedDuration(60), { short: '1 MIN', words: '1 minuto' });
  assert.deepEqual(wrappedDuration(2 * 3600 + 59), { short: '2 H', words: '2 horas' });
  assert.deepEqual(wrappedDuration(86400), { short: '1 D', words: '1 día' });
  assert.deepEqual(wrappedDuration(5 * 86400 + 7200), { short: '5 D', words: '5 días' });
  assert.deepEqual(wrappedDuration(0), { short: '0 S', words: '0 segundos' });
  assert.equal(aliveLabel('VIVO'), 'vivo hasta el final');
  assert.equal(aliveLabel('ELIMINADO'), 'aguantaste vivo');
  assert.equal(aliveLabel('ABANDONADO'), 'en la partida');
  assert.equal(aliveLabel('EXPULSADO'), 'en la partida');
  assert.equal(wrappedAlias(null), 'cuenta eliminada');
});

test('14.3: el cliente pide el Wrapped con GET a la ruta del contrato', async () => {
  const calls = [];
  const { getWrapped } = load('api/game.ts', { './client': { request: async (...args) => { calls.push(args); return {}; } } });
  await getWrapped('p 1');
  assert.deepEqual(calls, [['/api/v1/partidas/p%201/wrapped']]);
});

test('14.3: «Ver tu Wrapped» de la pantalla de fin abre el Wrapped de esa partida (R12-86)', async () => {
  const gameDate = load('utils/gameDate.ts');
  const gameResult = load('utils/gameResult.ts');
  const { GameEndedScreen } = load('screens/GameEndedScreen.tsx', { ...common, '../utils/gameDate': gameDate, '../utils/gameResult': gameResult });
  const log = [];
  const game = { id: 'p1', nombre: 'Killer EINA', estado: 'CERRADA', inicioEn: full.inicioEn, finEn: full.cerradaEn, numInscritos: 7, soyMaster: false, soyJugador: true, motivoCancelacion: null, resultado: full.resultado };
  await mount(GameEndedScreen, { navigation: navigation(log), route: { params: { game } } });
  await act(async () => byLabel('Ver tu Wrapped').props.onPress());
  assert.deepEqual(log, [['Wrapped', { gameId: 'p1' }]]);
});

test('14.3: las seis historias en orden, con el tiempo en la frase y las cifras del jugador (R12-79, R12-89, R12-90)', async () => {
  const { WrappedScreen, calls } = screen();
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  assert.deepEqual(calls, [['wrapped', 'p1']]);
  assert.match(texts(), /Gana la partida \| MARTA \| 3 eliminaciones/);
  await next();
  assert.match(texts(), /La eliminación más rápida \| 4 MIN \| Marta cazó a cuenta eliminada 4 minutos después de recibir su carta\./);
  await next();
  assert.match(texts(), /La misión más difícil/);
  assert.match(texts(), /QUE TE CANTE EL ESTRIBILLO DE UNA CANCIÓN/);
  assert.match(texts(), /Salió 3 veces y nadie la consiguió\./);
  await next();
  assert.match(texts(), /60%/);
  assert.match(texts(), /entre las 13:00 y las 15:00/);
  await next();
  assert.match(texts(), /TUS CIFRAS, FANTASMILLA/);
  assert.match(texts(), /2 \| puesto de 7/);
  assert.match(texts(), /2 \| eliminaciones/);
  assert.match(texts(), /3 H \| aguantaste vivo/);
  assert.match(texts(), /2 \| misiones jugadas/);
  await next();
  assert.match(texts(), /Killer Bienvenida EINA/);
  assert.match(texts(), /1 \| Marta \| 3/);
  assert.match(texts(), /3 \| cuenta eliminada \| 1/);
});

test('14.3: una historia sin datos se salta, y el máster que no juega no tiene «Tus cifras» (R12-79)', async () => {
  const { WrappedScreen } = screen({ wrapped: { ...full, masRapida: null, misionMasDificil: null, datoCurioso: null, misCifras: null } });
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  assert.match(texts(), /Gana la partida/);
  await next();
  assert.match(texts(), /COMPARTIR IMAGEN/);
  assert.doesNotMatch(texts(), /TUS CIFRAS/);
});

test('14.3: al tocar «misiones jugadas» salen sus textos y otro toque las cierra sin pasar de historia (R12-81)', async () => {
  const { WrappedScreen } = screen({ wrapped: { ...full, masRapida: null, misionMasDificil: null, datoCurioso: null } });
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  await next();
  assert.doesNotMatch(texts(), /Que te diga «compilador»/);
  await act(async () => byLabel('2 misiones jugadas').props.onPress());
  assert.match(texts(), /TUS MISIONES \| 1\. Que te diga «compilador» \| 2\. Que te preste un boli/);
  await next();
  assert.doesNotMatch(texts(), /TUS MISIONES/);
  assert.match(texts(), /TUS CIFRAS/, 'cierra la lista sin pasar a la tarjeta');
  await next();
  assert.match(texts(), /COMPARTIR IMAGEN/);
});

test('14.3: la tarjeta para compartir solo lleva el nombre y alias con eliminaciones, nunca misiones (criterio 2)', async () => {
  const { WrappedScreen } = screen();
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  for (let i = 0; i < 5; i += 1) await next();
  const card = tree.root.findAll((node) => node.props.collapsable === false)[0];
  const cardText = card.findAllByType('Text').map((node) => [node.props.children].flat().join('')).join(' | ');
  assert.equal(cardText, 'GHOSTMARK WRAPPED | Killer Bienvenida EINA | 1 | Marta | 3 | 2 | fantasmilla | 2 | 3 | cuenta eliminada | 1 | eliminaciones');
  for (const secret of [...full.misCifras.misiones, full.misionMasDificil.texto]) assert.equal(cardText.includes(secret), false);
});

test('14.3: compartir hace una imagen de la tarjeta y abre el menú del móvil', async () => {
  const { WrappedScreen, calls } = screen();
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  for (let i = 0; i < 5; i += 1) await next();
  await act(async () => byLabel('Compartir imagen').props.onPress());
  assert.deepEqual(calls.slice(1), [['capture', { format: 'png', quality: 1 }], ['share', 'file:///wrapped.png', { mimeType: 'image/png' }]]);
  assert.doesNotMatch(texts(), /No se ha podido compartir/);
});

test('14.4 CA2: se comparte el PNG de la tarjeta y solo lleva datos del podio', async () => {
  const objetivo = 'OBJETIVO_PRIVADO';
  const codigo = '918245';
  const wrapped = {
    ...full,
    podio: full.podio.map((entry) => ({
      ...entry, aliasObjetivo: objetivo, codigo, mision: full.misCifras.misiones[0],
    })),
  };
  const tarjetaNativa = {};
  const capturas = [];
  const imagen = 'file:///clasificacion-wrapped.png';
  const { WrappedScreen, calls } = screen({
    wrapped,
    captureRef: async (ref) => {
      capturas.push(ref.current);
      return imagen;
    },
  });
  const props = { navigation: navigation(), route: { params: { gameId: 'p1' } } };
  await mount(WrappedScreen, props, (element) =>
    element.props.collapsable === false ? tarjetaNativa : {});

  for (let i = 0; i < 5; i += 1) await next();
  const tarjeta = tree.root.findAll((node) => node.props.collapsable === false)[0];
  const texto = tarjeta.findAllByType('Text')
    .map((node) => [node.props.children].flat().join(''));
  assert.deepEqual(texto, [
    'GHOSTMARK WRAPPED', full.nombre,
    '1', 'Marta', '3', '2', 'fantasmilla', '2', '3', 'cuenta eliminada', '1',
    'eliminaciones',
  ]);
  for (const privado of [objetivo, codigo, ...full.misCifras.misiones, full.misionMasDificil.texto]) {
    assert.equal(texto.join(' ').includes(privado), false);
  }

  await act(async () => byLabel('Compartir imagen').props.onPress());
  assert.equal(capturas.length, 1);
  assert.equal(capturas[0], tarjetaNativa);
  assert.deepEqual(calls, [
    ['wrapped', 'p1'], ['capture', { format: 'png', quality: 1 }],
    ['share', imagen, { mimeType: 'image/png' }],
  ]);
});

test('14.3: sin menú de compartir lo dice en la pantalla (R11-40)', async () => {
  const { WrappedScreen, calls } = screen({ sharing: { isAvailableAsync: async () => false, shareAsync: async () => {} } });
  await mount(WrappedScreen, { navigation: navigation(), route: { params: { gameId: 'p1' } } });
  for (let i = 0; i < 5; i += 1) await next();
  await act(async () => byLabel('Compartir imagen').props.onPress());
  assert.match(texts(), /No se ha podido compartir\. Prueba de nuevo desde el móvil\./);
  assert.equal(calls.some(([kind]) => kind === 'share'), false);
});

test('14.3: si falla la carga se puede reintentar o volver, y desde la tarjeta se vuelve a Inicio', async () => {
  let fail = true;
  const log = [];
  const { WrappedScreen } = screen({ getWrapped: async () => { if (fail) throw new Error('La partida aún no está cerrada'); return full; } });
  await mount(WrappedScreen, { navigation: navigation(log), route: { params: { gameId: 'p1' } } });
  assert.match(texts(), /La partida aún no está cerrada/);
  fail = false;
  await act(async () => tree.root.findByType('PrimaryButton').props.onPress());
  assert.match(texts(), /Gana la partida/);
  for (let i = 0; i < 5; i += 1) await next();
  await act(async () => byLabel('Volver a mis partidas').props.onPress());
  assert.deepEqual(log, [['reset', { index: 0, routes: [{ name: 'Home' }] }]]);
});
