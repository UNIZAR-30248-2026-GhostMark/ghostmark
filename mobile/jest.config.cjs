// Se cuentan todos los archivos de la app, también los que aún no tienen tests.
module.exports = {
  injectGlobals: false,
  testMatch: ['<rootDir>/tests/**/*.test.cjs'],
  transform: { '^.+\\.tsx?$': '<rootDir>/tests/source-transform.cjs' },
  collectCoverageFrom: ['App.tsx', 'src/**/*.{ts,tsx}', '!src/**/*.d.ts'],
  coverageReporters: ['text', 'json-summary'],
  maxWorkers: 2,
  fakeTimers: { doNotFake: ['nextTick', 'queueMicrotask', 'setImmediate', 'clearImmediate', 'performance'] },
};
