# Aceptación de la PBI 13a — Avisos al móvil

**Tarea** 13a.4 (#392) · **PBI** #13 · **Base** 13a.2 (#390) y 13a.3 (#391)

Las pruebas de `AvisosTest` ejercitan la API del servidor con PostgreSQL y un
enviador de avisos simulado. Las pruebas de la app simulan el permiso del
sistema y comprueban el registro del dispositivo y la navegación.

## Casos de aceptación

| Criterio | Caso | Prueba y resultado esperado |
| --- | --- | --- |
| 1 | Arranque | `elArranqueAvisaALosInscritosYSePuedeJugarSinMovilRegistrado` comprueba que reciben el aviso los inscritos con móvil y el máster al arrancar |
| 1 | Cancelación | `sinJugadoresSuficientesSeAvisaDeLaCancelacion` comprueba el aviso al cancelar por falta de jugadores |
| 1 | Objetivo no disponible | `alComenzarLaClaseSoloSeAvisaAlCazadorDelObjetivoNoDisponible` comprueba que el cazador recibe el aviso al comenzar la clase de su objetivo |
| 1 | Objetivo disponible | `alTerminarLaClaseSoloSeAvisaAlCazadorDelObjetivoDisponible` comprueba que el cazador recibe el aviso al terminar la clase |
| 1 | Anulación | `alAnularSoloSeAvisaAQuienCambiaDeObjetivoODeMision` compara las asignaciones antes y después y comprueba quién recibe el aviso al resolver a favor de la víctima |
| 1 | Expulsión | `soloElExpulsadoRecibeElAvisoAlSalirDeLaPartida` comprueba el aviso al jugador expulsado al terminar la operación |
| 1 | Cierre y Wrapped | `elCierreAvisaALosInscritosCuandoElWrappedEstaDisponible` comprueba el aviso al cierre y que el Wrapped ya está disponible para el inscrito |
| 2 | Bloqueo | `abrirLaDisputaAvisaDelBloqueoAlCazador` comprueba el aviso y el bloqueo de la carta al abrir la disputa |
| 2 | Resolución | `resolverLaDisputaAvisaAlCazadorYALaVictima` comprueba que cazador y víctima reciben el aviso al resolver |
| 2 | Desbloqueo | `resolverLaDisputaAvisaSoloAlCazadorDeQuePuedeVolverAEliminar` comprueba quién recibe el aviso de que puede volver a eliminar y que su carta queda desbloqueada |
| 2 | Arbitraje | `conElMasterImplicadoElAvisoDeArbitrarSoloLlegaAlSorteado` comprueba el destinatario al sortearse el árbitro |
| 3 | Disputa pendiente | `abrirUnaDisputaPendienteAvisaSoloAlMaster` comprueba que el máster recibe su aviso al abrirse la disputa |
| 3 | Plazo próximo | `laTareaAvisaUnaHoraAntesDelPlazoAlMasterOAlArbitroSorteado` comprueba que el aviso llega una hora antes, una vez por plazo y al árbitro que corresponda |
| 3 | Misiones de IA | `lasMisionesPendientesDeRevisionAvisanSoloAlMasterAlGenerarse` comprueba que al generar una tanda con propuestas se avisa al máster |
| 3 | Reportes | `cualquierReporteAvisaAlMaster` comprueba el aviso al máster tras cada reporte de misión o de conducta |
| 4 | Destinatarios y privacidad | `AvisosTest` comprueba los destinatarios y el contenido de navegación. Los casos de arranque, disputas, cierre, expulsión, misiones de IA y reportes comprueban que los mensajes no revelan datos privados |
| 4 | Permiso denegado | `notification-service.test.cjs` comprueba que no se registra el móvil. `invitation.test.cjs` comprueba que se puede entrar en Inicio y abrir una partida por invitación. `AvisosTest` comprueba que se puede consultar la carta sin registrar el dispositivo |
| 5 | Borrado de cuenta | `borrarLaCuentaBorraSusMoviles` comprueba que se eliminan los dos identificadores de la cuenta y se conserva el de otra cuenta |

## Ejecución

Desde `backend`, con Docker en marcha para Testcontainers:

```powershell
.\mvnw.cmd "-Dtest=AvisosTest" test
```

Desde `mobile`, con las dependencias instaladas:

```powershell
npm.cmd test -- --runInBand tests/invitation.test.cjs tests/notification-service.test.cjs tests/notifications.test.cjs
```

Los casos se ejecutan en `ci-backend` con Maven y en `ci-mobile` con Jest. La
recepción de los avisos de Expo en un móvil físico se comprueba en la 13a.5.
