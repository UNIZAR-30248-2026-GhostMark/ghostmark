<!-- Instantánea congelada: no se edita. -->
> **Instantánea S4 · Pila del sprint**, tal como quedó en la planificación del 28 de noviembre de 2026: objetivo, capacidad, PBI elegidas con sus puntos de historia y sus tareas estimadas en horas-persona, comprobadas contra los issues #366-#386 y #389-#403 de GitHub, los defectos de la app #353-#357 y #359-#361 y la mejora #387. La pila del producto de la que se partió está en [`S4-antes-de-planificar.md`](S4-antes-de-planificar.md), con los criterios de cada PBI.

# Pila del sprint 4

## Objetivo del sprint

**La partida se completa de principio a fin: cualquiera puede abandonarla o reportar, el máster expulsa, al cerrar cada jugador recibe su Wrapped para compartir y los datos de la partida se borran; además, se puede entrar tarde e importar el horario.** Con la 13a y la 13b, también llegan los avisos al móvil y las disputas se ven en Inicio, y con la 15, los amigos.

Lo decidió el Dueño del Producto, Imad Habib Jali, el 2026-11-28. Al acabar el sprint 3 se jugaba una partida entera con horarios, zonas y disputas, pero nadie podía salir de ella y al cerrarla no quedaba nada para el jugador. Con la 12a, la 12b y la 14 el lanzamiento 1 tiene todo lo que nombra el Plan de Producto (abandonos, reportes y Wrapped); la 16 y la 17 completan la carga hasta la velocidad del sprint 3. Al ver que Alejo, Sergio y Diego aún tenían horas antes del tope de la hoja de costes, se añadieron al final los avisos al móvil, partidos en 13a y 13b, y después la 15, con tareas solo para ellos tres: el informe final y la presentación se estiman en unas 20 h. Del lanzamiento 1 solo queda fuera la 18 (acceso con Google), que depende de configuración externa y es la que menos valor aporta.

## Capacidad del equipo

El sprint 4 acaba con la presentación final del 10 de diciembre: el trabajo va del 30 de noviembre al 8 de diciembre. La velocidad del sprint 3 fue de 29 puntos de historia en unos siete días laborables; se planifican 29 puntos y, al final de la prioridad, 19 más (13a, 13b y 15) que se pueden hacer con las horas libres de Alejo, Sergio y Diego: 48 puntos. Las tareas se estiman de forma optimista y las de menos de 1 h cuentan 0 h. Cada persona declara las horas que puede dedicar del 30 de noviembre al 8 de diciembre y la capacidad es su suma; la tabla lleva las horas del reparto. Las actividades Scrum y la gestión van aparte, en el 27 % que la hoja de costes suma sobre el desarrollo.

| Persona | Desarrollo (h) | Scrum y gestión, 27 % (h) | Total del sprint (h) |
|--|--|--|--|
| Imad Habib Jali | 10,5 | 2,8 | 13,3 |
| Alejo Beamonte Andreu | 22,5 | 6,1 | 28,6 |
| Sergio Saura Oliva | 25,5 | 6,9 | 32,4 |
| Diego Simón Íñiguez | 26 | 7 | 33 |
| **Total** | **84,5** | **22,8** | **107,3** |

## PBI y tareas

Por cada PBI elegida (en orden de prioridad): se le asigna el milestone `S4`, se parte en tareas (issues con la etiqueta `tarea`, *sub-issue* de su PBI) y se resta su total. Antes se restan los defectos. Las tareas no llevan orden ni persona asignada. Cada tarea es de una sola capa (app, servidor o documentación) y de una sola persona; los tests de aceptación y el manual van aparte, al final de cada PBI. La 12a y la 12b comparten la tarea de diseño y después se hacen a la vez.

### Defectos y mejoras (se restan antes)

| Issue | Qué | Estimación (h) |
|--|--|--|
| #353 | El APK usa el icono por defecto de Android (entra en el APK 0.5.0) | 0,5 |
| #354 | Icono lejos del texto en «Borrar mi cuenta» y «Copiar enlace» | 0 |
| #355 | Inicio ordena las partidas de la más antigua a la más nueva | 0 |
| #356 | «Zonas seguras» y «Ver disputas» salen después del resto en Partida | 0 |
| #357 | Contador «Misiones IA» que siempre marca 0 | 0 |
| #359 | «Mi código» deja fuera las tres últimas cifras | 0,5 |
| #360 | Título «MIS» en lugar de «MIS DISPUTAS» | 0 |
| #361 | Mapa de zonas a pantalla completa sin la tarjeta del aviso (y su captura del manual) | 0,5 |
| #387 | Medir la cobertura de tests de la app en `ci-mobile` y, si baja del 75 %, subirla (1 h de reserva) | 2 |
| | **Total** | **3,5** |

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
| 13a.1 | Diseño de los avisos y APK 0.5.0 con los módulos nativos (martes 1) | #389 | diseño | 3 |
| 13a.2 | Servidor: envío de los avisos | #390 | implementación | 5 |
| 13a.3 | App: permiso, registro del móvil y avisos | #391 | implementación | 4 |
| 13a.4 | Tests de aceptación de la 13a | #392 | pruebas | 2 |
| 13a.5 | Manual y comprobación en producción de la 13a | #393 | documentación | 1 |
| | | | **Total PBI 13a** | **15** |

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

### Capacidad restante

| Parte | Puntos | Horas estimadas | Capacidad restante (h) |
|--|--|--|--|
| Inicio (84,5 h) | — | — | 84,5 |
| Defectos y mejoras | — | 3,5 | 81 |
| 12a (#12) | 8 | 13,5 | 67,5 |
| 12b (#364) | 5 | 7,5 | 60 |
| 14 (#14) | 8 | 13,5 | 46,5 |
| 16 (#16) | 5 | 8 | 38,5 |
| 17 (#17) | 3 | 4 | 34,5 |
| 13a (#13) | 8 | 15 | 19,5 |
| 13b (#388) | 3 | 4 | 15,5 |
| 15 (#15), si hay capacidad | 8 | 15,5 | 0 |

Pila del sprint: 8 PBI y 48 puntos de historia, 36 tareas, 8 defectos y una mejora, 84,5 h. El compromiso es de 40 puntos (todas menos la 15, 69 h); la 15 entra si hay capacidad y se confirma o se saca el viernes 4, mirando el burndown. Si después el sprint se retrasa, sale primero la 13b, después la 13a, la 17, la 16 y la 12b.
