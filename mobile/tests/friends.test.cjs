const assert = require('node:assert/strict');
const { afterEach, test } = require('@jest/globals');
const React = require('react');
const { act, create } = require('react-test-renderer');
const { loadSource } = require('./load-source.cjs');

global.IS_REACT_ACT_ENVIRONMENT = true;

const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Keyboard: { addListener: () => ({ remove() {} }) }, KeyboardAvoidingView: 'KeyboardAvoidingView', Platform: { OS: 'android' }, Pressable: 'Pressable',
  ScrollView: 'ScrollView', Text: 'Text', View: 'View',
  StyleSheet: { create: (styles) => styles },
  useWindowDimensions: () => ({ height: 844, width: 390 }),
};
const common = {
  'react-native': native,
  '@expo/vector-icons': { Ionicons: 'Ionicons' },
  '@react-navigation/native': { useIsFocused: () => true },
  '../components/ConfirmDialog': { ConfirmDialog: 'ConfirmDialog' },
  '../components/FormTextInput': { FormTextInput: 'FormTextInput' },
  '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
  '../components/Screen': { Screen: 'Screen' },
  '../theme/bangers': { bangers: (fontSize) => ({ fontSize }) },
  '../theme/colors': { colors: {} },
};
const originalFetch = global.fetch;
let tree;

function load(file, imports = {}) {
  return loadSource('src/' + file, (id) => {
    if (id in imports) return imports[id];
    if (id in common) return common[id];
    if (id.endsWith('.png')) return 1;
    return require(id);
  });
}

const client = load('api/client.ts');
const friendsApi = load('api/friends.ts', { './client': client });
const friendImports = {
  '../api/client': client,
  '../api/friends': friendsApi,
  '../hooks/useFriends': load('hooks/useFriends.ts', { '../api/friends': friendsApi }),
};
const friendRow = load('components/FriendRow.tsx');
const friendsList = load('components/FriendsList.tsx', {
  ...friendImports,
  './ConfirmDialog': common['../components/ConfirmDialog'],
  './FormTextInput': common['../components/FormTextInput'],
  './FriendRow': friendRow,
  './PrimaryButton': common['../components/PrimaryButton'],
  '../utils/accountValidation': load('utils/accountValidation.ts'),
});
const { FriendsScreen } = load('screens/FriendsScreen.tsx', {
  '../api/game': { getMyInvitations: async () => [] },
  '../components/FriendsList': friendsList,
  '../utils/gameInvitations': load('utils/gameInvitations.ts'),
});
const { InviteFriendsScreen } = load('screens/InviteFriendsScreen.tsx', {
  ...friendImports,
  '../components/FriendRow': friendRow,
});
const gameId = 'partida-15';
const gameName = 'Killer EINA';
const friendsPath = '/api/v1/cuentas/yo/amigos';
const invitesPath = `/api/v1/partidas/${gameId}/invitaciones`;

afterEach(async () => {
  if (tree) await act(async () => tree.unmount());
  tree = undefined;
  global.fetch = originalFetch;
  client.setAccessToken(undefined);
});

async function mount(Component, props) {
  await act(async () => { tree = create(React.createElement(Component, props)); });
}

function texts() {
  return tree.root.findAllByType('Text')
    .map(({ props }) => [].concat(props.children).filter((value) => typeof value === 'string').join(''));
}

function button(label, type = 'Pressable') {
  return tree.root.findAllByType(type).find((node) =>
    node.props.accessibilityLabel === label || node.props.children === label
    || node.findAllByType('Text').some(({ props }) => props.children === label));
}

async function press(label, type) {
  await act(async () => button(label, type).props.onPress());
}

function stubRequests(respond) {
  client.setAccessToken('token-prueba');
  global.fetch = async (url, options) => {
    assert.equal(options.headers.get('Authorization'), 'Bearer token-prueba');
    return respond(new URL(url).pathname, options.method ?? 'GET', options.body && JSON.parse(options.body));
  };
}

test('Amigos lista los alias debajo de la bandeja y permite añadir y quitar por alias', async () => {
  const calls = [];
  stubRequests((path, method, body) => {
    calls.push([path, method, body]);
    if (method === 'GET') return Response.json([{ alias: 'Pablo' }]);
    if (method === 'POST') return Response.json({ alias: 'Lucia' }, { status: 201 });
    return new Response(null, { status: 204 });
  });
  await mount(FriendsScreen, { navigation: {} });
  assert.ok(texts().indexOf('NO TIENES INVITACIONES') < texts().indexOf('TUS AMIGOS · 1'));
  assert.ok(texts().includes('Pablo'));

  await press('AÑADIR');
  const input = tree.root.findByType('FormTextInput');
  act(() => input.props.onChangeText('alias inválido'));
  await press('AÑADIR AMIGO', 'PrimaryButton');
  assert.equal(input.props.error, 'De 3 a 20: letras sin tildes, números y guion bajo');
  assert.equal(calls.length, 1);

  act(() => input.props.onChangeText('  lucia  '));
  await press('AÑADIR AMIGO', 'PrimaryButton');
  assert.ok(texts().includes('TUS AMIGOS · 2'));
  assert.ok(texts().includes('Lucia'));
  assert.ok(texts().indexOf('Lucia') < texts().indexOf('Pablo'), 'la lista sigue en orden alfabético');
  assert.equal(tree.root.findAllByType('FormTextInput').length, 0);

  await press('Quitar a Pablo');
  act(() => tree.root.findByType('ConfirmDialog').props.onCancel());
  assert.ok(texts().includes('Pablo'));
  await press('Quitar a Pablo');
  await act(async () => tree.root.findByType('ConfirmDialog').props.onConfirm());
  assert.ok(!texts().includes('Pablo'));
  assert.ok(texts().includes('TUS AMIGOS · 1'));
  assert.deepEqual(calls, [
    [friendsPath, 'GET', undefined],
    [friendsPath, 'POST', { alias: 'lucia' }],
    [friendsPath + '/Pablo', 'DELETE', undefined],
  ]);
});

