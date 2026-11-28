<!-- Instantánea congelada: no se edita. -->
> **Instantánea S4 · Pila del sprint**, tal como quedó en la planificación del 28 de noviembre de 2026: objetivo, capacidad, PBI elegidas con sus puntos de historia y sus tareas estimadas en horas-persona, comprobadas contra los issues #366-#386 y #389-#408 de GitHub, los defectos de la app #353-#357 y #359-#361 y la mejora #387. La pila del producto de la que se partió está en [`S4-antes-de-planificar.md`](S4-antes-de-planificar.md), con los criterios de cada PBI.

# Pila del sprint 4

## Objetivo del sprint

**La partida se completa de principio a fin: cualquiera puede abandonarla o reportar, el máster expulsa, al cerrar cada jugador recibe su Wrapped para compartir y los datos de la partida se borran; además, se puede entrar tarde e importar el horario.** Con la 13a y la 13b, también llegan los avisos al móvil y las disputas se ven en Inicio, y con la 15 y la 18, los amigos y el acceso con Google.

Lo decidió el Dueño del Producto, Imad Habib Jali, el 2026-11-28. Al acabar el sprint 3 se jugaba una partida entera con horarios, zonas y disputas, pero nadie podía salir de ella y al cerrarla no quedaba nada para el jugador. Con la 12a, la 12b y la 14 el lanzamiento 1 tiene todo lo que nombra el Plan de Producto (abandonos, reportes y Wrapped); la 16 y la 17 completan la carga hasta la velocidad del sprint 3. Al ver que Alejo, Sergio y Diego aún tenían horas antes del tope de la hoja de costes, se añadieron al final los avisos al móvil, partidos en 13a y 13b, y después la 15 y la 18, con tareas solo para ellos tres: el informe final y la presentación se estiman en unas 20 h. Así entra todo lo que queda del lanzamiento 1.

## Capacidad del equipo

El sprint 4 acaba con la presentación final del 10 de diciembre: el trabajo va del 30 de noviembre al 8 de diciembre. La velocidad del sprint 3 fue de 29 puntos de historia en unos siete días laborables; se planifican 29 puntos y, al final de la prioridad, 24 más (13a, 13b, 15 y 18) que se pueden hacer con las horas libres de Alejo, Sergio y Diego: 53 puntos. Las tareas se estiman de forma optimista y las de menos de 1 h cuentan 0 h. El equipo trabaja las horas que haga falta para lo planificado: la capacidad es la suma de las tareas y los defectos, y cada persona confirma las suyas. Las actividades Scrum y la gestión van aparte, en el 27 % que la hoja de costes suma sobre el desarrollo.

| Persona | Desarrollo (h) | Scrum y gestión, 27 % (h) | Total del sprint (h) |
|--|--|--|--|
| Imad Habib Jali | 10,5 | 2,8 | 13,3 |
| Alejo Beamonte Andreu | 24,5 | 6,6 | 31,1 |
| Sergio Saura Oliva | 29,5 | 8 | 37,5 |
| Diego Simón Íñiguez | 26,5 | 7,2 | 33,7 |
| **Total** | **91** | **24,6** | **115,6** |

## PBI y tareas

Por cada PBI elegida (en orden de prioridad): se le asigna el milestone `S4`, se parte en tareas (issues con la etiqueta `tarea`, *sub-issue* de su PBI) y se resta su total. Antes se restan los defectos. Las tareas no llevan orden ni persona asignada. Cada tarea es de una sola capa (app, servidor o documentación) y de una sola persona; los tests de aceptación y el manual van aparte, al final de cada PBI. La 12a y la 12b comparten la tarea de diseño y después se hacen a la vez.

### Defectos y mejoras (se restan antes)

| Issue | Qué | Estimación (h) |
|--|--|--|
| #353 | El APK usa el icono por defecto de Android | 0 |
| #354 | Icono lejos del texto en «Borrar mi cuenta» y «Copiar enlace» | 0 |
| #355 | Inicio ordena las partidas de la más antigua a la más nueva | 0 |
| #356 | «Zonas seguras» y «Ver disputas» salen después del resto en Partida | 0 |
| #357 | Contador «Misiones IA» que siempre marca 0 | 0 |
| #359 | «Mi código» deja fuera las tres últimas cifras | 0,5 |
| #360 | Título «MIS» en lugar de «MIS DISPUTAS» | 0 |
| #361 | Mapa de zonas a pantalla completa sin la tarjeta del aviso | 0 |
| #387 | Medir la cobertura de tests de la app en `ci-mobile` | 1 |
| | **Total** | **1,5** |

### PBI 12a · Abandonar y expulsar (#12)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 12a.1 | Diseño común de abandonar, expulsar y reportar (12a y 12b) | #366 | diseño | 1,5 |
| 12a.2 | Servidor: abandonar y expulsar con herencia | #367 | implementación | 5 |
| 12a.3 | App: abandonar y expulsar en Partida | #368 | implementación | 4 |
| 12a.4 | Tests de aceptación de la 12a | #369 | pruebas | 2 |
| 12a.5 | Manual y comprobación en producción de la 12a | #370 | documentación | 1 |
| | | | **Total PBI 12a** | **13,5** |

