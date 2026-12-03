# Aceptación de la PBI 12a — Abandonar y expulsar

**Tarea:** 12a.4 (#369) · **Test:** `AceptacionSalidaTest`.

Los tests recorren la API HTTP real: se crea y arranca una partida, se elimina con el código de vida, se abre una disputa y el jugador abandona (`POST /partidas/{id}/abandono`) o el máster lo expulsa (`POST /partidas/{id}/expulsiones`). Lo que cambia se comprueba con las mismas llamadas que hace la app: la carta, el feed, la lista de inscritos, mis partidas y la disputa. La base de datos solo se lee para saber quién persigue a quién al preparar cada caso y, en un caso, las eliminaciones de quien ya no tiene carta. Usan Spring Boot y PostgreSQL/PostGIS con Testcontainers.

## Criterio 1 — Abandonar cuando quiera, sin explicaciones; su cazador hereda y no suma eliminación

| Test | Comportamiento comprobado |
| --- | --- |
| `criterio1UnJugadorVivoAbandonaSinDarExplicaciones` | Un jugador vivo abandona sin enviar nada: sale como `ABANDONADO` en la lista del máster y en sus partidas, y ya no tiene carta (`JUGADOR_FUERA`). |
| `criterio1UnJugadorEliminadoTambienPuedeAbandonar` | Un jugador eliminado también puede abandonar y los demás lo ven como `ABANDONADO`. |
| `criterio1SuCazadorHeredaSuObjetivoYSuMision` | La carta del cazador pasa a tener el objetivo y la misión que tenía quien abandona. |
| `criterio1ElCazadorQueHeredaNoSumaEliminacion` | El cazador sigue con 0 eliminaciones y el feed solo tiene la entrada `ABANDONO`, sin ninguna `ELIMINACION`. |
| `mobile/tests/game-close.test.cjs`: «#368: abandonar confirma y vuelve a Inicio tras llamar a la API» | En la app, «Abandonar» pide confirmación, llama a la API y vuelve a Inicio. |
| `mobile/tests/game-close.test.cjs`: «12a: la partida que abandoné va con las terminadas, dice «Has abandonado» y abre su pantalla (R12-70, R12-88)» | En la app, Inicio enseña la partida abandonada con las terminadas y abre la pantalla de quien ya no juega. |
| `mobile/tests/game-close.test.cjs`: «12a: el último vivo no puede abandonar y la app le dice que la partida se cierra sola (R12-77)» | En la app, el único vivo recibe la explicación en lugar de salir. |

## Criterio 2 — Expulsar: «expulsado» a la vista de todos, herencia, eliminaciones y disputa perdida

| Test | Comportamiento comprobado |
| --- | --- |
| `criterio2SoloElMasterPuedeExpulsar` | Un jugador no puede expulsar (403 `NO_ES_MASTER`); el máster sí. |
| `criterio2ElExpulsadoQuedaComoExpulsadoALaVistaDeTodos` | El máster, un vivo y un eliminado ven al expulsado como `EXPULSADO` en la lista y la entrada `EXPULSION` con su alias en el feed; en sus partidas, el expulsado tiene `miEstado = EXPULSADO`. |
| `criterio2SuCazadorHeredaIgualQueEnUnAbandono` | La carta del cazador pasa a tener el objetivo y la misión del expulsado, sin sumar eliminación. |
| `criterio2SusEliminacionesAnterioresSiguenContando` | El expulsado conserva su eliminación y el feed sigue teniéndola, debajo de la expulsión. |
| `criterio2SiEraLaVictimaDeUnaDisputaAbiertaLaPierde` | Si el expulsado había disputado su eliminación, la disputa queda `RESUELTA` con razón `CAZADOR` y el cazador deja de estar bloqueado, con su eliminación. |
| `criterio2SiEraElCazadorDeUnaDisputaAbiertaLaPierde` | Si al expulsado le disputaban una eliminación, la disputa queda `RESUELTA` con razón `VICTIMA`: la eliminación se anula y la víctima vuelve a jugar (`ANULACION` en el feed). |
| `mobile/tests/game-close.test.cjs`: «#368: el máster expulsa con confirmación GhostMark y los vivos se mantienen arriba» | En la app, «Expulsar» pide confirmación y la lista deja a los vivos arriba. |
| `mobile/tests/game-close.test.cjs`: «12a: el máster también puede expulsar a un eliminado, pero no a quien ya se fue ni a sí mismo (R12-69)» | En la app, «Expulsar» sale en vivos y eliminados, nunca en el máster ni en quien ya se fue. |
| `mobile/tests/game-close.test.cjs`: «12a: quien no es máster no ve «Expulsar»» | En la app, un jugador no tiene «Expulsar». |
| `mobile/tests/game-close.test.cjs`: «12a: expulsado, en Inicio «Te han expulsado»; al cerrarse la partida ve el resultado como todos» | En la app, el expulsado ve la partida con «Te han expulsado». |
| `mobile/tests/caught-feed.test.cjs`: «el texto del feed nombra solo al eliminado y cubre la cuenta borrada (R11-28)» | En la app, el feed dice «Lucía abandonó», «Dani fue expulsado» y «Cuenta eliminada abandonó». |

Los casos límite del servidor (la partida sin arrancar o pasada su fecha de fin, el árbitro que se va, las disputas por negativa, el borrado de la cuenta, el último vivo) están en `SalidaTest`, de la 12a.2.

## Ejecución

Desde `backend/`, con Docker disponible para Testcontainers:

```bash
./mvnw -Dtest=AceptacionSalidaTest,SalidaTest test
./mvnw -B clean verify
```

Los de la app, desde `mobile` con las dependencias instaladas (`npx npm@10 ci`):

```bash
npx jest tests/game-close.test.cjs tests/caught-feed.test.cjs
```
