# Aceptación de la PBI 16 — Entradas tardías

**Tarea 16.3 (#382).** `AceptacionEntradaTardiaTest` comprueba los tres criterios, con un test por cada caso que nombran, mediante la API HTTP real de la 16.1, con partidas arrancadas e inscripciones realizadas a través de la API.

| Criterio | Test | Resultado esperado |
| --- | --- | --- |
| 1. Entrada permitida | `criterio1ConPermisoElJugadorEntraDirectamenteEnJuego` | La consulta por código indica que se puede entrar. Tras aceptar las normas, el jugador aparece en «Mis partidas» y en los inscritos, y puede abrir su carta como vivo. |
| 1. Entrada rechazada | `criterio1SinPermisoElJugadorNoQuedaInscrito` | La consulta por código indica que no se puede entrar. El alta devuelve 409 `PARTIDA_NO_ABIERTA`, los inscritos siguen siendo los mismos y la partida no aparece para el solicitante. |
| 2. Inserción en la cadena | `criterio2LaInsercionConservaUnSoloCicloYCambiaElObjetivoDelCazador` | Las cartas muestran que el cazador elegido recibe al recién llegado como objetivo y este recibe el objetivo anterior del cazador. Los demás objetivos se conservan y recorrer la cadena visita a todos una vez antes de volver al principio. |
| 2. Posición al azar | `criterio2LaPosicionDelRecienLlegadoSeSorteaEntreLosCazadores` | En doce partidas iguales de tres jugadores, quien pasa a perseguir al recién llegado no es siempre el mismo por orden de inscripción. Que saliera siempre el mismo por azar tiene una probabilidad de unas 6 entre un millón. |
| 3. Misión de biblioteca | `criterio3InclusoConIaElRecienLlegadoRecibeUnaMisionDeBibliotecaSinRevision` | Incluso en una partida de IA con una misión aprobada, la carta del recién llegado muestra una misión activa de la biblioteca, sin revisión del máster. |

En el criterio 2 se comprueba la cadena que resulta de cualquier posición elegida por el sorteo. Para el criterio 3 se lee en PostgreSQL el origen de la misión que muestra la carta. El flujo de QR y enlace en la app corresponde a la 16.2 (#381).

## Ejecución

Desde `backend/`, con Java 21 y Docker disponible para Testcontainers:

```bash
./mvnw -B -Dtest=AceptacionEntradaTardiaTest test
./mvnw -B clean verify
```
