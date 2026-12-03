/* global __dirname */
const path = require('node:path');

function loadSource(file, resolveImport, module = { exports: {} }) {
  const evaluate = require(path.resolve(__dirname, '..', file));
  evaluate(resolveImport, module, module.exports);
  return module.exports;
}

module.exports = { loadSource };
