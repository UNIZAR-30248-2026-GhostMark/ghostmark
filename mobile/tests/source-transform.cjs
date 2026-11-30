const ts = require('typescript');

module.exports = {
  process(source, filename) {
    const { outputText, sourceMapText } = ts.transpileModule(source, {
      fileName: filename,
      compilerOptions: {
        target: ts.ScriptTarget.ES2022,
        module: ts.ModuleKind.CommonJS,
        jsx: ts.JsxEmit.ReactJSX,
        esModuleInterop: true,
        sourceMap: true,
      },
    });

    // Jest instrumenta el archivo real y cada test puede seguir inyectando sus mocks.
    const map = JSON.parse(sourceMapText);
    map.sources = [filename];
    // El punto y coma desplaza el mapa una línea por la función envolvente.
    map.mappings = `;${map.mappings}`;
    const code = outputText.replace(/\n\/\/# sourceMappingURL=.*$/, '');
    return {
      code: `module.exports = function (require, module, exports) {\n${code}\n};`,
      map,
    };
  },
};
