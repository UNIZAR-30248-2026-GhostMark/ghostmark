const assert = require('node:assert/strict');
const { test, afterEach } = require('@jest/globals');
const React = require('react');
const { act, create } = require('react-test-renderer');
const { loadSource } = require('./load-source.cjs');

global.IS_REACT_ACT_ENVIRONMENT = true;

const native = {
  ActivityIndicator: 'ActivityIndicator', Image: 'Image', Pressable: 'Pressable', ScrollView: 'ScrollView', StyleSheet: { create: (styles) => styles }, Text: 'Text', View: 'View',
};
const invitation = {
  id: 'invitacion-1', nombre: 'Killer EINA', aliasInvitante: 'alex', codigoInvitacion: 'ABCDEFGH', inicioEn: '2026-12-10T10:00:00Z', finEn: '2026-12-12T10:00:00Z', numInscritos: 4, creadaEn: '2026-12-01T10:00:00Z',
};
let tree;
afterEach(async () => { if (tree) await act(async () => tree.unmount()); tree = undefined; });

function load(file, imports) {
  return loadSource('src/' + file, (id) => {
    if (id in imports) return imports[id];
    if (id.endsWith('.png')) return 1;
    return require(id);
  });
}

async function mount(Component, props) {
  await act(async () => { tree = create(React.createElement(Component, props)); });
}

function imports(api) {
  return {
    'react-native': native,
    '@expo/vector-icons': { Ionicons: 'Ionicons' },
    '@react-navigation/native': { useIsFocused: () => true },
    '../api/game': api,
    '../api/client': { ApiError: class ApiError extends Error {} },
    '../components/PrimaryButton': { PrimaryButton: 'PrimaryButton' },
    '../components/Screen': { Screen: 'Screen' },
    '../theme/bangers': { bangers: (fontSize) => ({ fontSize }) },
    '../theme/colors': { colors: { background: '', border: '', cream: '', danger: '', ink: '', lime: '', limePale: '', surface: '', surfaceRaised: '', text: '', textMuted: '', white: '' } },
  };
}

test('la bandeja pinta las invitaciones reales y abrir una lleva al detalle', async () => {
  const destinations = [];
  const { InvitationInboxScreen } = load('screens/InvitationInboxScreen.tsx', imports({ getMyInvitations: async () => [invitation] }));
  await mount(InvitationInboxScreen, { navigation: { goBack() {}, navigate: (...args) => destinations.push(args) } });
  assert.equal(tree.root.findAllByType('Text').some((text) => text.props.children?.includes?.('alex')), true);
  assert.match(JSON.stringify(tree.toJSON()), /Killer EINA/);
  const card = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'Killer EINA'));
  await act(async () => card.props.onPress());
  assert.deepEqual(destinations, [['InvitationDetail', { invitation }]]);
});

test('la bandeja vacía explica que no hay invitaciones y permite volver', async () => {
  let returned = false;
  const { InvitationInboxScreen } = load('screens/InvitationInboxScreen.tsx', imports({ getMyInvitations: async () => [] }));
  await mount(InvitationInboxScreen, { navigation: { goBack: () => { returned = true; }, navigate() {} } });
  assert.match(JSON.stringify(tree.toJSON()), /NO TIENES INVITACIONES/);
  await act(async () => tree.root.findAllByType('Pressable')[0].props.onPress());
  assert.equal(returned, true);
});

test('Unirme consulta la partida actual y abre las normas; Ahora no vuelve a la bandeja', async () => {
  const destinations = [];
  let returned = false;
  const { InvitationDetailScreen } = load('screens/InvitationDetailScreen.tsx', { ...imports({
    getGameByCode: async (code) => ({ ...invitation, codigoInvitacion: code, estado: 'EN_INSCRIPCION', aliasMaster: 'alex' }),
  }), './InvitationInboxScreen': { dateRange: () => '10 dic – 12 dic', memberLabel: () => '4 inscritos' } });
  await mount(InvitationDetailScreen, { navigation: { goBack: () => { returned = true; }, navigate: (...args) => destinations.push(args) }, route: { params: { invitation } } });
  assert.equal(tree.root.findAllByType('Text').some((text) => text.props.children?.includes?.('alex')), true);
  const join = tree.root.findAllByType('Pressable').find((node) => node.findAllByType('Text').some((text) => text.props.children === 'UNIRME'));
  await act(async () => join.props.onPress());
  assert.equal(destinations[0][0], 'GameNorms');
  assert.equal(destinations[0][1].code, invitation.codigoInvitacion);
  await act(async () => tree.root.findAllByType('Pressable').at(-1).props.onPress());
  assert.equal(returned, true);
});
