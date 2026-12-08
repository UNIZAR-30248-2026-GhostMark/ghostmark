const assert = require('node:assert/strict');
const { test, afterEach } = require('@jest/globals');
const React = require('react');
const { act, create } = require('react-test-renderer');
const { loadSource } = require('./load-source.cjs');

global.IS_REACT_ACT_ENVIRONMENT = true;

const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Keyboard: { addListener: () => ({ remove() {} }) }, KeyboardAvoidingView: 'KeyboardAvoidingView', Platform: { OS: 'android' }, Pressable: 'Pressable', ScrollView: 'ScrollView', StyleSheet: { create: (styles) => styles }, Text: 'Text', View: 'View',
};
const invitation = {
  id: 'invitacion-1', nombre: 'Killer EINA', aliasInvitante: 'alex', codigoInvitacion: 'ABCDEFGH', inicioEn: '2026-12-10T10:00:00Z', finEn: '2026-12-12T10:00:00Z', numInscritos: 4, creadaEn: '2026-12-01T10:00:00Z',
};
const orphan = { ...invitation, id: 'invitacion-2', nombre: 'Killer Huérfana', aliasInvitante: null, numInscritos: 1 };
let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; });

class ApiError extends Error {
  constructor(status) { super('error'); this.status = status; }
}

function load(file, imports) {
  return loadSource('src/' + file, (id) => {
    if (id in imports) return imports[id];
    if (id.endsWith('.png')) return 1;
    return require(id);
  });
}

function imports(api) {
  return {
    'react-native': native,
    '@expo/vector-icons': { Ionicons: 'Ionicons' },
    '@react-navigation/native': { useIsFocused: () => true },
    '../api/game': api,
    '../api/client': { ApiError },
    '../components/FriendsList': { FriendsList: 'FriendsList' },
    '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
    '../components/Screen': { Screen: 'Screen' },
    '../theme/bangers': { bangers: (fontSize) => ({ fontSize }) },
    '../theme/colors': { colors: {} },
    '../utils/gameInvitations': loadSource('src/utils/gameInvitations.ts', require),
  };
}

async function mount(Component, props) {
  await act(async () => { tree = create(React.createElement(Component, props)); });
}

// Nunca se compara un nodo con assert: solo textos y booleanos.
function texts() {
  return tree.root.findAllByType('Text').map((node) => [].concat(node.props.children).join(''));
}

function button(label) {
  return tree.root.findAllByType('Pressable').find((node) =>
    node.props.accessibilityLabel === label || node.findAllByType('Text').some((text) => [].concat(text.props.children).join('') === label));
}

function navigation() {
  const destinations = [];
  let returned = 0;
  return { destinations, returned: () => returned, props: { goBack: () => { returned += 1; }, navigate: (...args) => destinations.push(args) } };
}

test('Amigos enseña cada invitación de la bandeja y UNIRME abre la invitación', async () => {
  const nav = navigation();
  const { FriendsScreen } = load('screens/FriendsScreen.tsx', imports({ getMyInvitations: async () => [invitation, orphan] }));
  await mount(FriendsScreen, { navigation: nav.props });
  const shown = texts();
  assert.equal(shown.includes('AMIGOS'), true);
  assert.equal(shown.includes('alex te invita a Killer EINA'), true);
  assert.equal(shown.includes('cuenta eliminada te invita a Killer Huérfana'), true);
  assert.equal(shown.some((text) => text.includes('4 inscritos')), true);
  assert.equal(shown.some((text) => text.includes('1 inscrito')), true);
  await act(async () => button('UNIRME').props.onPress());
  assert.deepEqual(nav.destinations, [['InvitationDetail', { invitation }]]);
});

test('MÁS TARDE pliega la invitación sin llamar al servidor y sigue en la bandeja', async () => {
  let calls = 0;
  const { FriendsScreen } = load('screens/FriendsScreen.tsx', imports({ getMyInvitations: async () => { calls += 1; return [invitation]; } }));
  await mount(FriendsScreen, { navigation: navigation().props });
  await act(async () => button('MÁS TARDE').props.onPress());
  assert.equal(texts().includes('Killer EINA · pendiente'), true);
  assert.equal(button('UNIRME') === undefined, true);
  assert.equal(calls, 1);
  await act(async () => button('Ver la invitación a Killer EINA').props.onPress());
  assert.equal(button('UNIRME') !== undefined, true);
  assert.equal(texts().includes('Killer EINA · pendiente'), false);
});