### PBI 12b · Reportar una misión o una conducta (#364)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 12b.1 | Servidor: reportes y su borrado con la cuenta | #371 | implementación | 3 |
| 12b.2 | App: reportar y ver los reportes del máster | #372 | implementación | 3 |
| 12b.3 | Tests de aceptación de la 12b | #373 | pruebas | 1,5 |
| 12b.4 | Manual y comprobación en producción de la 12b | #374 | documentación | 0 |
| | | | **Total PBI 12b** | **7,5** |

### PBI 14 · Ghostmark Wrapped y borrado de datos al cerrar (#14)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 14.1 | Diseño del Wrapped y del borrado al cerrar | #375 | diseño | 1,5 |
| 14.2 | Servidor: Wrapped y borrado de los datos al cerrar | #376 | implementación | 4 |
| 14.3 | App: historias del Wrapped y compartir como imagen | #377 | implementación | 5 |
| 14.4 | Tests de aceptación de la 14 | #378 | pruebas | 2 |
| 14.5 | Manual y comprobación en producción de la 14 | #379 | documentación | 1 |
| | | | **Total PBI 14** | **13,5** |

### PBI 16 · Entradas tardías (#16)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 16.1 | Servidor: entrar en una partida empezada | #380 | implementación | 3,5 |
| 16.2 | App: unirse a una partida ya empezada | #381 | implementación | 2 |
| 16.3 | Tests de aceptación de la 16 | #382 | pruebas | 2 |
| 16.4 | Manual y comprobación en producción de la 16 | #383 | documentación | 0,5 |
| | | | **Total PBI 16** | **8** |

### PBI 17 · Importar el horario lectivo desde el calendario (#17)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 17.1 | App: importar el horario desde un fichero .ics | #384 | implementación | 3 |
| 17.2 | Tests de aceptación de la 17 | #385 | pruebas | 1 |
| 17.3 | Manual y comprobación en producción de la 17 | #386 | documentación | 0 |
| | | | **Total PBI 17** | **4** |

### PBI 13a · Avisos al móvil (#13)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 13a.1 | Diseño de los avisos al móvil y Firebase para el APK | #389 | diseño | 2 |
| 13a.2 | Servidor: envío de los avisos | #390 | implementación | 5 |
| 13a.3 | App: permiso, registro del móvil y avisos | #391 | implementación | 4 |
| 13a.4 | Tests de aceptación de la 13a | #392 | pruebas | 2 |
| 13a.5 | Manual y comprobación en producción de la 13a | #393 | documentación | 1 |
| | | | **Total PBI 13a** | **14** |

### PBI 13b · Disputas marcadas en Inicio (#388)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 13b.1 | Servidor: disputas en la lista de partidas | #394 | implementación | 1 |
| 13b.2 | App: disputa marcada en la carta y en Inicio | #395 | implementación | 2 |
| 13b.3 | Tests de aceptación de la 13b | #396 | pruebas | 1 |
| 13b.4 | Manual y comprobación en producción de la 13b | #397 | documentación | 0 |
| | | | **Total PBI 13b** | **4** |

### PBI 15 · Amigos e invitaciones directas (#15)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 15.1 | Diseño de amigos e invitaciones | #398 | diseño | 1,5 |
| 15.2 | Servidor: amigos e invitaciones | #399 | implementación | 4 |
| 15.3 | App: lista de amigos e invitar a una partida | #400 | implementación | 4 |
| 15.4 | App: bandeja de invitaciones y aceptar | #401 | implementación | 3 |
| 15.5 | Tests de aceptación de la 15 | #402 | pruebas | 2 |
| 15.6 | Manual y comprobación en producción de la 15 | #403 | documentación | 1 |
| | | | **Total PBI 15** | **15,5** |

### PBI 18 · Acceso con Google (#32)

| N.º | Tarea | Issue | Tipo | Estimación (h) |
|--|--|--|--|--|
| 18.1 | Diseño del acceso con Google y cliente de Google en EAS | #404 | diseño | 1,5 |
| 18.2 | Servidor: cuenta con Google | #405 | implementación | 3 |
| 18.3 | App: «Continuar con Google» | #406 | implementación | 3 |
| 18.4 | Tests de aceptación de la 18 | #407 | pruebas | 1,5 |
| 18.5 | Manual y comprobación en producción de la 18 | #408 | documentación | 0,5 |
| | | | **Total PBI 18** | **9,5** |

### Capacidad restante

| Parte | Puntos | Horas estimadas | Capacidad restante (h) |
|--|--|--|--|
| Inicio (91 h) | — | — | 91 |
| Defectos y mejoras | — | 1,5 | 89,5 |
| 12a (#12) | 8 | 13,5 | 76 |
| 12b (#364) | 5 | 7,5 | 68,5 |
| 14 (#14) | 8 | 13,5 | 55 |
| 16 (#16) | 5 | 8 | 47 |
| 17 (#17) | 3 | 4 | 43 |
| 13a (#13) | 8 | 14 | 29 |
| 13b (#388) | 3 | 4 | 25 |
| 15 (#15) | 8 | 15,5 | 9,5 |
| 18 (#32) | 5 | 9,5 | 0 |

Pila del sprint: 9 PBI y 53 puntos de historia, 41 tareas, 8 defectos y una mejora, 91 h. Si el sprint se retrasa, sale primero la 18, después la 15, la 13b, la 13a, la 17, la 16 y la 12b.