test('si el alias no existe, el formulario conserva el dato y muestra el error', async () => {
  stubRequests((_path, method) => method === 'GET'
    ? Response.json([])
    : Response.json({ codigo: 'NO_ENCONTRADA', detail: 'No hay ninguna cuenta con ese alias' }, { status: 404 }));
  await mount(FriendsScreen, { navigation: {} });
  await press('AÑADIR');
  const input = tree.root.findByType('FormTextInput');
  act(() => input.props.onChangeText('ausente'));
  await press('AÑADIR AMIGO', 'PrimaryButton');
  assert.equal(input.props.value, 'ausente');
  assert.equal(input.props.error, 'No hay ninguna cuenta con ese alias');
  assert.ok(texts().includes('TUS AMIGOS · 0'));
});

test('el máster selecciona varios amigos y envía sus alias a la partida', async () => {
  const calls = [];
  stubRequests((path, method, body) => {
    calls.push([path, method, body]);
    if (method === 'GET') return Response.json([{ alias: 'Dani' }, { alias: 'Lucia' }, { alias: 'Pablo' }]);
    return new Response(null, { status: 204 });
  });
  await mount(InviteFriendsScreen, { navigation: {}, route: { params: { gameId, gameName } } });
  assert.ok(texts().includes(gameName));
  const send = button('ENVIAR INVITACIONES', 'PrimaryButton');
  assert.equal(send.props.disabled, true);
  await press('Dani');
  await press('Lucia');
  await press('Pablo');
  await press('Dani');
  assert.equal(button('Dani').props.accessibilityState.checked, false);
  assert.equal(button('Lucia').props.accessibilityState.checked, true);
  assert.equal(send.props.disabled, false);
  await press('ENVIAR INVITACIONES', 'PrimaryButton');
  assert.ok(texts().includes('Invitaciones enviadas.'));
  assert.equal(send.props.disabled, true);
  assert.deepEqual(calls, [[friendsPath, 'GET', undefined], [invitesPath, 'POST', { aliases: ['Lucia', 'Pablo'] }]]);
});

test('si la partida se cierra durante la selección, se muestra el error del servidor', async () => {
  stubRequests((_path, method) => method === 'GET'
    ? Response.json([{ alias: 'Pablo' }])
    : Response.json({ codigo: 'PARTIDA_NO_ABIERTA', detail: 'Solo se invita a una partida en inscripción' }, { status: 409 }));
  await mount(InviteFriendsScreen, { navigation: {}, route: { params: { gameId, gameName } } });
  await press('Pablo');
  await press('ENVIAR INVITACIONES', 'PrimaryButton');
  assert.ok(texts().includes('Solo se invita a una partida en inscripción'));
  assert.ok(!texts().includes('Invitaciones enviadas.'));
});

test('si un elegido ya no es amigo, no se invita a nadie, se vacía la selección y se recarga la lista', async () => {
  const calls = [];
  let lists = [[{ alias: 'Lucia' }, { alias: 'Pablo' }], [{ alias: 'Lucia' }]];
  stubRequests((path, method, body) => {
    calls.push([path, method, body]);
    if (method === 'GET') return Response.json(lists.shift());
    return Response.json({ codigo: 'NO_ES_AMIGO', detail: 'Pablo ya no está en tu lista de amigos' }, { status: 400 });
  });
  await mount(InviteFriendsScreen, { navigation: {}, route: { params: { gameId, gameName } } });
  await press('Pablo');
  await press('ENVIAR INVITACIONES', 'PrimaryButton');
  assert.ok(texts().includes('Pablo ya no está en tu lista de amigos'));
  assert.ok(!texts().includes('Invitaciones enviadas.'));
  assert.equal(button('ENVIAR INVITACIONES', 'PrimaryButton').props.disabled, true);
  assert.equal(button('Lucia').props.accessibilityState.checked, false);
  assert.ok(!button('Pablo'));
  assert.deepEqual(calls, [[friendsPath, 'GET', undefined], [invitesPath, 'POST', { aliases: ['Pablo'] }], [friendsPath, 'GET', undefined]]);
});

test('en la sala, solo el máster puede abrir la selección antes de la hora de inicio', async () => {
  const destination = [];
  const openStart = new Date(Date.now() + 60_000).toISOString();
  const elapsedStart = new Date(Date.now() - 60_000).toISOString();
  const navigation = { navigate: (...args) => destination.push(args) };

  for (const [soyMaster, inicioEn, visible] of [
    [true, openStart, true],
    [false, openStart, false],
    [true, elapsedStart, false],
  ]) {
    const game = { id: gameId, nombre: gameName, soyMaster, inicioEn, estado: 'EN_INSCRIPCION' };
    const { WaitingRoomScreen } = load('screens/WaitingRoomScreen.tsx', {
      '../api/client': client,
      '../api/game': { getMyGames: async () => [game], getSafeZones: async () => ({ zonas: [] }) },
      '../api/inscription': { getPlayers: async () => [] },
    });
    await mount(WaitingRoomScreen, { navigation, route: { params: { gameId, game } } });
    assert.equal(Boolean(button('INVITAR A AMIGOS')), visible);
    if (visible) await press('INVITAR A AMIGOS');
    await act(async () => tree.unmount());
    tree = undefined;
  }
  assert.deepEqual(destination, [['InviteFriends', { gameId, gameName }]]);
});
