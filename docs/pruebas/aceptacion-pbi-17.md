# Aceptación de la PBI 17 — Importar el horario lectivo desde el calendario

**Tarea** 17.2 (#385) · **PBI** #17 · **Base** 17.1 (#384)

Las pruebas de `mobile/tests/acceptance-ics-schedule.test.cjs` montan la
pantalla de horario, la rejilla y el editor de día. Usan el lector ICS y el
cliente HTTP de la app. El selector nativo entrega un fichero de ejemplo y
el transporte HTTP simula el horario guardado.

## Trazabilidad

| Criterio | Fichero en `mobile/tests/fixtures/ics/` | Comprobación |
| --- | --- | --- |
| 1 | `horario-semanal.ics` | Aparecen las clases del lunes y el miércoles. Se acorta la franja del lunes en el editor. Solo al confirmar se envían las franjas corregidas, conservando las del miércoles |
| 2 — Fichero no válido | `calendario-invalido.ics` | El fichero truncado muestra un error de formato y conserva la rejilla anterior, sin enviar un cambio al servidor |
| 2 — Sin clases | `calendario-sin-clases.ics` | Un calendario válido con una cita puntual muestra el error de ausencia de clases semanales y conserva la rejilla anterior, sin enviar un cambio al servidor |

Al guardar se envía el horario en JSON, con las franjas editadas.

## Ejecución

Desde `mobile`, con las dependencias instaladas:

```powershell
npx.cmd jest tests/acceptance-ics-schedule.test.cjs
npm.cmd test
```

`ci-mobile` ejecuta estos casos mediante `npm test`.