test('Amigos sin invitaciones lo explica y, si falla la bandeja, deja reintentar', async () => {
  const { FriendsScreen: Empty } = load('screens/FriendsScreen.tsx', imports({ getMyInvitations: async () => [] }));
  await mount(Empty, { navigation: navigation().props });
  assert.equal(texts().includes('NO TIENES INVITACIONES'), true);
  await act(async () => tree.unmount());

  let calls = 0;
  const { FriendsScreen: Failing } = load('screens/FriendsScreen.tsx', imports({ getMyInvitations: async () => { calls += 1; if (calls === 1) throw new Error('red'); return [invitation]; } }));
  await mount(Failing, { navigation: navigation().props });
  assert.equal(texts().includes('No hemos podido cargar tus invitaciones.'), true);
  const retry = tree.root.findAllByType('PrimaryButton')[0];
  await act(async () => retry.props.onPress());
  assert.equal(calls, 2);
  assert.equal(texts().includes('alex te invita a Killer EINA'), true);
});

test('la barra de Amigos lleva a Partidas y a Perfil', async () => {
  const nav = navigation();
  const { FriendsScreen } = load('screens/FriendsScreen.tsx', imports({ getMyInvitations: async () => [] }));
  await mount(FriendsScreen, { navigation: nav.props });
  await act(async () => button('Partidas').props.onPress());
  await act(async () => button('Perfil').props.onPress());
  assert.deepEqual(nav.destinations, [['Home'], ['Profile']]);
});

test('la pestaña Amigos se abre desde Inicio y desde Perfil', async () => {
  const nav = navigation();
  const { HomeScreen } = load('screens/HomeScreen.tsx', {
    ...imports({ getMyGames: async () => [] }),
    'react-native-svg': { __esModule: true, default: 'Svg', Line: 'Line' },
    '../utils/gameDate': { formatGameDate: () => '' },
    '../utils/gameResult': { resultSentence: () => '' },
    '../utils/serverWakeup': { serverWakeupMessage: '', useServerWakeupNotice: () => false },
  });
  await mount(HomeScreen, { navigation: nav.props, route: {} });
  await act(async () => button('Amigos').props.onPress());
  await act(async () => tree.unmount());

  const { ProfileScreen } = load('screens/ProfileScreen.tsx', {
    '@expo/vector-icons': { Ionicons: 'Ionicons' },
    '@react-navigation/native': { useFocusEffect: () => undefined },
    '../components/ConfirmDialog': { ConfirmDialog: 'ConfirmDialog' },
    'expo-location': { getForegroundPermissionsAsync: async () => ({ granted: true }), requestForegroundPermissionsAsync: async () => ({ granted: true }) },
    'react-native': { ...native, AppState: { addEventListener: () => ({ remove() {} }) }, Linking: { openSettings: async () => undefined } },
    '../api/account': { deleteAccount: async () => undefined },
    '../api/auth': { clearSession: async () => undefined, getCurrentAccount: () => ({ alias: 'fantasmilla' }), signOut: async () => undefined },
    '../components/Screen': { Screen: 'Screen' },
    '../theme/colors': { colors: {} },
    '../theme/bangers': { bangers: (fontSize) => ({ fontSize }) },
  });
  await mount(ProfileScreen, { navigation: nav.props });
  await act(async () => button('Amigos').props.onPress());
  assert.deepEqual(nav.destinations, [['Friends'], ['Friends']]);
});

function loadDetail(getGameByCode) {
  return load('screens/InvitationDetailScreen.tsx', imports({ getGameByCode })).InvitationDetailScreen;
}

test('UNIRME en la invitación abre las normas de la partida en inscripción; Ahora no vuelve a Amigos', async () => {
  const nav = navigation();
  const requested = [];
  const Detail = loadDetail(async (code) => { requested.push(code); return { ...invitation, estado: 'EN_INSCRIPCION' }; });
  await mount(Detail, { navigation: nav.props, route: { params: { invitation: orphan } } });
  assert.equal(texts().includes('cuenta eliminada te invita a'), true);
  await act(async () => button('UNIRME').props.onPress());
  assert.deepEqual(requested, ['ABCDEFGH']);
  assert.equal(nav.destinations.length, 1);
  assert.equal(nav.destinations[0][0], 'GameNorms');
  assert.equal(nav.destinations[0][1].code, 'ABCDEFGH');
  await act(async () => button('AHORA NO').props.onPress());
  assert.equal(nav.returned(), 1);
});

test('la invitación no lleva a las normas si la partida ya no está en inscripción o ya no existe', async () => {
  for (const [answer, message] of [
    [async () => ({ ...invitation, estado: 'EN_JUEGO' }), 'Esta partida ya no admite nuevas inscripciones.'],
    [async () => { throw new ApiError(404); }, 'Esta invitación ya no está disponible.'],
    [async () => { throw new ApiError(500); }, 'No hemos podido abrir la partida. Comprueba tu conexión e inténtalo de nuevo.'],
  ]) {
    const nav = navigation();
    const Detail = loadDetail(answer);
    await mount(Detail, { navigation: nav.props, route: { params: { invitation } } });
    await act(async () => button('UNIRME').props.onPress());
    assert.equal(texts().includes(message), true);
    assert.equal(nav.destinations.length, 0);
    await act(async () => tree.unmount());
    tree = undefined;
  }
});
