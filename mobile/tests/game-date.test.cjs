const assert = require('node:assert/strict');
const { loadSource } = require('./load-source.cjs');
const { test } = require('@jest/globals');

const { formatGameDate } = loadSource('src/utils/gameDate.ts', require);

test('las fechas de partida incluyen día y hora sin segundos', () => {
  const label = formatGameDate('2026-10-26T09:00:00.000Z');
  assert.match(label, /·/);
  assert.doesNotMatch(label, /:\d{2}:\d{2}/);
});
