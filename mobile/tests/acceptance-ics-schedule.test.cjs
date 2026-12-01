/* global __dirname */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const React = require('react');
const { act, create } = require('react-test-renderer');
const ts = require('typescript');

global.IS_REACT_ACT_ENVIRONMENT = true;

const schedulePath = '/api/v1/cuentas/yo/horario';
const savedSchedule = { franjas: [{ dia: 4, horaInicio: '14:30' }] };
const importedSchedule = {
  franjas: [
    { dia: 1, horaInicio: '09:00' },
    { dia: 1, horaInicio: '09:30' },
    { dia: 1, horaInicio: '10:00' },
    { dia: 3, horaInicio: '09:00' },
    { dia: 3, horaInicio: '09:30' },
    { dia: 3, horaInicio: '10:00' },
  ],
};

function loadApp(fixture) {
  const contents = fs.readFileSync(path.join(__dirname, 'fixtures', 'ics', fixture), 'utf8');
  const cache = new Map();
  const nativeModules = {
    'react-native': {
      Modal: 'Modal',
      Pressable: 'Pressable',
      Text: 'Text',
      View: 'View',
      StyleSheet: { create: (styles) => styles },
    },
    'react-native-safe-area-context': { SafeAreaView: 'SafeAreaView' },
    'expo-file-system': {
      File: {
        pickFileAsync: async () => ({
          canceled: false,
          result: {
            text: async () => contents,
          },
        }),
      },
    },
  };

  function load(file) {
    if (cache.has(file)) return cache.get(file).exports;
    const source = fs.readFileSync(file, 'utf8');
    const code = ts.transpileModule(source, {
      compilerOptions: { module: ts.ModuleKind.CommonJS, jsx: ts.JsxEmit.ReactJSX },
    }).outputText;
    const module = { exports: {} };
    cache.set(file, module);
    new Function('require', 'module', 'exports', code)((id) => {
      if (id in nativeModules) return nativeModules[id];
      if (!id.startsWith('.')) return require(id);
      const base = path.resolve(path.dirname(file), id);
      const target = [`${base}.ts`, `${base}.tsx`].find((candidate) => fs.existsSync(candidate));
      assert.ok(target, `No se ha encontrado el módulo real ${id}`);
      return load(target);
    }, module, module.exports);
    return module.exports;
  }

  const root = path.join(__dirname, '../src');
  return {
    ...load(path.join(root, 'screens/ScheduleScreen.tsx')),
    ...load(path.join(root, 'components/WeeklyScheduleGrid.tsx')),
  };
}

async function openSchedule(t, fixture) {
  const request = t.mock.method(globalThis, 'fetch', async (_url, options) => {
    return Response.json(options.method === 'PUT' ? JSON.parse(options.body) : savedSchedule);
  });
  const { ScheduleScreen, WeeklyScheduleGrid, selectedSlotsToSchedule } = loadApp(fixture);
  const back = t.mock.fn();
  const navigation = { canGoBack: () => true, goBack: back };
  let tree;
  t.after(async () => { if (tree) await act(async () => tree.unmount()); });
  await act(async () => {
    tree = create(React.createElement(ScheduleScreen, { navigation, route: {} }));
  });

  function texts() {
    return tree.root.findAllByType('Text').map((node) => [node.props.children].flat(Infinity).join(''));
  }

  async function press(label) {
    const button = tree.root.findAllByType('Pressable').find((node) =>
      node.props.accessibilityLabel === label
      || node.findAllByType('Text').some((text) => text.props.children === label));
    assert.ok(button, `Debe aparecer el botón «${label}»`);
    assert.ok(!button.props.disabled, `El botón «${label}» debe estar disponible`);
    await act(async () => button.props.onPress());
  }

  return {
    back,
    press,
    texts,
    gridSchedule: () => selectedSlotsToSchedule(tree.root.findByType(WeeklyScheduleGrid).props.selectedSlots),
    calls: () => request.mock.calls.map(({ arguments: [url, options] }) => ({
      path: new URL(url).pathname,
      method: options.method ?? 'GET',
      body: options.body === undefined ? undefined : JSON.parse(options.body),
    })),
  };
}

const loadCall = { path: schedulePath, method: 'GET', body: undefined };

test('CA1 - el horario semanal aparece en la rejilla y se corrige antes de guardarlo', async (t) => {
  const app = await openSchedule(t, 'horario-semanal.ics');
  assert.deepEqual(app.gridSchedule(), savedSchedule);

  await app.press('Importar calendario ICS');
  assert.deepEqual(app.gridSchedule(), importedSchedule);
  assert.deepEqual(app.calls(), [loadCall]);

  await app.press('L');
  assert.ok(app.texts().includes('09:00 — 10:30'));
  await app.press('Eliminar franja');
  await app.press('+ AÑADIR FRANJA');
  assert.ok(app.texts().includes('09:00 — 10:00'));
  await app.press('GUARDAR DÍA');

  const correctedSchedule = {
    franjas: [
      { dia: 1, horaInicio: '09:00' },
      { dia: 1, horaInicio: '09:30' },
      { dia: 3, horaInicio: '09:00' },
      { dia: 3, horaInicio: '09:30' },
      { dia: 3, horaInicio: '10:00' },
    ],
  };
  assert.deepEqual(app.gridSchedule(), correctedSchedule);
  assert.deepEqual(app.calls(), [loadCall]);

  await app.press('CONFIRMAR HORARIO');
  assert.deepEqual(app.calls(), [loadCall, { path: schedulePath, method: 'PUT', body: correctedSchedule }]);
  assert.equal(app.back.mock.callCount(), 1);
});

const rejectedCalendars = [
  {
    name: 'un fichero no válido',
    fixture: 'calendario-invalido.ics',
    message: 'El fichero no es un calendario .ics válido.',
  },
  {
    name: 'un calendario sin clases semanales',
    fixture: 'calendario-sin-clases.ics',
    message: 'El calendario no contiene clases semanales de lunes a viernes dentro del horario de la rejilla.',
  },
];

for (const { name, fixture, message } of rejectedCalendars) {
  test(`CA2 - ${name} deja el horario anterior y muestra un error`, async (t) => {
    const app = await openSchedule(t, fixture);
    assert.deepEqual(app.gridSchedule(), savedSchedule);
    assert.ok(!app.texts().includes(message));

    await app.press('Importar calendario ICS');

    assert.ok(app.texts().includes(message), 'El error debe mostrarse en pantalla');
    assert.deepEqual(app.gridSchedule(), savedSchedule);
    assert.deepEqual(app.calls(), [loadCall]);
  });
}
