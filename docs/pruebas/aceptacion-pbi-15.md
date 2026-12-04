# Aceptación de la PBI 15 — Amigos e invitaciones directas

**Tarea 15.5 (#402).** La clase `AceptacionAmigosTest` comprueba los cuatro criterios (el 2, con dos tests) mediante la API HTTP real de la 15.2, con cuentas y partidas creadas por la API. Las lecturas de base de datos del cuarto caso comprueban qué se conserva tras borrar la cuenta.

| Criterio | Test | Resultado esperado |
| --- | --- | --- |
| 1. Añadir y quitar amigos por alias | `criterio1LaListaEsUnaAgendaDeAliasParaInvitar` | Se añade por alias sin distinguir mayúsculas y se quita de la lista. Añadir no es recíproco y no envía una invitación ni inscribe a nadie. Al quitar el alias, ya no se le puede invitar directamente. |
| 2. Invitar como máster y recibir la invitación | `criterio2ElMasterInvitaYLaBandejaSeActualizaParaCadaInvitado` | Un jugador inscrito no puede invitar. El máster invita a dos amigos en una partida en inscripción y cada uno recibe en su bandeja los datos para mostrar la invitación. |
| 2. Partida en inscripción (R12-102) | `criterio2PasadaLaHoraDeArranqueNoSeInvitaYLaInvitacionSaleDeLaBandeja` | Con la partida aún en inscripción pero pasada su hora de arranque, la invitación ya enviada deja de salir en la bandeja e invitar a otro amigo da 409 `PARTIDA_NO_ABIERTA`. |
| 3. Aceptar con las normas o dejar para después | `criterio3AplazarConservaLaInvitacionYAceptarInscribeComoElQr` | La invitación sigue pendiente al volver a consultar la bandeja. Su código abre la partida. Sin aceptar las normas no se crea la inscripción. Al aceptarlas entra en la misma partida que quien usa el QR y desaparece la invitación. |
| 4. Borrar la cuenta y sus datos | `criterio4BorrarLaCuentaLimpiaSusAmistadesYAnonimizaLasInvitacionesEnviadas` | Se borran sus amistades y la invitación que recibió. La invitación enviada conserva la fila con `invitante_id = null`. Como se cancela la partida de ese máster, esa invitación deja de salir en la bandeja. |

La 15.3 (#400) cubre los controles de añadir, quitar e invitar en `mobile/tests/friends.test.cjs`. La 15.4 (#401) cubre en `mobile/tests/friends-invitations.test.cjs` la presentación de las invitaciones, «MÁS TARDE» sin petición al servidor, «UNIRME» hacia las normas y el texto «cuenta eliminada» cuando la app recibe un alias nulo.

## Ejecución

Desde `backend/`, con Java 21 y Docker disponible para Testcontainers:

```bash
./mvnw -B -Dtest=AceptacionAmigosTest test
./mvnw -B clean verify
```
