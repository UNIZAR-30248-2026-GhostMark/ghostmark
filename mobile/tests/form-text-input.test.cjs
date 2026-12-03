const assert = require('node:assert/strict');
const { loadSource } = require('./load-source.cjs');
const { test } = require('@jest/globals');
const React = require('react');
const { act, create } = require('react-test-renderer');
global.IS_REACT_ACT_ENVIRONMENT = true;

function load(file, imports = {}) {
  return loadSource('src/' + file, (id) => imports[id] ?? require(id));
}

const native = {
  Pressable: 'Pressable',
  StyleSheet: { create: (styles) => styles },
  Text: 'Text',
  TextInput: 'TextInput',
  View: 'View',
};

test('los campos de contraseña no autocorrigen ni ponen mayúscula inicial', async () => {
  const { FormTextInput } = load('components/FormTextInput.tsx', {
    'react-native': native,
    '@expo/vector-icons': { Ionicons: 'Ionicons' },
    '../theme/colors': { colors: {} },
  });
  let tree;
  await act(async () => { tree = create(React.createElement(FormTextInput, { label: 'Contraseña', secureTextEntry: true })); });
  const input = tree.root.findByType('TextInput');
  assert.equal(input.props.autoCapitalize, 'none');
  assert.equal(input.props.autoCorrect, false);
});
