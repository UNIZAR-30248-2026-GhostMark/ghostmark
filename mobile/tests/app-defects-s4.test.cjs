/* global __dirname */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('@jest/globals');

const read = (file) => fs.readFileSync(path.join(__dirname, '../', file), 'utf8');

test('#353 configura el logo de GhostMark para el icono y el icono adaptativo Android', () => {
  const config = JSON.parse(read('app.json'));
  assert.equal(config.expo.icon, './assets/app-icon.png');
  assert.equal(config.expo.android.adaptiveIcon.foregroundImage, './assets/app-icon.png');
  assert.equal(config.expo.android.adaptiveIcon.backgroundColor, '#5E4EB7', 'fondo morado del logo');
  const png = fs.readFileSync(path.join(__dirname, '../assets/app-icon.png'));
  assert.equal(png.readUInt32BE(16), 1024, 'ancho del PNG');
  assert.equal(png.readUInt32BE(20), 1024, 'alto del PNG');
});

test('#354 centra icono y texto en copiar enlace y borrar cuenta', () => {
  const profile = read('src/screens/ProfileScreen.tsx');
  const share = read('src/screens/ShareGameScreen.tsx');
  assert.doesNotMatch(profile, /deleteButtonText: \{[^}]*flex:\s*1/);
  assert.doesNotMatch(share, /copyLabel: \{[^}]*flex:\s*1/);
});

test('#356 carga jugadores, zonas y disputas con el mismo estado de carga', () => {
  const source = read('src/screens/GameTabScreen.tsx');
  assert.match(source, /Promise\.all\(\[\s*getMyGames\(\),\s*getPlayers\(route\.params\.gameId\),\s*[\s\S]*getSafeZones\(route\.params\.gameId\)[\s\S]*getDisputes\(route\.params\.gameId\)/);
  assert.match(source, /function ZonesPanel\(\{ navigation, zones \}/);
  assert.doesNotMatch(source, /function ZonesPanel[\s\S]*useEffect/);
});

test('#357 elimina la tarea de máster de misiones IA', () => {
  const source = read('src/screens/GameTabScreen.tsx');
  const masterTasks = source.slice(source.indexOf('function MasterTasks'), source.indexOf('function TaskCard'));
  assert.doesNotMatch(masterTasks, /Misiones IA/);
});

test('#359 y #360 fuerzan una sola línea escalable para código y título de disputas', () => {
  const lifeCode = read('src/screens/LifeCodeScreen.tsx');
  const disputes = read('src/screens/DisputeListScreen.tsx');
  assert.match(lifeCode, /adjustsFontSizeToFit[\s\S]*minimumFontScale[\s\S]*numberOfLines=\{1\}/);
  assert.match(disputes, /adjustsFontSizeToFit minimumFontScale=\{0\.65\} numberOfLines=\{1\}/);
});

test('#361 deja el mapa de zonas a pantalla completa sin nota inferior repetida', () => {
  const source = read('src/screens/SafeZonesMapScreen.tsx');
  assert.match(source, /height=\{Math\.max\(330, height - 97\)\}/);
  assert.doesNotMatch(source, /No se elimina dentro de una zona/);
});

test('la pantalla de compartir deja QR, código y acciones en la primera vista', () => {
  const source = read('src/screens/ShareGameScreen.tsx');
  assert.doesNotMatch(source, /ScrollView/);
  assert.match(source, /const qrSize = Math\.min\(190/);
  assert.match(source, /<Text numberOfLines=\{1\} selectable style=\{styles\.link\}>/);
});

test('la sala compacta los controles del máster para preservar la zona de jugadores', () => {
  const source = read('src/screens/WaitingRoomScreen.tsx');
  assert.match(source, /height - \(isMaster \? 380 : 420\)/);
  assert.match(source, /reviewButton: \{[\s\S]*?minHeight: 43/);
});

test('la tarjeta destacada de Inicio tiene rayos decorativos que salen hacia el fantasma', () => {
  const source = read('src/screens/HomeScreen.tsx');
  assert.match(source, /const featuredRayEnds = \[/);
  assert.match(source, /<FeaturedRays \/>/);
  assert.match(source, /<Svg[^>]*viewBox="0 0 360 307"/);
  assert.match(source, /x1=\{278\}[\s\S]*y1=\{118\}/);
  assert.match(source, /stroke="rgba\(255,255,255,0\.42\)"/);
});
