# Aceptación de la PBI 12b — Reportar una misión o una conducta

**Tarea** 12b.3 (#373) · **PBI** #364 · **Test** `AceptacionReportesTest`

## Trazabilidad

| Criterio | Caso | Prueba automática |
| --- | --- | --- |
| 1 | El jugador reporta su misión actual con un texto. El máster ve la misión y el texto en el listado y suma un pendiente. Al marcar el reporte como visto, el contador baja a cero y la misión del jugador se conserva | `criterio1ReportarMiMisionLlegaATareasDeMaster` |
| 1 | Un jugador eliminado reporta la conducta de otro jugador. El máster recibe el reporte con los dos alias y el texto, y suma un pendiente | `criterio1ReportarUnaConductaComoEliminadoLlegaATareasDeMaster` |
| 1 | Un jugador que ha abandonado y otro expulsado por el máster reportan la conducta de un tercero. El máster recibe los dos reportes con sus alias y suma dos pendientes | `criterio1QuienAbandonoOFueExpulsadoTambienReportaUnaConducta` |
| 2 | El autor de un reporte de misión y otro de conducta borra su cuenta. El máster conserva ambos reportes y sus textos. El alias del autor pasa a `null` y el del jugador reportado se conserva | `criterio2BorrarLaCuentaConservaAmbosReportesSinIdentificarAlAutor` |

## Alcance

Las pruebas registran las cuentas, crean una partida, inscriben a cuatro jugadores
y arrancan la partida mediante la API HTTP real con PostgreSQL/PostGIS de
Testcontainers. El segundo caso usa el código de vida del objetivo para
reproducir la eliminación mediante la API.

El campo `reportesSinVer` y el listado de reportes son los datos que consume
«Tareas de máster». El contrato de la #371 devuelve `aliasAutor: null` tras
borrar la cuenta. La tarea de app #372 se encarga de mostrar «Cuenta
eliminada» a partir de ese valor.

## Ejecución

Con Java 21 y Docker activos, desde `backend`:

```powershell
.\mvnw.cmd -B '-Dtest=AceptacionReportesTest' test
.\mvnw.cmd -B clean verify
```

`ci-backend` incluye `AceptacionReportesTest` al ejecutar Maven `verify`.
