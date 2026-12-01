# Aceptación de la PBI 13b — Disputas marcadas en Inicio

**Tarea** 13b.3 (#396) · **PBI** #388 · **Base** 13b.1 (#394)

## Trazabilidad

| Caso del criterio 1 | Prueba automática | Comprobación |
| --- | --- | --- |
| El jugador tiene una disputa abierta | `disputaAbiertaSeReflejaEnLaCartaYEnLaListaHastaResolverla` | Tras abrir una disputa por eliminación, la carta y la lista de partidas marcan al cazador y a la víctima, y mantienen el indicador desactivado para un jugador ajeno. Al resolverla, se quita la marca |
| Le toca arbitrar al jugador | `soloElArbitroSorteadoVeLaDisputaPendienteEnAmbasVistas` | Cuando el máster está implicado, el árbitro sorteado recibe una disputa por arbitrar en la carta y en la lista. Los demás tienen el contador a cero. La decisión del árbitro elimina el pendiente |

## Alcance

`AceptacionDisputasInicioTest` registra las cuentas, arranca la partida, abre
las disputas y las resuelve mediante la API HTTP real con PostgreSQL/PostGIS de
Testcontainers. Comprueba `disputaAbierta` y `disputasPorArbitrar` en la lista
`GET /api/v1/cuentas/yo/partidas` y en la carta
`GET /api/v1/partidas/{id}/yo/carta`. Esas respuestas permiten marcar ambos
casos en Inicio sin consultar el detalle de la partida. La presentación de
las marcas en la app corresponde a la 13b.2 (#395).

## Ejecución

Desde `backend`, con Java 21 y Docker activos:

```powershell
.\mvnw.cmd -B '-Dtest=AceptacionDisputasInicioTest' test
.\mvnw.cmd -B clean verify
```

`ci-backend` incluye estas pruebas al ejecutar Maven `verify`.
