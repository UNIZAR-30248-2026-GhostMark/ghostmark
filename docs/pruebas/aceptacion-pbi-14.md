# Aceptación de la PBI 14 — GhostMark Wrapped y borrado al cerrar

**Tarea 14.4 (#378).** Los casos del servidor ejecutan el cierre real con Spring Boot y PostgreSQL/PostGIS. El caso móvil recorre las historias y acciona el botón de compartir de la 14.3 con las interfaces nativas simuladas.

| Criterio | Test | Resultado esperado |
| --- | --- | --- |
| 1. Wrapped de cada jugador | `AceptacionWrappedTest.criterio1CadaJugadorRecibeSuParticipacionEliminacionesYMisionesAlCerrar` | Tras una eliminación y el cierre, cada jugador consulta su propio Wrapped. Las fechas dan la duración de la partida. Se conservan el estado final, el tiempo vivo, las eliminaciones y los textos de las misiones, incluida la heredada por el cazador. |
| 2. Compartir la tarjeta | `wrapped.test.cjs` · «14.4 CA2: se comparte el PNG de la tarjeta y solo lleva datos del podio» | El botón captura la tarjeta de la clasificación y manda ese PNG al menú nativo. Solo se capturan el título, la partida y los puestos con alias y eliminaciones. Quedan fuera objetivos, misiones y códigos. |
| 3. Borrar los datos al cerrar | `AceptacionWrappedTest.criterio3ElCierreBorraDatosDeJuegoYConservaElResumenYLasCuentas` | Se eliminan las filas de juego con objetivos y secretos, los códigos emitidos, las misiones de IA propias de la partida y sus eventos. Quedan el resumen agregado y las cifras individuales del Wrapped. Los jugadores pueden iniciar sesión y conservar sus datos en otra partida abierta. |

La prueba del criterio 1 contrasta la duración total con las fechas del Wrapped de la API. La historia «Tus cifras» de la app muestra el tiempo vivo y la lista de misiones de quien consulta. La comprobación del menú nativo en un dispositivo corresponde a la 14.5 (#379).

## Ejecución

Desde `backend/`, con Java 21 y Docker disponible para Testcontainers:

```bash
./mvnw -B -Dtest=AceptacionWrappedTest test
./mvnw -B clean verify
```

Desde `mobile/`, con las dependencias instaladas:

```bash
npm test -- --runTestsByPath tests/wrapped.test.cjs
```
