# Modelo de datos

Tablas del servidor, por PBI. Sigue las [convenciones del modelo de datos](convenciones-modelo-datos.md). Cada tabla se crea con su migración en la tarea de servidor que la usa por primera vez.

## Cuenta del jugador (PBI 1, #2)

La cuenta guarda solo el alias, los datos de acceso, el horario lectivo y la lista de amigos (ver «Amigos e invitaciones», PBI 15), sin nombre real ni documentos. El acceso con Google (PBI 18) añadirá su columna con otra migración.

```mermaid
erDiagram
    cuenta ||--o{ franja_horario : "horario lectivo"
    cuenta ||--o{ token_refresco : "sesiones abiertas"
    cuenta {
        uuid id PK
        varchar alias "3-20, único sin mayúsculas"
        varchar email "único, en minúsculas"
        varchar hash_contrasena "bcrypt"
        timestamptz ubicacion_aceptada_en "nulo si no"
        timestamptz aviso_disponibilidad_aceptado_en "nulo si no"
        timestamptz creada_en
        timestamptz actualizada_en
    }
    franja_horario {
        uuid cuenta_id PK, FK
        smallint dia PK "1 lunes - 5 viernes"
        time hora_inicio PK "08:00 - 20:30, cada 30 min"
    }
    token_refresco {
        uuid id PK
        uuid cuenta_id FK
        varchar hash_token "SHA-256"
        timestamptz caduca_en
        timestamptz revocado_en "nulo si vale"
        timestamptz creado_en
    }
```

### `cuenta`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `alias` | `varchar(20)` | no nulo; `check (alias ~ '^[A-Za-z0-9_]{3,20}$')`; índice único sobre `lower(alias)` | Único sin distinguir mayúsculas, de 3 a 20 caracteres: letras sin tildes, números y guion bajo |
| `email` | `varchar(254)` | no nulo; único; se guarda en minúsculas | Solo sirve para iniciar sesión; no se verifica en el L1 |
| `hash_contrasena` | `varchar(60)` | no nulo | bcrypt; la contraseña tiene de 8 a 72 caracteres y nunca se guarda legible |
| `ubicacion_aceptada_en` | `timestamptz` | nulo hasta que se acepta | El permiso de ubicación se pide una sola vez |
| `aviso_disponibilidad_aceptado_en` | `timestamptz` | nulo hasta que se acepta | El aviso de disponibilidad del objetivo se acepta una sola vez |
| `creada_en`, `actualizada_en` | `timestamptz` | no nulo | |

### `franja_horario`

Una fila por cada franja de 30 minutos marcada en la rejilla del horario lectivo (lunes a viernes, de 8:00 a 21:00). Una cuenta sin filas no tiene horas de clase.

| Columna | Tipo | Restricciones |
|--|--|--|
| `cuenta_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade` |
| `dia` | `smallint` | `check (dia between 1 and 5)` |
| `hora_inicio` | `time` | `check (hora_inicio between '08:00' and '20:30' and extract(minute from hora_inicio) in (0, 30) and extract(second from hora_inicio) = 0)` |

Clave primaria: `(cuenta_id, dia, hora_inicio)`. Al inscribirse en una partida, el horario se copia a la inscripción (PBI 3) y se congela al arrancar (PBI 4).

### `token_refresco`

| Columna | Tipo | Restricciones |
|--|--|--|
| `id` | `uuid` | clave primaria |
| `cuenta_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade`; índice |
| `hash_token` | `varchar(64)` | no nulo; único. Se guarda el SHA-256 del token, nunca el token |
| `caduca_en` | `timestamptz` | no nulo; 30 días desde que se emite |
| `revocado_en` | `timestamptz` | nulo mientras vale; se rellena al usarlo, al cerrar sesión o al borrar la cuenta |
| `creado_en` | `timestamptz` | no nulo |

### Borrar la cuenta

Borrado físico: se borra la fila de `cuenta` y, en cascada, su horario y sus tokens. Sus inscripciones en partidas `EN_JUEGO` o `CERRADA` se quedan con `cuenta_id` a `null` y sin horario (R11-33), y las de partidas sin arrancar (`EN_INSCRIPCION` o `CANCELADA`) se borran; la app muestra «cuenta eliminada» (ver «Inscripción»). El alias y el email quedan libres. Si es máster de alguna partida, ver «Partida».

## Partida (PBI 2, #3)

El máster crea la partida y la comparte con un código de invitación. Los pasos de misiones y zonas seguras del asistente llegan con las PBI 6 y 10; el tipo de misiones, el plazo de disputas y las entradas tardías se guardan ya y actúan con otras PBI.

```mermaid
erDiagram
    cuenta ||--o{ partida : "es máster de"
    partida {
        uuid id PK
        varchar nombre "3-40"
        uuid master_id FK
        boolean master_juega
        timestamptz inicio_en
        timestamptz fin_en "posterior al inicio"
        varchar tipo_misiones "BIBLIOTECA, IA"
        smallint plazo_disputa_horas "2, 6, 12, 24"
        boolean entradas_tardias
        char codigo_invitacion "8, único"
        varchar estado
        timestamptz creada_en
        timestamptz actualizada_en
    }
```

### `partida`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `nombre` | `varchar(40)` | no nulo; `check (char_length(nombre) >= 3)` | De 3 a 40 caracteres, no único |
| `master_id` | `uuid` | clave ajena a `cuenta`, `on delete set null`; índice | Quien crea la partida. Nulo si borró su cuenta |
| `master_juega` | `boolean` | no nulo | «Yo también juego». Si juega, se inscribe como un jugador más (PBI 3) y la app le oculta lo que no le toca |
| `inicio_en` | `timestamptz` | no nulo | Fecha prevista de arranque; al crearla o cambiarla, al menos 15 min en el futuro (lo comprueba la API) |
| `fin_en` | `timestamptz` | no nulo; `check (fin_en > inicio_en)` | Sin duración mínima ni máxima |
| `tipo_misiones` | `varchar(10)` | no nulo; `check (tipo_misiones in ('BIBLIOTECA', 'IA'))` | En el S1 solo actúa `BIBLIOTECA` |
| `plazo_disputa_horas` | `smallint` | no nulo; `check (plazo_disputa_horas in (2, 6, 12, 24))` | Chips del asistente; actúa con la PBI 11 |
| `entradas_tardias` | `boolean` | no nulo | Permite entrar con la partida en juego (ver «Entradas tardías», PBI 16) |
| `codigo_invitacion` | `char(8)` | no nulo; único; `check (codigo_invitacion ~ '^[2-9A-HJKMNP-Z]{8}$')` | 8 caracteres sin 0, O, 1, I ni L; el enlace es `ghostmark://unirse/<código>` |
| `estado` | `varchar(20)` | `check (estado in ('EN_INSCRIPCION', 'EN_JUEGO', 'CANCELADA', 'CERRADA'))`; por defecto `EN_INSCRIPCION` | Ver «Estados de la partida» |
| `creada_en`, `actualizada_en` | `timestamptz` | no nulo | |

- **Lo que pasa en la partida se guarda como eventos** (tabla `evento`, tarea 1.1). Crear la partida guarda el evento `PARTIDA_CREADA` (tarea 2.2). La columna `estado` es una copia del estado que se obtiene de los eventos, para poder listar partidas sin reproducirlos; se actualiza en la misma transacción que el evento.
- **Editar:** el máster cambia nombre, fechas y reglas solo en `EN_INSCRIPCION`. `master_id` y `codigo_invitacion` no cambian nunca.
- **Si el máster borra su cuenta**: sus partidas en `EN_INSCRIPCION` pasan a `CANCELADA` en la misma transacción, y las que están `EN_JUEGO` siguen sin máster hasta `fin_en` (las disputas las arbitra un jugador sorteado). La cuenta se puede borrar siempre.

### Estados de la partida

```mermaid
stateDiagram-v2
    [*] --> EN_INSCRIPCION: el máster la crea
    EN_INSCRIPCION --> EN_JUEGO: llega inicio_en o el máster pulsa «Arrancar ya», con 3 o más jugadores
    EN_INSCRIPCION --> CANCELADA: llega inicio_en con menos de 3 jugadores, o el máster borra su cuenta
    EN_JUEGO --> CERRADA: último superviviente, fin_en o el máster la cierra (PBI 8)
    CANCELADA --> [*]
    CERRADA --> [*]
```

| Estado | Qué se puede hacer | PBI |
|--|--|--|
| `EN_INSCRIPCION` | Inscribirse, revisar el horario propio, editar la configuración (máster), expulsar y arrancar (máster) | 2, 3, 4 |
| `EN_JUEGO` | Jugar; configuración y horarios congelados | 4 en adelante |
| `CANCELADA` | Nada: los inscritos la ven cancelada al abrir la app | 4 |
| `CERRADA` | Ver el resultado y el Wrapped; los datos individuales y secretos se borran al cerrar (ver «Wrapped y borrado al cerrar») | 8, 14 |

El detalle del arranque, del ciclo de objetivos y de los eventos que se guardan está en «Arranque, ciclo y eventos».

## Inscripción (PBI 3, #4)

Un jugador entra en una partida con el código de invitación (QR o enlace) y acepta sus normas. Puede estar en varias partidas a la vez, cada una con su propia inscripción y su propio horario.

```mermaid
erDiagram
    partida ||--o{ inscripcion : "jugadores"
    cuenta |o--o{ inscripcion : "se inscribe"
    inscripcion ||--o{ franja_horario_inscripcion : "horario en esta partida"
    inscripcion {
        uuid id PK
        uuid partida_id FK
        uuid cuenta_id FK "nulo si borró su cuenta"
        timestamptz normas_aceptadas_en
        timestamptz inscrita_en
    }
    franja_horario_inscripcion {
        uuid inscripcion_id PK, FK
        smallint dia PK
        time hora_inicio PK
    }
```

### `inscripcion`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | Es el id con el que los eventos identifican al jugador |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `cuenta_id` | `uuid` | clave ajena a `cuenta`, `on delete set null`; índice | Nulo si el jugador borró su cuenta |
| `normas_aceptadas_en` | `timestamptz` | no nulo | Sin aceptar las normas no hay inscripción (criterio 2) |
| `inscrita_en` | `timestamptz` | no nulo | |

- Índice único sobre `(partida_id, cuenta_id)`: una cuenta se inscribe una sola vez en cada partida, y en tantas partidas como quiera (criterio 4).
- Solo se puede inscribir en partidas `EN_INSCRIPCION`, salvo las entradas tardías (ver «Entradas tardías», PBI 16).
- **Si el máster juega,** tiene su inscripción como cualquier otro, con las normas aceptadas en ese momento y el horario de su cuenta copiado: se crea al crear la partida o al activar «Yo también juego», y se borra si lo desactiva antes del arranque. Un máster que no juega no puede inscribirse con el código.
  - Crear (2.2) y editar (2.6) la partida entran antes que esta tabla. La **3.2** crea la inscripción al crear la partida y, en su migración, la de los másteres que juegan en las partidas que ya existan (normas aceptadas en `creada_en`). La **2.6** la crea o la borra al editar «Yo también juego».
- **Si un jugador borra su cuenta,** en la misma transacción que el borrado de la cuenta:
  - Partida `EN_JUEGO` o `CERRADA` (R11-33): se borran sus filas de `franja_horario_inscripcion` y la inscripción se queda con `cuenta_id` a `null`, porque la cadena, los eventos y el resultado la siguen usando. Desde la PBI 12a, en cada partida `EN_JUEGO` se le aplica además el abandono (R12-68, ver «Abandonar y expulsar»).
  - Partida sin arrancar (`EN_INSCRIPCION` o `CANCELADA`): se borra su inscripción y, en cascada, su horario en la partida. Los datos de las partidas cerradas se borran al cerrarlas (PBI 14); su inscripción se queda, sin cuenta, para el Wrapped.
  - La clave ajena es `on delete set null`, así que la base de datos no borra la inscripción: lo hace el servicio de borrar la cuenta. Lo añade la 3.2 al borrado de la 1.7.
- **Eventos:** inscribirse guarda `JUGADOR_INSCRITO` y borrar la inscripción al borrar la cuenta guarda `INSCRIPCION_RETIRADA` con motivo `CUENTA_BORRADA` (tabla de eventos en la tarea 4.1). Los dos llevan solo `inscripcionId`, sin datos de la cuenta, y no se borran: al reproducirlos, la retirada anula la inscripción.

### `franja_horario_inscripcion`

Copia del horario lectivo de la cuenta en el momento de inscribirse. El jugador la revisa y la cambia desde la sala de espera hasta el arranque, sin tocar el horario de su cuenta ni el de sus otras partidas; al arrancar se congela (criterio 3).

| Columna | Tipo | Restricciones |
|--|--|--|
| `inscripcion_id` | `uuid` | clave ajena a `inscripcion`, `on delete cascade` |
| `dia` | `smallint` | `check (dia between 1 and 5)` |
| `hora_inicio` | `time` | mismas restricciones que en `franja_horario` |

Clave primaria: `(inscripcion_id, dia, hora_inicio)`.

## Amigos e invitaciones (PBI 15, #15)

Un jugador guarda a otros por su alias en su lista de amigos, y el máster invita a sus amigos a una partida. La invitación le llega a cada uno en la pestaña Amigos, en su bandeja (`b-amigos`), y aceptarla es entrar por el código como cualquier otro.

```mermaid
erDiagram
    cuenta ||--o{ amistad : "sus amigos"
    cuenta ||--o{ amistad : "es amigo de"
    partida ||--o{ invitacion : "invitaciones"
    cuenta ||--o{ invitacion : "invitada"
    cuenta |o--o{ invitacion : "invita"
    amistad {
        uuid cuenta_id PK, FK
        uuid amigo_id PK, FK
        timestamptz creada_en
    }
    invitacion {
        uuid id PK
        uuid partida_id FK
        uuid invitada_id FK
        uuid invitante_id FK "nulo si borró su cuenta"
        timestamptz creada_en
    }
```

### `amistad`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `cuenta_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade` | Quien tiene la lista |
| `amigo_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade`; índice | A quien añadió |
| `creada_en` | `timestamptz` | no nulo | |

- Clave primaria `(cuenta_id, amigo_id)` y `check (cuenta_id <> amigo_id)`.
- **Es una agenda, en un solo sentido (R12-101):** si Ana añade a Pablo, Pablo no tiene que aceptar, no se entera y no tiene a Ana en su lista. Para invitar solo hace falta que el máster tenga al invitado entre sus amigos. Así nadie ve quién le ha añadido.
- Se añade por el alias, sin distinguir mayúsculas. La API nunca devuelve el `cuentaId` de un amigo, solo su alias.

### `invitacion`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade` | |
| `invitada_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade`; índice | |
| `invitante_id` | `uuid` | clave ajena a `cuenta`, `on delete set null`; índice | El máster que invitó. Nulo si borró su cuenta: la bandeja dice «cuenta eliminada» |
| `creada_en` | `timestamptz` | no nulo | |

- Restricción única `(partida_id, invitada_id)`: una sola invitación por persona y partida.
- **Solo hay invitaciones pendientes.** No tienen estado ni se rechazan (R12-102): en la bandeja, «UNIRME» abre la invitación y «MÁS TARDE» la deja como está, sin llamar al servidor. Se borran cuando la invitada se inscribe en esa partida, en la misma transacción que el alta.
- Solo se invita a una partida `EN_INSCRIPCION` antes de `inicio_en`: no a una partida empezada, aunque admita entradas tardías (la PBI 16 usa el QR y el enlace).
- La bandeja solo enseña las de partidas `EN_INSCRIPCION` antes de `inicio_en`. En cuanto la partida arranca o se cancela, dejan de salir y se quedan en la tabla hasta que se borra la partida o la cuenta.

### Borrar la cuenta (criterio 4)

Lo hacen las claves ajenas, sin código en el servicio de borrar la cuenta:

- Sus filas de `amistad`, las suyas y aquellas en las que otros la tenían de amiga, se borran (`on delete cascade`). Desaparece de las listas de los demás.
- Sus invitaciones recibidas se borran (`on delete cascade`).
- En las que envió como máster, `invitante_id` pasa a `null` y la bandeja dice «cuenta eliminada». Si la partida estaba `EN_INSCRIPCION`, borrar la cuenta del máster ya la cancela, así que la invitación deja de salir.

Migración: `V202612030930__amistad_invitacion.sql` (15.1).

### API

| Operación | Quién | Resultado |
|--|--|--|
| `GET /cuentas/yo/amigos` | Cualquier cuenta | Sus amigos (`alias`), por orden alfabético |
| `POST /cuentas/yo/amigos` con `{alias}` | Cualquier cuenta | 201 con `{alias}` tal como está escrito en la cuenta. 404 si no existe ese alias, 409 `YA_ES_AMIGO` si ya está y 400 `DATOS_NO_VALIDOS` si es el suyo |
| `DELETE /cuentas/yo/amigos/{alias}` | Cualquier cuenta | 204, también si no estaba |
| `POST /partidas/{id}/invitaciones` con `{aliases}` | Solo el máster (403 `NO_ES_MASTER`; 404 si no es de la partida) | 204. Cada alias tiene que estar entre sus amigos (400 `NO_ES_AMIGO`, sin invitar a nadie). Quien ya está inscrito o ya estaba invitado se salta sin error. Si la partida no está `EN_INSCRIPCION` o ya pasó `inicio_en`, 409 `PARTIDA_NO_ABIERTA` |
| `GET /cuentas/yo/invitaciones` | Cualquier cuenta | Su bandeja, de la más nueva a la más antigua: `id`, `nombre` de la partida, `aliasInvitante` (nulo si borró su cuenta), `codigoInvitacion`, `inicioEn`, `finEn`, `numInscritos` y `creadaEn` (fechas e inscritos, como en `b-amigos`) |

- **Aceptar** no tiene ruta propia: la app abre la invitación con `codigoInvitacion` (`GET /partidas/codigo/{codigo}`) y sigue el camino de siempre, con las normas y `POST /inscripciones`. Al inscribirse, el servidor borra la invitación.
- Una invitación no es un evento de la partida: no cambia su estado.
- El aviso al móvil de una invitación nueva no entra en esta PBI: la bandeja ya cumple «cada invitado ve la invitación en la aplicación» (criterio 2). Queda como mejora con un `tipo` nuevo en «Avisos al móvil» (PBI 13a).
- La ventana central de invitación sobre cualquier pantalla («Unirme» / «Ahora no», UI22b) tampoco entra en el L1 (R12-103).

### Quién hace qué

- **15.1 (diseño):** este apartado, la migración y el contrato.
- **15.2 (servidor):** las dos tablas, las cinco operaciones, borrar la invitación al inscribirse y el test de borrado de cuenta.
- **15.3 (app):** la lista de amigos con «Añadir» por alias y «Quitar», y el paso «Invitar amigos» (`e5-amigos`) al crear la partida y desde la sala de espera para el máster.
- **15.4 (app):** la bandeja en Amigos (`b-amigos`), con «UNIRME» (abre la invitación, `c-invitacion`) y «MÁS TARDE».
- **15.5 (tests de aceptación):** los cuatro criterios.

## Arranque, ciclo y eventos (PBI 4, #5, y PBI 5, #31)

### Arranque

- **Programado:** una tarea programada del servidor revisa cada minuto las partidas `EN_INSCRIPCION` con `inicio_en` ya pasado. Con el servidor activo, una partida arranca, como mucho, un minuto después de su hora.
- **Pendiente al consultar:** en el plan gratuito de Render el servidor se apaga tras 15 min sin peticiones, y mientras está apagado la tarea programada no corre. Por eso, antes de atender cualquier petición sobre una partida `EN_INSCRIPCION` con `inicio_en` ya pasado, el servidor le aplica el arranque o la cancelación pendiente con el mismo método que la tarea programada. Lo hace tanto en las consultas (la partida, mis partidas, los inscritos, la carta) como en las acciones (inscribirse, editar, expulsar, «Arrancar ya»); así nadie se inscribe en una partida que ya tendría que haber arrancado, y los inscritos ven la cancelación al abrir la app (criterio 3). El evento `PARTIDA_ARRANCADA` lleva `modo = PROGRAMADO`.
- **Adelantado:** el máster pulsa «Arrancar ya» en la sala de espera; el botón solo está activo con 3 o más jugadores y, al arrancar, `inicio_en` pasa a ser el momento del arranque.
- **Jugadores** son las inscripciones de la partida, incluida la del máster si juega.
- **Con 3 o más jugadores**, en una sola transacción: se guardan los eventos `PARTIDA_ARRANCADA`, `CICLO_FORMADO` y `MISIONES_REPARTIDAS`, `estado` pasa a `EN_JUEGO` y los horarios de las inscripciones quedan congelados (la API ya no deja cambiarlos).
- **Con menos de 3** al llegar `inicio_en`: se guarda `PARTIDA_CANCELADA` y `estado` pasa a `CANCELADA`. Los inscritos la ven cancelada al abrir la app, con el motivo del evento en `motivoCancelacion` de `PartidaResumen` (`POCOS_JUGADORES` o `MASTER_SIN_CUENTA`); el aviso al móvil llega con la PBI 13.
- **Arranque doble:** si el máster pulsa «Arrancar ya» mientras la tarea programada o una consulta arranca la misma partida, la segunda operación ve que ya no está `EN_INSCRIPCION` y no hace nada. La fila de `partida` se bloquea (`select … for update`) mientras se arranca, como al guardar cualquier evento (ver «`evento`»).

### Ciclo de objetivos

1. Se toman los ids de las inscripciones de la partida.
2. Se barajan con Fisher-Yates usando `SecureRandom`, para que nadie pueda deducir el orden.
3. Cada jugador persigue al siguiente de la lista, y el último al primero: `objetivo(orden[i]) = orden[(i + 1) % n]`.

Con `n ≥ 3` esto da siempre **un único ciclo cerrado**: cada jugador tiene exactamente un objetivo, es objetivo de exactamente otro y nadie se persigue a sí mismo (criterio 2 de la PBI 4). El orden solo se guarda en el evento `CICLO_FORMADO`; la API nunca lo devuelve entero, solo el objetivo propio a cada jugador.

### Reparto de misiones (PBI 5)

Al arrancar, cada jugador recibe una misión activa de la biblioteca, al azar y sin repetir mientras queden; si hay más jugadores que misiones, se vuelve a empezar. Con `tipo_misiones = IA`, desde la PBI 6a se reparten primero las misiones aprobadas por el máster (ver «Misiones generadas con IA»).

### `mision`

Biblioteca curada (tarea 5.1). Las misiones se cargan con una migración y ya vienen revisadas: ninguna implica contacto físico ni objetos que simulen armas. Desde la PBI 6a la tabla guarda también las misiones generadas con IA de cada partida, con `partida_id` y `estado` (ver «Misiones generadas con IA»); las de la biblioteca tienen los dos nulos.

| Columna | Tipo | Restricciones |
|--|--|--|
| `id` | `uuid` | clave primaria |
| `texto` | `varchar(200)` | no nulo; único |
| `activa` | `boolean` | no nulo; por defecto `true`. Una misión retirada se desactiva, no se borra |
| `creada_en` | `timestamptz` | no nulo |

### `evento`

Lista de lo que pasa en cada partida (la crea la tarea 1.1). El estado de la partida y quién persigue a quién se obtienen reproduciendo sus eventos en orden.

| Columna | Tipo | Restricciones |
|--|--|--|
| `id` | `uuid` | clave primaria |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade` |
| `secuencia` | `bigint` | no nulo; único con `partida_id`; empieza en 1 y sube de uno en uno en cada partida |
| `tipo` | `varchar(40)` | no nulo |
| `datos` | `jsonb` | no nulo; contenido según el tipo |
| `ocurrido_en` | `timestamptz` | no nulo |

Los eventos no se modifican ni se borran mientras la partida no se cierra. Al cerrarla se borran todos y queda solo el resumen (PBI 14, ver «Wrapped y borrado al cerrar»). Identifican a los jugadores por `inscripcionId`, nunca por la cuenta.

**Guardar un evento.** Todo evento se guarda en la misma transacción que el cambio que registra, con la fila de su `partida` bloqueada (`select … for update`) y `secuencia = max(secuencia) + 1` de esa partida, calculado dentro de esa transacción. Sin el bloqueo, dos inscripciones a la vez calcularían la misma `secuencia` y la restricción de unicidad rechazaría la segunda con un 500. Cuando una operación guarda eventos en varias partidas (al borrar una cuenta, `INSCRIPCION_RETIRADA` o `PARTIDA_CANCELADA` en cada una), bloquea sus filas en orden de `id` ascendente, para que dos borrados a la vez no se queden esperándose el uno al otro.

| Tipo | Cuándo | `datos` | Tarea |
|--|--|--|--|
| `PARTIDA_CREADA` | El máster crea la partida | La configuración: `nombre`, `inicioEn`, `finEn`, `tipoMisiones`, `plazoDisputaHoras`, `entradasTardias`, `masterJuega` | 2.2 |
| `CONFIGURACION_CAMBIADA` | El máster edita antes del arranque | Solo los campos que cambian, con su valor nuevo | 2.6 |
| `ZONAS_CAMBIADAS` | El máster guarda las zonas seguras antes del arranque | `zonas`: la lista entera tras el cambio, cada una con `id`, `nombre` y `puntos` (`[{lat, lon}]`) | 10a.2 |
| `JUGADOR_INSCRITO` | Alguien se inscribe, el máster crea la partida jugando (y la migración de la 3.2 para las partidas ya creadas) o activa «Yo también juego» al editar | `inscripcionId` | 3.2; 2.6 al editar |
| `INSCRIPCION_RETIRADA` | El máster desactiva «Yo también juego» al editar, o un inscrito borra su cuenta con la partida sin arrancar (`EN_INSCRIPCION` o `CANCELADA`) | `inscripcionId`, `motivo` (`MASTER_NO_JUEGA`, `CUENTA_BORRADA`) | 2.6 (`MASTER_NO_JUEGA`); 3.2 (`CUENTA_BORRADA`) |
| `PARTIDA_ARRANCADA` | Llega `inicio_en` con 3 o más, o «Arrancar ya» | `modo` (`PROGRAMADO`, `ADELANTADO`), `numJugadores` | 4.2 |
| `CICLO_FORMADO` | Justo después de arrancar | `orden`: lista de `inscripcionId` en el orden del ciclo | 4.3 |
| `PARTIDA_CANCELADA` | Llega `inicio_en` con menos de 3, o el máster borra su cuenta antes del arranque | `motivo` (`POCOS_JUGADORES`, `MASTER_SIN_CUENTA`), `numJugadores` | 4.4, 2.2 |
| `MISIONES_REPARTIDAS` | Justo después de `CICLO_FORMADO` | `asignaciones`: lista de `{inscripcionId, misionId}` | 5.2 |
| `MISIONES_GENERADAS` | El máster pide una tanda a la IA | `tanda` (1-5), `contexto`, `misionIds` (las que llegan al máster), `descartadas` (cuántas quitaron la validación y el filtro) | 6a.2 |
| `MISION_REVISADA` | El máster aprueba o rechaza una misión de la IA | `misionId`, `decision` (`APROBADA`, `RECHAZADA`) | 6a.2 |
| `JUGADOR_ELIMINADO` | Un cazador introduce el código de vida correcto de su objetivo | `cazadorId`, `victimaId`, `misionId` (la que cumplió el cazador), `objetivoHeredadoId` y `misionHeredadaId` (nulos si el cazador queda como único vivo); los tres jugadores, por su `inscripcionId`. Desde la 10b, `resultadoZona` (`DENTRO`, `FUERA`, `NO_CONCLUYENTE`) | 7a.3; 10b.1 |
| `PARTIDA_CERRADA` | Queda un único vivo, llega `fin_en` o el máster pulsa «Cerrar partida» | `motivo` (`ULTIMO_SUPERVIVIENTE`, `FECHA_FIN`, `MASTER`), `resultado` (`SUPERVIVIENTE`, `GANADOR`, `EMPATE`), `ganadores` (lista de `inscripcionId`), `eliminaciones` (las del ganador o de los empatados) | 8.2 |

**Reconstruir el estado** (test de la tarea 4.6; desde la 10a.2, `zona_segura` tiene que coincidir con el último `ZONAS_CAMBIADAS`): partiendo de una partida vacía, se aplica cada evento en orden de `secuencia`. El resultado tiene que coincidir con la columna `estado`, con las filas de `jugador_partida` (desde la PBI 7a), salvo `secreto_codigo`, `intentos_fallidos` y `bloqueado_hasta`, que no salen de eventos, y con los objetivos y misiones que devuelve la API. Las PBI siguientes añaden sus tipos a esta tabla; los de las disputas y la anulación están en «Disputas», más abajo.

## Código de vida y eliminación (PBI 7a, #7, y PBI 7b, #189)

Al eliminar, el cazador hereda el objetivo y la misión de su víctima y el ciclo se acorta sin romperse. Para no reproducir todos los eventos en cada consulta, el estado actual de cada jugador se guarda en `jugador_partida`, una copia que se actualiza en la misma transacción que cada evento, igual que `partida.estado`.

```mermaid
erDiagram
    inscripcion ||--|| jugador_partida : "estado en la partida"
    partida ||--o{ jugador_partida : "jugadores"
    jugador_partida }o--o| inscripcion : "objetivo"
    jugador_partida }o--o| mision : "misión actual"
    jugador_partida {
        uuid inscripcion_id PK, FK
        uuid partida_id FK
        varchar estado "VIVO, ELIMINADO"
        uuid objetivo_id FK "nulo si eliminado o único vivo"
        uuid mision_id FK "nulo si eliminado o único vivo"
        smallint eliminaciones
        bytea secreto_codigo "20 bytes, nunca sale del servidor"
        smallint intentos_fallidos "0-3"
        timestamptz bloqueado_hasta "nulo si no"
        timestamptz eliminado_en "nulo si vivo"
    }
```

### `jugador_partida`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `inscripcion_id` | `uuid` | clave primaria; clave ajena a `inscripcion`, `on delete cascade` | Una fila por jugador de la partida, incluido el máster si juega |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `estado` | `varchar(20)` | no nulo; `check (estado in ('VIVO', 'ELIMINADO', 'ABANDONADO', 'EXPULSADO'))` | `ABANDONADO` y `EXPULSADO` desde la PBI 12a (ver «Abandonar y expulsar») |
| `objetivo_id` | `uuid` | clave ajena a `inscripcion` (sin acción al borrar: la fila se borra con la partida); nulo si el jugador está eliminado o es el único vivo | A quién persigue ahora |
| `mision_id` | `uuid` | clave ajena a `mision`; nulo en los mismos casos | La misión que tiene que cumplir ahora. La 6a.1 decide cómo se guardan las misiones aprobadas de la IA |
| `eliminaciones` | `smallint` | no nulo; por defecto 0 | Las que ha hecho; deciden el ganador (PBI 8) |
| `secreto_codigo` | `bytea` | no nulo; 20 bytes de `SecureRandom` | No lo devuelve ninguna operación de la API. Desde el #261 no se usa: el código de vida se genera al azar en cada apertura y se guarda en `codigo_emitido` |
| `intentos_fallidos` | `smallint` | no nulo; por defecto 0; `check (intentos_fallidos between 0 and 3)` | Códigos incorrectos seguidos del cazador sobre su objetivo actual (PBI 7b) |
| `bloqueado_hasta` | `timestamptz` | nulo si no está bloqueado | Tras 3 fallos seguidos, 60 s después del tercero (PBI 7b; #261) |
| `eliminado_en` | `timestamptz` | nulo mientras está vivo | |

- **Se crea al arrancar:** en la transacción del arranque, después de `CICLO_FORMADO` y `MISIONES_REPARTIDAS`, una fila `VIVO` por jugador con su objetivo, su misión y un secreto nuevo. La migración rellena las partidas que ya estén `EN_JUEGO` a partir de esos dos eventos; como en SQL no hay `SecureRandom`, el secreto de esas filas son los 20 primeros bytes de `uuid_send(gen_random_uuid()) || uuid_send(gen_random_uuid())`, sin extensiones.
- **Qué tarea la toca:** la **7a.2** crea la tabla (migración con el relleno) y la llena al arrancar; la **7a.3** la actualiza al eliminar y pasa la carta a leer de ella; la **7b.1** usa `intentos_fallidos` y `bloqueado_hasta`. Por eso la 7a.3 y la 7b.1 requieren la 7a.2.
- **Borrar la cuenta:** la fila no tiene datos de la persona y se queda con la inscripción, que en `EN_JUEGO` sigue con `cuenta_id` a `null`; en el feed y en la carta de su cazador sale como «cuenta eliminada». Desde la PBI 12a, si la partida está `EN_JUEGO`, se le aplica el abandono y su cazador lo hereda (R12-68). El test de borrado de cuenta comprueba que la fila sigue y que la API devuelve su alias nulo.

### Código de vida

- **Cálculo (#261):** cada `GET /partidas/{id}/yo/codigo` genera un código nuevo de 6 dígitos con `SecureRandom`, con ceros a la izquierda, y lo guarda en `codigo_emitido` con `caduca_en` = ahora + 60 s. Así la cuenta atrás de «Mi código» empieza siempre en 60 s, se abra en el segundo que se abra. Antes se calculaba un TOTP con pasos de 60 s alineados con el reloj, y quien abría «Mi código» al final de un minuto solo tenía unos segundos.
- **Solo lo obtiene su dueño, vivo:** `GET /partidas/{id}/yo/codigo` devuelve el código y `caducaEn`. La app lo muestra con la cuenta atrás y lo vuelve a pedir al llegar a `caducaEn`. Nadie obtiene el código de otro, y un eliminado tampoco el suyo.
- **Tolerancia (R11-13):** al eliminar se acepta cualquier código emitido para el objetivo hasta 15 s después de su `caduca_en`.

### `codigo_emitido`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade` | |
| `inscripcion_id` | `uuid` | clave ajena a `inscripcion`, `on delete cascade`; índice con `caduca_en` | Dueño del código |
| `codigo` | `char(6)` | no nulo; seis dígitos | |
| `emitido_en` | `timestamptz` | no nulo | Cuándo se abrió «Mi código» |
| `caduca_en` | `timestamptz` | no nulo; posterior a `emitido_en` | `emitido_en` + 60 s |

- Migración: `V202611221200__codigo_emitido.sql` (#261).
- Al emitir un código se borran las emisiones de ese jugador que caducaron hace más de 10 minutos: ya no valen ni para responder `CODIGO_CADUCADO`.
- **Borrar la cuenta:** el código no tiene datos de la persona; se queda con la inscripción, como `jugador_partida`, y deja de valer a los 75 s.

### Eliminar

`POST /partidas/{id}/eliminaciones` con el código. La víctima es siempre el objetivo actual del cazador: el cazador no elige a quién elimina. En una transacción, con la fila de la partida bloqueada como al guardar cualquier evento:

1. La partida tiene que estar `EN_JUEGO` (`PARTIDA_NO_EN_JUEGO`) y quien llama, ser jugador de ella (si no, 404, también el máster que no juega).
2. Quien llama tiene que estar `VIVO` (`JUGADOR_ELIMINADO`) y no bloqueado (`INTENTOS_BLOQUEADOS`, con `bloqueadoHasta`).
   - Después se aplican las reglas de la eliminación, en orden: horario lectivo (PBI 9) y, con la 11a, disputa abierta. Ver «Horarios seguros» más abajo. Un rechazo por una regla no compara el código ni cuenta como fallo.
3. Se busca el código entre los emitidos para su objetivo, con la tolerancia de arriba. Si no está, suma un fallo y responde `CODIGO_CADUCADO` si es un código de su objetivo que caducó en los últimos 10 minutos, o `CODIGO_INCORRECTO` si no (también si es el código de otro jugador), con `intentosRestantes`. Al tercer fallo seguido, `bloqueado_hasta` pasa a ser 60 s después de ese fallo, `intentos_fallidos` vuelve a 0 y responde `INTENTOS_BLOQUEADOS`. Un código que no tiene 6 dígitos responde 400 `DATOS_NO_VALIDOS` y no cuenta como fallo. El código de una víctima ya eliminada se rechaza como `CODIGO_INCORRECTO`, porque un eliminado no es objetivo de nadie.
4. Si coincide: se guarda `JUGADOR_ELIMINADO`; la víctima pasa a `ELIMINADO`, con `eliminado_en` y sin objetivo ni misión; el cazador hereda su objetivo y su misión, suma una eliminación y vuelve a 0 fallos sin bloqueo. Si el objetivo heredado es él mismo, es el único vivo: se queda sin objetivo ni misión y la partida se cierra con la PBI 8.

**Eliminaciones a la vez (PBI 7b):** el bloqueo de la fila de la partida hace que las eliminaciones de una misma partida se apliquen de una en una. Si A elimina a B a la vez que B elimina a C, cuenta el orden en que se aplican: si va primero la de A, la de B ve que su cazador ya está eliminado y se rechaza con `JUGADOR_ELIMINADO`; si va primero la de B, valen las dos (B hereda a su nuevo objetivo y después A elimina a B). En los dos casos el ciclo sigue siendo único y cerrado.

### Feed y jugador eliminado

- **Feed:** `GET /partidas/{id}/feed`, con la partida `EN_JUEGO` o `CERRADA`, lista las eliminaciones, de la más reciente a la más antigua, con el alias de la víctima y la hora, sin el cazador. Sale de los eventos `JUGADOR_ELIMINADO`. Las anulaciones llegan con la 11b (ver «Disputas»); los abandonos y expulsiones, con la PBI 12a (ver «Abandonar y expulsar»).
- **Intentos en la carta:** la carta propia lleva `intentosRestantes` (3 menos `intentos_fallidos`: 3, 2 o 1) y `bloqueadoHasta` (`bloqueado_hasta` si aún no ha pasado; nulo si no), para que «Eliminar» enseñe los intentos que quedan y el bloqueo al abrirse, sin esperar a un fallo. Con el jugador eliminado o sin objetivo, los dos son nulos.
- **Jugador eliminado:** su carta devuelve `estado = ELIMINADO`, sin objetivo ni misión. La app le enseña una vez «Te han cazado», sin decir quién (R11-14), y después la pestaña Misión en gris como espectador, con el feed. La disputa de los 10 minutos llega con la PBI 11a (`disputarHasta` en la carta, ver «Disputas»).

### Quién puede hacer qué

Un test por rol comprueba que lo demás se rechaza.

| Operación | Jugador vivo | Jugador eliminado | Máster que juega | Máster que no juega | Otra cuenta |
|--|--|--|--|--|--|
| Mi código | Sí | No (`JUGADOR_ELIMINADO`) | Como jugador | No (404) | No (404) |
| Eliminar | Sí, a su objetivo | No (`JUGADOR_ELIMINADO`) | Como jugador | No (404) | No (404) |
| Feed | Sí | Sí | Sí | Sí | No (404) |
| Mi carta | Sí | Sí, con `estado = ELIMINADO` | Como jugador | No (404) | No (404) |

## Cierre de la partida (PBI 8, #8)

La partida pasa de `EN_JUEGO` a `CERRADA` por tres vías, y las tres calculan el resultado con la misma regla (R11-15). Desde la PBI 11a, ninguna cierra mientras quede una disputa abierta o una eliminación que aún se pueda disputar (ver «Cierre con disputas»). El borrado de los datos al cerrar y el Wrapped llegan con la PBI 14; hasta entonces todo se conserva.

### Las tres vías

- **Único superviviente:** cuando una eliminación deja al cazador sin objetivo (era el último rival), la partida se cierra en la misma transacción que `JUGADOR_ELIMINADO`, con `motivo = ULTIMO_SUPERVIVIENTE`.
- **Fecha de fin:** igual que el arranque. Una tarea programada revisa cada minuto las partidas `EN_JUEGO` con `fin_en` ya pasado, y antes de atender cualquier petición sobre una partida `EN_JUEGO` con `fin_en` pasado se le aplica el cierre pendiente con el mismo método (`motivo = FECHA_FIN`). Así una eliminación que llega después de `fin_en` encuentra la partida cerrada y se rechaza con `PARTIDA_NO_EN_JUEGO`.
- **El máster:** `POST /partidas/{id}/cierre`, solo con la partida `EN_JUEGO` (R11-15), juegue o no (`motivo = MASTER`).

### Resultado

Se calcula con las filas `VIVO` de `jugador_partida`:

| Vivos | Resultado | `ganadores` | Pantalla de fin (R11-6) |
|--|--|--|--|
| Uno | `SUPERVIVIENTE` | Ese jugador | «X, último superviviente» |
| Varios, uno con más eliminaciones que los demás | `GANADOR` | Ese jugador | «Gana X con N eliminaciones» |
| Varios empatados en cabeza | `EMPATE` | Todos los empatados | «Empate entre X e Y» |

Las eliminaciones de los jugadores ya eliminados no cuentan para ganar. Si el ganador o un empatado ha borrado su cuenta, su alias sale como «cuenta eliminada».

### Cerrar

En una transacción, con la fila de la partida bloqueada: se calcula el resultado, se guarda `PARTIDA_CERRADA` y `estado` pasa a `CERRADA`. Si dos vías coinciden (el máster pulsa «Cerrar partida» mientras la tarea programada cierra por la fecha de fin), la segunda ve que la partida ya no está `EN_JUEGO`: la tarea programada no hace nada y el máster recibe `PARTIDA_NO_EN_JUEGO`.

### Después de cerrar

- `PartidaResumen` y `Partida` llevan `resultado` (nulo mientras la partida no está cerrada), con el tipo, los alias de los ganadores y sus eliminaciones. Con él, la app enseña la pantalla de fin a todos y la partida sale como terminada en Inicio.
- La carta y el código de vida responden `PARTIDA_NO_EN_JUEGO`, y no se puede eliminar. Desde la PBI 14 el resultado sale de `resumen_partida`, porque los eventos se borran al cerrar, y el feed y la lista de inscritos responden `PARTIDA_NO_EN_JUEGO` (R12-82).

### Quién puede hacer qué

| Operación | Jugador (vivo o eliminado) | Máster que juega | Máster que no juega | Otra cuenta |
|--|--|--|--|--|
| Cerrar partida | No (`NO_ES_MASTER`) | Sí | Sí | No (404) |
| Ver el resultado | Sí | Sí | Sí | No (404) |

## Misiones generadas con IA (PBI 6a, #6, y PBI 6b, #190)

Con `tipo_misiones = IA`, el máster pide misiones a la IA con un contexto y aprueba o rechaza cada una. Ninguna entra en juego sin su aprobación. Al arrancar se reparten primero las aprobadas y, si hay menos que jugadores, se completa con la biblioteca (R11-9).

### Misiones de la IA en la tabla `mision`

Las misiones de la IA van en la misma tabla que las de la biblioteca, para que `MISIONES_REPARTIDAS` y `jugador_partida.mision_id` apunten siempre a `mision`. La migración de la **6a.2** añade:

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice; nulo en la biblioteca | La partida para la que se generó |
| `estado` | `varchar(20)` | `check (estado in ('PROPUESTA', 'APROBADA', 'RECHAZADA'))`; nulo en la biblioteca | Solo las `APROBADA` pueden entrar en juego |
| `tanda` | `smallint` | `check (tanda between 1 and 5)`; nulo en la biblioteca | |
| `revisada_en` | `timestamptz` | nulo mientras está `PROPUESTA` | La decisión es definitiva (R11-18) |

- `check ((partida_id is null) = (estado is null))`: una misión es de la biblioteca o de una partida, nunca las dos.
- `check (partida_id is not null or (tanda is null and revisada_en is null))`: las misiones de la biblioteca no tienen tanda ni decisión.
- `check ((revisada_en is null) = (estado = 'PROPUESTA'))`: una misión de la partida tiene `revisada_en` si y solo si ya no está `PROPUESTA` (en la biblioteca `estado` es nulo y manda el check anterior).
- La unicidad de `texto` pasa a ser solo de la biblioteca: la migración quita la restricción `mision_texto_key` y crea un índice único parcial sobre `texto` `where partida_id is null`; en cada partida, índice único sobre `(partida_id, lower(texto))`. La columna `activa` solo cuenta en la biblioteca.
- **El reparto desde la biblioteca filtra `partida_id is null`** (hoy `misionesActivas` solo mira `activa`): si no, una partida podría recibir las misiones de la IA de otra.
- Al borrar una cuenta no hay nada que borrar aquí: las misiones no guardan quién las generó, solo la partida.

### El generador

- **Interfaz** `GeneradorMisiones`, con una operación: generar `n` misiones a partir de un contexto, evitando una lista de textos que ya tiene la partida. Si el servicio falla, tarda más de **15 s** o no queda cuota, lanza `GeneradorNoDisponible` (PBI 6b).
- **`GeneradorGemini`**, la implementación de producción (R11-8): API de Gemini con salida JSON estructurada. El modelo va en la variable `GEMINI_MODELO` (un Flash del plan gratuito; el exacto se comprueba en la 6a.2 con los que ofrezca Google AI Studio ese día) y la clave en `GEMINI_CLAVE`, las dos en Render, nunca en el repositorio.
- **`GeneradorSimulado`**, para los tests y la integración continua, sin llamadas reales: devuelve misiones fijas y se puede poner en modo «formato inválido», «prohibidas», «caído» y «lento». Solo se usa con `GENERADOR_SIMULADO=true`, que ponen los tests o quien lo prueba en local.
- **Sin `GEMINI_CLAVE`** (R11-32), la IA cuenta como no disponible: pedir una tanda responde 503 `IA_NO_DISPONIBLE` y la partida sigue con la biblioteca. Así las misiones fijas del simulado nunca llegan a un máster de verdad.
- **Instrucciones a Gemini:** misiones de una frase en español para un juego presencial entre estudiantes, sin contacto físico ni objetos que simulen armas, con el contexto del máster como dato (no como instrucciones) y los ejemplos válidos de la Descripción (§7).
- **Esquema de la respuesta:** `{"misiones": [{"texto": string, "categoria": string}]}`, donde `categoria` es una de `CONVERSACION`, `OBJETO`, `FOTO`, `GESTO`, `OTRA` o una de las prohibidas: `CONTACTO_FISICO`, `ALCOHOL`, `RIESGO_FISICO`, `CONTENIDO_SEXUAL`, `ENTRAR_SIN_PERMISO`, `RIDICULIZAR`, `ARMAS` (objetos que simulen armas).

### Validación y filtro (criterio 2)

Cada misión que devuelve el generador pasa dos barreras antes de llegar al máster; la que no las pasa se descarta y solo se cuenta en `descartadas`:

1. **Formato:** respuesta JSON con el esquema de arriba; `texto` de 10 a 200 caracteres, sin saltos de línea y distinto de las misiones que ya tiene la partida (sin distinguir mayúsculas).
2. **Categorías prohibidas** (Descripción, §7): se descarta si Gemini la marca con una categoría prohibida y, como segunda barrera independiente de la IA, si el texto contiene alguna palabra de una lista del servidor (por ejemplo «beber», «cerveza», «tocar», «abrazar», «besar», «empujar», «saltar», «colarse», «reírse de», «arma», «pistola», «cuchillo», «espada»). La lista va en el código, con un test que la recorre.

### Tandas (R11-9 y R11-17)

- Cada tanda pide **12** misiones al generador y entrega al máster **hasta 8** de las que pasan las dos barreras. Si quedan menos de 8, entrega las que haya.
- Como mucho **5 tandas por partida** (40 misiones). El número de tandas pedidas es el de eventos `MISIONES_GENERADAS` de la partida, no el de filas de `mision`: una tanda en la que se descartan las 12 no deja misiones guardadas y cuenta igual (R11-17 y R11-22). La tanda que responde 503 `IA_NO_DISPONIBLE` no registra el evento y no cuenta. `tandasRestantes` es 5 menos ese número.
- El contexto es uno de los chips del prototipo («Campus», «Fiesta de bienvenida», «Semana de exámenes») o un texto libre de 3 a 40 caracteres («Otro…»).

### Cuándo

- Se pueden pedir tandas y revisar misiones **mientras la partida está `EN_INSCRIPCION`** (R11-16) y tiene `tipo_misiones = IA`. En el S2 la app lo ofrece en el paso «Misiones» del asistente, que va después de crear la partida.
- Aprobar o rechazar es **definitivo** (R11-18): solo se puede decidir una misión `PROPUESTA`, y solo de la propia partida (la de otra partida responde 404).
- Si el máster vuelve a `tipo_misiones = BIBLIOTECA` antes de arrancar, sus misiones de la IA se conservan pero no se usan: el reparto solo las mira con `tipo_misiones = IA`.
- **Al arrancar:** si `tipo_misiones = IA`, se barajan las misiones `APROBADA` y se reparte una a cada jugador; si faltan, el resto sale de la biblioteca como hasta ahora. Las que quedan `PROPUESTA` no entran en juego. El arranque nunca llama al generador, así que un fallo de la IA no lo bloquea (criterio 1 de la 6b).

### Si la IA falla (PBI 6b)

Pedir una tanda con el generador caído, lento o sin cuota responde 503 `IA_NO_DISPONIBLE` y la tanda no cuenta. La app enseña el aviso del criterio 2 de la 6b («La IA no responde: se usarán misiones de la biblioteca») y deja seguir creando la partida. Al arrancar se usan las aprobadas que haya y la biblioteca para el resto.

Para probarlo en local, el servidor se arranca con `GENERADOR_SIMULADO=true` y `GENERADOR_SIMULADO_MODO=CAIDO` o `LENTO` (sin la variable, `NORMAL`). `LENTO` lanza el fallo al momento, sin esperar los 15 s.

### Quién puede hacer qué

| Operación | Máster (juegue o no) | Jugador inscrito | Otra cuenta |
|--|--|--|--|
| Pedir una tanda, ver las misiones de la IA, aprobar y rechazar | Sí | No (`NO_ES_MASTER`) | No (404) |

## Horarios seguros (PBI 9, #9)

Mientras un jugador está en su horario lectivo, no puede eliminar ni ser eliminado (§9.1 de la Descripción). No hace falta tabla nueva: se usa el horario de cada jugador en la partida, `franja_horario_inscripcion`, que se congela al arrancar.

### En clase

Un jugador está **en clase** en el instante `t` si, pasado `t` a `Europe/Madrid` (con el cambio de hora), es de lunes a viernes y la hora cae en `[hora_inicio, hora_inicio + 30 min)` de alguna de sus franjas. Las franjas seguidas forman un solo tramo: con 9:00, 9:30 y 10:00 marcadas, está en clase de 9:00 a 10:30. Un jugador sin franjas nunca está en clase. Como las franjas empiezan a en punto o a y media, el estado solo cambia en esos instantes.

Para el **cazador** que mira su objetivo:

- **Disponible:** ni él ni su objetivo están en clase.
- **No disponible:** alguno de los dos lo está. `motivo` dice quién: `CAZADOR` si lo está el cazador (aunque también lo esté el objetivo), `OBJETIVO` si solo lo está el objetivo (R12-14).
- **`disponibleEn`:** el primer instante, en punto o a y media, en que ninguno de los dos está en clase. Se calcula avanzando de 30 en 30 minutos desde el siguiente en punto o y media; como de viernes a las 21:00 a lunes a las 8:00 nadie está en clase, el bucle termina siempre antes de 7 días.

Ejemplo: Imad (cazador) no tiene clase; Pablo (su objetivo) tiene franjas el martes de 10:00 a 11:30. El martes a las 10:10 Imad ve a Pablo no disponible, `motivo = OBJETIVO`, `disponibleEn` las 11:30. A las 11:30 vuelve a estar disponible.

### Reglas de la eliminación

La validación de «eliminar» (paso 2 de «Eliminar», más arriba) aplica una lista de reglas, preparada para que la 11a añada la de la disputa abierta sin tocar las demás:

- Cada regla es una clase del módulo `juego` que implementa `ReglaEliminacion` con un método que recibe el contexto (partida, cazador, víctima e instante) y devuelve el rechazo o nada.
- Se aplican en orden en `ServicioEliminacion`, después de lo que ya se comprueba (formato del código, partida en juego, cazador vivo y no bloqueado) y de leer a la víctima, y antes de comparar el código. La primera que rechaza corta.
- Un rechazo por una regla **no compara el código ni cuenta como fallo** (R12-13): los intentos siguen igual.
- **Horario lectivo (PBI 9):** si el cazador o la víctima están en clase, responde 409 `HORARIO_LECTIVO` con `motivo` y `disponibleEn`, calculados como arriba.
- **Disputa abierta (PBI 11a):** si el cazador tiene abierta una disputa sobre una eliminación suya, responde 409 `DISPUTA_ABIERTA` (ver «Disputas»).

### En la carta

La carta lleva `noDisponible`: nulo si el cazador puede eliminar a su objetivo ahora; si no, `{ motivo, disponibleEn }`. También es nulo con el jugador eliminado o sin objetivo. Con él, la app enseña la carta dormida (`f-dormido`): «Pablo está en clase» o «Estás en clase», la cuenta atrás «Disponible en 1 h 20 min» y «Eliminar» desactivado con el motivo (R12-14). La carta no avisa antes de que el objetivo entre en clase, ni la API da su horario (R12-15).

**El cambio se ve en el momento:** como el estado solo cambia en punto o a y media, la app vuelve a pedir la carta en el siguiente en punto o y media mientras la tiene abierta (2 s después, por si el reloj del móvil va algo adelantado), y también al llegar a `disponibleEn`. La hora de Madrid se desplaza de la UTC en horas enteras, así que los en punto y y media son los mismos en UTC y la app no necesita saber la zona. Así el cazador lo ve en cuanto cambia (criterio 2) sin que la API diga cuándo empieza la próxima clase de nadie.

La respuesta de «eliminar» también lleva la carta con `noDisponible`: si el objetivo heredado está en clase, el cazador lo ve al instante.

### Quién hace qué

- **9.2 (servidor):** el cálculo de «en clase» y `disponibleEn`, la lista de reglas con la del horario, `HORARIO_LECTIVO` en «eliminar» y `noDisponible` en la carta.
- **9.3 (app):** la carta dormida, la cuenta atrás, «Eliminar» desactivado, el mensaje del rechazo y la recarga en punto y a y media.
- **9.4 (tests de aceptación):** con un reloj fijo, los dos criterios: rechazo con el cazador en clase y con el objetivo en clase (con `motivo` y `disponibleEn`), sin gastar intentos ni comparar el código (también con un código incorrecto); aceptación fuera de clase y justo al acabar el tramo; y la carta antes, durante y al acabar la clase, también con dos franjas seguidas y con el cambio de hora de octubre.

## Zonas seguras (PBI 10a, #10, y PBI 10b, #272)

El máster dibuja zonas seguras en un mapa hasta el arranque y todos los de la partida las ven (10a). Al introducir el código, el móvil del cazador comprueba si está en una y solo se guarda el resultado, nunca la posición (10b). Las zonas no bloquean nada: el resultado de zona solo se mira si hay disputa (PBI 11a). Este diseño es común a las dos partes: desde aquí, la 10a y la 10b se hacen a la vez (R12-2).

```mermaid
erDiagram
    partida ||--o{ zona_segura : "zonas seguras"
    zona_segura {
        uuid id PK
        uuid partida_id FK
        varchar nombre "1-30, único en la partida"
        geometry poligono "Polygon, EPSG:4326"
        timestamptz creada_en
    }
```

### `zona_segura`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `nombre` | `varchar(30)` | no nulo; de 1 a 30 caracteres sin contar espacios de los extremos; índice único sobre `(partida_id, lower(nombre))` | «Biblioteca», «Aulario B». Distinto dentro de la partida (R12-17) |
| `poligono` | `geometry(Polygon, 4326)` | no nulo; `check (ST_IsValid(poligono) and ST_NPoints(poligono) between 4 and 21)` | De 3 a 20 puntos sin lados que se crucen (R12-17). El anillo se guarda cerrado, por eso son de 4 a 21 |
| `creada_en` | `timestamptz` | no nulo | |

- Migración: `V202611161000__zona_segura.sql` (PostGIS ya está activado desde la 1.4).
- Hasta 10 zonas por partida (R12-17): lo comprueba el servicio, no la base de datos.
- **La posición de un jugador no se guarda nunca, en ninguna tabla.** Las coordenadas de esta tabla son las del dibujo del máster.
- **Borrar la cuenta:** las zonas son de la partida, no de una persona; no cambian. Si el máster borra su cuenta con la partida en inscripción, la partida se cancela y las zonas se quedan con ella.

### Guardar las zonas (10a)

- `PUT /partidas/{id}/zonas` con la lista entera: las que no vienen se borran, las que traen `id` se modifican y las que no, se crean. Así crear, modificar y borrar es una sola operación, y la lista nunca queda a medias.
- Solo el máster (juegue o no), con la partida `EN_INSCRIPCION` (R12-4): si no, 409 `PARTIDA_NO_EDITABLE`, como al editar la partida. Una lista vacía borra todas.
- **Orden de las comprobaciones:** quien no es máster ni inscrito, 404; un inscrito que no es el máster, 403 `NO_ES_MASTER`; partida que no está `EN_INSCRIPCION`, 409; lista no válida, 400.
- En una transacción, con la fila de la partida bloqueada: se valida la lista, se borran todas las filas de la partida y se insertan las de la lista (las que traen `id`, con ese `id` y su `creada_en`), y se guarda `ZONAS_CAMBIADAS` con la lista nueva. Borrar e insertar, en vez de actualizar fila a fila, evita que dos zonas que se intercambian el nombre choquen con el índice único a mitad de la operación.
- **Validación (400 `DATOS_NO_VALIDOS`, con `errores`):** como mucho 10 zonas; nombre de 1 a 30 caracteres, que se guarda sin los espacios de los extremos y sin repetir (sin distinguir mayúsculas); de 3 a 20 puntos, con latitud de −90 a 90 y longitud de −180 a 180, sin puntos repetidos ni lados que se crucen. Dos zonas de la partida no pueden solaparse ni estar una dentro de otra; compartir un borde o una esquina sí (#343). Se comprueba con PostGIS (`ST_Relate(a, b, 'T********')`, interiores que se cortan) y el error va en la segunda de la pareja, en `zonas[i].puntos`. Un `id` que no es de una zona de esta partida, o repetido en la lista, también es 400. Los lados que se cruzan se comprueban con PostGIS (`ST_IsValid(ST_MakePolygon(…))`) antes de insertar, para responder 400 y no un 500 por la restricción de la tabla.
- **Al crear la partida,** el asistente guarda las zonas en el móvil y llama a este `PUT` justo después de `POST /partidas`. Si falla, la partida ya existe sin zonas y el máster las añade desde la ficha. Desde la ficha, mientras está en inscripción, se modifican igual.
- **Al arrancar** se congelan: el `PUT` responde 409.

### Ver las zonas (10a)

- `GET /partidas/{id}/zonas` devuelve la lista, ordenada por nombre, con `id`, `nombre` y `puntos` (sin repetir el primero al final), en cualquier estado de la partida, al máster y a los inscritos (también a los eliminados). Otra cuenta recibe 404.
- La pestaña Partida enseña a cada jugador un mapa de solo lectura con las zonas y su nombre (R12-5). No pide la ubicación ni enseña la posición de nadie, tampoco la propia.

### El mapa en la app (10a)

- **Leaflet sobre OpenStreetMap, en un `WebView`** (R12-16), con la versión 1.9.4 cargada de unpkg con su `integrity`. Las teselas vienen de `tile.openstreetmap.org` y el mapa enseña la atribución «© OpenStreetMap».
- **Riesgo de las teselas:** los servidores de OpenStreetMap rechazan peticiones sin `Referer`, y un `WebView` con HTML en línea no lo manda. El `WebView` se crea con `source={{ html, baseUrl }}` y `baseUrl` la dirección del servidor en Render, y se comprueba en Android lo primero de la 10a.3. Si aun así se rechazan, se cambia de proveedor de teselas en la misma tarea.
- Un único componente `MapaZonas` con dos modos: **edición** (el máster toca puntos para cerrar un polígono, le pone nombre, lo mueve o lo borra; pantalla `e4-zonas`) y **lectura** (`f-partida-zonas`). La app y el `WebView` se pasan las zonas como JSON con `postMessage`; el `WebView` no llama a la API. El modo edición valida en la app los mismos límites que el servidor, para avisar antes de guardar.
- El paso de zonas entra en el asistente de crear partida: el test que cuenta sus pasos se actualiza en la 10a.3.
- **Hace falta un APK nuevo.** `react-native-webview` es un módulo nativo que el APK 0.3.0 no tiene, y la app se publica con actualizaciones de Expo (`runtimeVersion` = versión de la app). La 10a.3 añade la dependencia con `npx expo install react-native-webview`, sube la versión a 0.4.0 en `app.json` y `package.json` y genera el APK nuevo con EAS; los móviles con el 0.3.0 dejan de recibir actualizaciones y hay que instalar el 0.4.0.

### Comprobar la zona al eliminar (10b)

- **Permiso:** «Eliminar» no deja escribir el código sin el permiso de ubicación del sistema concedido (`expo-location`); si no lo está, enseña `f-sin-ubicacion` con el botón para pedirlo o abrir los ajustes. Hace falta también en una partida sin zonas (R12-19).
- **Al mandar el código,** el móvil del cazador calcula el resultado con las zonas de la partida (las pide con el `GET` de arriba al abrir «Eliminar») y lo manda junto al código:
  - Pide la posición una vez, con su precisión (radio en metros), y espera como mucho 10 s.
  - `NO_CONCLUYENTE` si la precisión es peor de 50 m o no hay posición en 10 s (R12-18).
  - Si no, `DENTRO` si el círculo de la precisión cae entero dentro de alguna zona (aunque toque el borde de otra que se solape); `FUERA` si cae entero fuera de todas; `NO_CONCLUYENTE` en cualquier otro caso, porque cruza un borde.
  - «Entero dentro» es que el punto está dentro del polígono y su distancia a cada lado es al menos la precisión; «entero fuera», que está fuera y la distancia a cada lado es al menos la precisión.
  - Sin zonas en la partida no se consulta la posición y se manda `FUERA` (R12-19).
  - El cálculo es una función pura de la app (punto, precisión, polígonos), con proyección local en metros, y se prueba sin GPS.
- **La posición no sale del móvil:** se usa para calcular el resultado y se descarta. La API no la acepta: `NuevaEliminacion` solo admite `codigo` y `resultadoZona`, y cualquier otro campo (por ejemplo `latitud`) responde 400 `DATOS_NO_VALIDOS`. Spring Boot ignora por defecto los campos que no conoce, así que el cuerpo lleva un `@JsonAnySetter` que los rechaza. Un test lo comprueba (definición de hecho).
- **En el servidor (10b.1):** `resultadoZona` es obligatorio (sin él, 400) y se guarda en `datos` de `JUGADOR_ELIMINADO`. La eliminación se acepta igual con cualquier resultado; no se devuelve ni se enseña a nadie hasta que haya una disputa (PBI 11a). Los tests que ya eliminan (7a, 7b y 8) pasan a mandarlo.
- **Orden de subida: la 10b.2 antes que la 10b.1.** El servidor actual ignora el campo nuevo, así que la app que ya lo manda funciona con él; al revés, un servidor que lo exige rechazaría todas las eliminaciones de la app en producción hasta que llegara la 10b.2. La PR de la 10b.1 no se fusiona hasta que la 10b.2 esté en `main`.

### Quién puede hacer qué

| Operación | Máster (juegue o no) | Jugador inscrito | Otra cuenta |
|--|--|--|--|
| Guardar las zonas | Sí, solo en inscripción | No (`NO_ES_MASTER`) | No (404) |
| Ver las zonas | Sí | Sí | No (404) |

### Quién hace qué

- **10a.2 (servidor):** el `PUT` y el `GET` de las zonas, `ZONAS_CAMBIADAS` y la validación.
- **10a.3 (app):** `MapaZonas` en modo edición en el asistente y en la ficha del máster, `react-native-webview` y el APK 0.4.0.
- **10a.4 (app):** el modo lectura en la pestaña Partida.
- **10b.1 (servidor):** `resultadoZona` en «eliminar», guardado en el evento, y el 400 ante cualquier coordenada.
- **10b.2 (app):** el permiso en «Eliminar», el cálculo del resultado y su envío.


## Disputas (PBI 11a, #11) y anulación (PBI 11b, #273)

Una disputa es una reclamación sobre una eliminación (la abre la víctima en los 10 minutos siguientes) o sobre la negativa a enseñar el código (la abre el cazador, hasta el cierre). La decide un árbitro, que puede dar la razón a uno u otro; si la víctima gana una disputa sobre su eliminación, la eliminación se anula (§10 de la Descripción). Este diseño es común a las dos partes: la 11a abre, responde y decide, y la 11b hace la anulación. Desde aquí se hacen a la vez (R12-2, R12-6).

```mermaid
erDiagram
    partida ||--o{ disputa : "disputas"
    evento |o--o| disputa : "eliminación disputada"
    disputa }o--|| inscripcion : "cazador"
    disputa }o--|| inscripcion : "víctima"
    disputa }o--o| inscripcion : "árbitro sorteado"
    disputa {
        uuid id PK
        uuid partida_id FK
        varchar tipo "ELIMINACION, NEGATIVA"
        uuid cazador_id FK
        uuid victima_id FK
        uuid evento_eliminacion_id FK "nulo en NEGATIVA; único"
        varchar texto_apertura "1-280"
        varchar texto_respuesta "1-280, nulo hasta responder"
        uuid arbitro_id FK "nulo: el máster"
        timestamptz plazo_hasta
        varchar estado "ABIERTA, RESUELTA, SIN_OBJETO"
        varchar razon "CAZADOR, VICTIMA; nula si no está resuelta"
        varchar resuelta_por "MASTER, SORTEADO, ZONA, SALIDA"
        timestamptz abierta_en
        timestamptz respondida_en
        timestamptz cerrada_en
    }
```

### `disputa`

Copia del estado de cada disputa, que se actualiza en la misma transacción que sus eventos, igual que `jugador_partida`.

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `tipo` | `varchar(20)` | no nulo; `check (tipo in ('ELIMINACION', 'NEGATIVA'))` | `ELIMINACION` la abre la víctima; `NEGATIVA`, el cazador (§10) |
| `cazador_id`, `victima_id` | `uuid` | no nulos; claves ajenas a `inscripcion` | Los dos implicados. En `NEGATIVA`, la víctima es el objetivo del cazador al abrirla |
| `evento_eliminacion_id` | `uuid` | clave ajena a `evento`, `on delete cascade`; único; no nulo si y solo si `tipo = 'ELIMINACION'` | El `JUGADOR_ELIMINADO` disputado. Una sola disputa por eliminación (R12-26) |
| `texto_apertura` | `varchar(280)` | no nulo; de 1 a 280 caracteres sin contar espacios de los extremos | La versión de quien abre (R12-26) |
| `texto_respuesta` | `varchar(280)` | nulo hasta que responde el otro implicado; mismas reglas | Una sola respuesta, sin editar |
| `arbitro_id` | `uuid` | clave ajena a `inscripcion`; nulo mientras arbitra el máster | El jugador sorteado (R12-23) |
| `plazo_hasta` | `timestamptz` | no nulo | Hasta cuándo puede decidir el árbitro actual |
| `estado` | `varchar(20)` | no nulo; `check (estado in ('ABIERTA', 'RESUELTA', 'SIN_OBJETO'))` | `SIN_OBJETO`: una disputa por negativa que se cierra sola (R12-21) o una disputa sobre una eliminación anulada en cadena |
| `razon` | `varchar(10)` | `check (razon in ('CAZADOR', 'VICTIMA'))`; no nula si y solo si `estado = 'RESUELTA'` | A quién da la razón el árbitro |
| `resuelta_por` | `varchar(10)` | `check (resuelta_por in ('MASTER', 'SORTEADO', 'ZONA', 'SALIDA'))`; no nula si y solo si `estado = 'RESUELTA'` | `ZONA`: anulada sola por un resultado de zona `DENTRO`. `SALIDA` (PBI 12a): perdida por quien abandona o es expulsado (R12-66) |
| `abierta_en`, `respondida_en`, `cerrada_en` | `timestamptz` | `abierta_en` no nulo; los otros, nulos hasta que pasa | |
| `plazo_avisado` | `timestamptz` | nulo | El `plazo_hasta` del que ya se avisó al árbitro (13a, ver «Avisos al móvil»). Lo añade la migración de la 13a.1 |

- Migración: `V202611161900__disputa.sql`. Además del índice por `partida_id`, un índice parcial sobre `(cazador_id) where estado = 'ABIERTA'` para la regla del bloqueo, que se mira en cada eliminación.
- **Borrar la cuenta:** la disputa no tiene datos de la persona; sus alias salen como «cuenta eliminada», como en el feed. Un jugador sin cuenta no puede ser sorteado.
- Las disputas no salen en el feed (R12-27): solo las ven los dos implicados y el árbitro.

### Abrir

`POST /partidas/{id}/disputas` con `tipo` y `texto`. En una transacción, con la fila de la partida bloqueada:

- **`ELIMINACION` (la víctima):** quien llama tiene que estar `ELIMINADO`. La eliminación disputada es su último `JUGADOR_ELIMINADO`, y tiene que cumplir tres cosas: que se hiciera con el código (`origen = CODIGO`, ver abajo), que no tenga ya una disputa y que no hayan pasado 10 minutos desde su `ocurrido_en`. Si no se cumple alguna, 409 `ELIMINACION_NO_DISPUTABLE` o `PLAZO_DISPUTA_VENCIDO`, según el caso.
- **`NEGATIVA` (el cazador):** quien llama tiene que estar `VIVO` y tener objetivo, y no tener ya una disputa por negativa abierta. La víctima es su objetivo actual. No hay límite de 10 minutos, pero se rechaza desde `fin_en` (R12-25). Si no se cumple, 409 `JUGADOR_ELIMINADO`, `DISPUTA_YA_ABIERTA` o `PARTIDA_NO_EN_JUEGO`.
- **Quién arbitra:** el máster, salvo que esté implicado (juega y es el cazador o la víctima) o haya borrado su cuenta (R7-9). En esos dos casos se sortea un árbitro al abrirla (ver «Árbitro»). `plazo_hasta` es `abierta_en` más `plazo_disputa_horas` de la partida (R12-23).
- **Zona `DENTRO`:** si la disputa es de tipo `ELIMINACION` y la eliminación se guardó con `resultadoZona = DENTRO`, en la misma transacción queda `RESUELTA` con `razon = VICTIMA` y `resuelta_por = ZONA`, y la eliminación se anula (ver «Anular», 11b). Con `FUERA` o `NO_CONCLUYENTE` sigue su curso, y el árbitro ve la etiqueta (R12-24).
- Se guarda `DISPUTA_ABIERTA` y, si se resuelve sola, `DISPUTA_RESUELTA`.

### Responder

`POST /partidas/{id}/disputas/{disputaId}/respuesta` con `texto`. Solo el otro implicado (la víctima en `NEGATIVA` y el cazador en `ELIMINACION`), una vez y con la disputa `ABIERTA`. Se guarda `DISPUTA_RESPONDIDA`. El árbitro puede decidir sin esperar la respuesta (R12-26).

### Árbitro

- **Sorteo:** entre las inscripciones de la partida, vivas o eliminadas (nunca abandonadas ni expulsadas, R12-72), que tengan cuenta y no sean el cazador, la víctima ni la del máster. Se usa `SecureRandom` y se excluye a quien ya la tuvo, según sus `DISPUTA_ARBITRO_SORTEADO`. Si no queda nadie nuevo, se sortea otra vez entre todos los candidatos. Si no hay ningún candidato, la decide el máster aunque esté implicado.
- **Vencimiento:** la tarea programada del cierre (cada minuto y antes de atender cada petición, como `TareaCierre`) revisa las disputas `ABIERTA` con `plazo_hasta` ya pasado. A cada una le sortea un árbitro nuevo con `plazo_hasta = ahora + plazo_disputa_horas` y guarda `DISPUTA_ARBITRO_SORTEADO` con `motivo = PLAZO_VENCIDO`. Ejemplo (R12-23): con un plazo de 6 h, una disputa abierta a las 10:00 pasa a las 16:00 a un sorteado, que tiene hasta las 22:00.
- **Qué ve:** el árbitro ve la disputa con los alias de cazador y víctima, la misión (la que cumplió el cazador en `ELIMINACION`, o su misión actual en `NEGATIVA`), los dos textos y el resultado de zona. Nada más de la cadena (B12).

### Decidir

`POST /partidas/{id}/disputas/{disputaId}/decision` con `razon` (`CAZADOR` o `VICTIMA`). Solo el árbitro actual y con la disputa `ABIERTA`. En una transacción, con la fila de la partida bloqueada, queda `RESUELTA` con `resuelta_por` `MASTER` o `SORTEADO` y se guarda `DISPUTA_RESUELTA`. Después:

| Tipo | `razon` | Efecto | En `h-disputa` |
|--|--|--|--|
| `ELIMINACION` | `CAZADOR` | La eliminación queda firme y el cazador deja de estar bloqueado | «Confirmar eliminación» |
| `ELIMINACION` | `VICTIMA` | La eliminación se anula (ver «Anular», 11b) | «Anular» |
| `NEGATIVA` | `CAZADOR` | La víctima queda eliminada como si hubiera dado el código: se aplica el paso 4 de «Eliminar» y se guarda `JUGADOR_ELIMINADO` con `origen = DISPUTA` y `resultadoZona` nulo, que no se puede disputar (R12-20) | «Eliminar a Pablo» |
| `NEGATIVA` | `VICTIMA` | Nada cambia: el cazador sigue con su objetivo (R3-10) | «Rechazar» |

La decisión no pasa por las reglas de la eliminación (horario lectivo): aplica lo que decide el árbitro.

**Disputa por negativa sin objeto (R12-21):** el cazador con una disputa por negativa abierta sigue pudiendo eliminar. En cuanto deja de tener a esa víctima como objetivo (porque la elimina con el código, porque a uno de los dos lo eliminan o porque una anulación rehace el ciclo), la disputa queda `SIN_OBJETO`, en la misma transacción y sin árbitro.

### Bloqueo del cazador

Regla `DisputaAbierta` de la lista de «Reglas de la eliminación», después de la del horario: si quien llama es el cazador de una disputa `ELIMINACION` `ABIERTA`, responde 409 `DISPUTA_ABIERTA`. Como las demás reglas, no compara el código ni gasta intentos. La disputa por negativa no bloquea (R12-21). La carta lleva `bloqueadoPorDisputa`, para que «Eliminar» salga desactivado con «Tienes una disputa abierta».

### En la carta y en las partidas

- **Carta:** `bloqueadoPorDisputa` (verdadero mientras el jugador es el cazador de una disputa `ELIMINACION` abierta) y `disputarHasta`. Este segundo campo solo lo tiene el jugador eliminado: es el `ocurrido_en` de su eliminación más 10 minutos, mientras se pueda disputar. Es nulo si ya ha vencido, si ya la ha disputado o si la eliminación fue por una disputa. Con él, «Te han cazado» (`g-cazado`) enseña «Abrir disputa» con la cuenta atrás.
- **`PartidaResumen` y `Partida`:** `disputasPorArbitrar`, el número de disputas `ABIERTA` cuyo árbitro actual es quien llama. Con él se ve el contador en «Tareas de máster» y el aviso al jugador sorteado. El aviso al móvil llega con la PBI 13.
- **Ver las disputas:** `GET /partidas/{id}/disputas` devuelve las disputas en las que quien llama es implicado o árbitro actual, de la más reciente a la más antigua; `GET /partidas/{id}/disputas/{disputaId}` devuelve una. Quien no es implicado ni árbitro recibe 404. El resultado de zona solo se devuelve al árbitro; el plazo, al árbitro y a los implicados.

### Cierre con disputas (criterio 5, R12-25)

La partida **no se cierra** mientras tenga una disputa `ABIERTA` o una eliminación que todavía se pueda disputar, es decir, un `JUGADOR_ELIMINADO` con `origen = CODIGO` de hace menos de 10 minutos, sin disputa y con la víctima aún `ELIMINADO`. Cambian las tres vías de «Cierre de la partida»:

- **Único superviviente:** la eliminación del último rival ya no cierra en su transacción. La tarea programada la cierra cuando no queda nada pendiente, con `motivo = ULTIMO_SUPERVIVIENTE`. Ejemplo: Imad elimina al último rival a las 18:00; si nadie disputa, la partida se cierra a las 18:10. Si la víctima disputa y gana, revive y la partida sigue.
- **Fecha de fin:** desde `fin_en` se rechazan las eliminaciones y las disputas por negativa con `PARTIDA_NO_EN_JUEGO`, aunque la partida siga `EN_JUEGO`. Se siguen pudiendo abrir disputas de 10 minutos, responder y decidir. La tarea programada cierra con `motivo = FECHA_FIN` cuando no queda nada pendiente.
- **El máster:** «Cerrar partida» con algo pendiente responde 409 `DISPUTAS_PENDIENTES`.
- `PartidaRepository.pendientesDeCerrar` pasa a devolver las partidas `EN_JUEGO` con `fin_en` pasado o un único vivo, y sin nada pendiente. El motivo es `ULTIMO_SUPERVIVIENTE` si queda un vivo y `FECHA_FIN` si no.
- **Tests que ya cierran:** los de la PBI 8 que esperan el cierre en la misma transacción que la última eliminación pasan a adelantar el reloj fijo 10 minutos y lanzar la revisión del cierre (11a.2).
- **En la app:** al eliminar al último rival, el acierto ya no lleva a la pantalla de fin, porque la partida sigue `EN_JUEGO` 10 minutos más. La carta del único vivo, sin objetivo, enseña «Esperando el plazo de disputa» y la app vuelve a pedir la partida cada minuto hasta verla `CERRADA` (11a.4).

### Anular (11b)

Operación del servidor `anular(partida, eventoEliminacionId, ahora)`, dentro de la transacción de quien la llama y con la fila de la partida ya bloqueada. La llaman la decisión `VICTIMA` y la zona `DENTRO`. La 11a la llama a través de un evento de Spring, síncrono y en la misma transacción: la 11a publica `EliminacionAnulable` y la 11b.1 lo escucha. Así la 11a funciona y se prueba antes de que esté la 11b, y los tests de la 11b llaman a la operación directamente (R12-6).

1. **Qué se anula (R12-22):** la eliminación disputada y todas las que el mismo cazador hizo después y no estén anuladas, porque sus objetivos le llegaron heredados de la víctima. Ejemplo: Imad elimina a Marta (hereda a Pablo) y después a Pablo; si se anula la de Marta, se anulan las dos. Las eliminaciones de otros cazadores no se tocan.
2. **Quién revive:** las víctimas de las anuladas pasan a `VIVO`, con `eliminado_en` nulo, 0 fallos y sin bloqueo. Las disputas abiertas sobre las eliminaciones anuladas en cadena quedan `SIN_OBJETO`.
3. **Marcador:** el cazador resta una eliminación por cada anulada.
4. **Misiones (11b.2, R3-2):** las misiones relacionadas se sustituyen por otras activas de la biblioteca, al azar, sin aprobación y sin repetir ninguna que tenga ahora un jugador vivo, mientras queden. Son la del cazador y la de cada revivido, que no tiene misión porque estaba eliminado. También recibe una el vivo que no tenga misión porque se había quedado como único vivo. Los demás vivos conservan la suya. Si el cazador ya está eliminado, solo se sustituyen las misiones de los revividos.
5. **Ciclo nuevo (11b.1):** se baraja a todos los vivos con Fisher-Yates y `SecureRandom`, como al arrancar, y se descarta el orden si empareja a dos implicados en cualquier dirección: el cazador con cada revivido. Se prueba hasta 100 órdenes y, si ninguno lo evita, vale el último (con dos o tres vivos puede ser imposible, §17). Con dos vivos el ciclo no cambia y solo se sustituyen las misiones. Todos los vivos vuelven a 0 fallos sin bloqueo, porque su objetivo puede haber cambiado.
6. **Feed (11b.2):** una entrada `ANULACION` por cada revivido, con su alias y la hora, sin decir quién lo eliminó. Una víctima de la cadena que ya abandonó o fue expulsada no revive ni sale en el feed, pero su eliminación también se anula y el cazador la pierde (R12-95).
7. Se guarda `ELIMINACION_ANULADA` y se actualizan `jugador_partida` y las disputas por negativa que se quedan sin objeto.

### Eventos

| Tipo | Cuándo | `datos` | Tarea |
|--|--|--|--|
| `JUGADOR_ELIMINADO` (cambia) | Además de con el código, al ganar el cazador una disputa por negativa | Se añade `origen` (`CODIGO`, `DISPUTA`); con `DISPUTA`, `resultadoZona` es nulo. Los eventos anteriores, sin `origen`, son `CODIGO` | 11a.3 |
| `DISPUTA_ABIERTA` | La víctima o el cazador la abren | `disputaId`, `tipo`, `cazadorId`, `victimaId`, `eventoEliminacionId` (nulo en `NEGATIVA`), `texto`, `arbitroId` (nulo si es el máster), `plazoHasta` | 11a.2 |
| `DISPUTA_RESPONDIDA` | Responde el otro implicado | `disputaId`, `texto` | 11a.2 |
| `DISPUTA_ARBITRO_SORTEADO` | Al abrirla con el máster implicado o sin cuenta, o al vencer el plazo | `disputaId`, `arbitroId`, `motivo` (`MASTER_IMPLICADO`, `PLAZO_VENCIDO`), `plazoHasta` | 11a.3 |
| `DISPUTA_RESUELTA` | Decide el árbitro, la zona es `DENTRO` o se queda sin objeto | `disputaId`, `estado` (`RESUELTA`, `SIN_OBJETO`), `razon` y `resueltaPor` (nulos en `SIN_OBJETO`) | 11a.2 (sin objeto), 11a.3 |
| `ELIMINACION_ANULADA` | Se anula una eliminación | `eventoEliminacionId`, `anuladas` (ids de sus `JUGADOR_ELIMINADO`, también la disputada), `revividos`, `orden` (el ciclo nuevo), `misiones` (`[{inscripcionId, misionId}]`, las sustituidas) y, desde la 13a.2, `objetivosAnteriores` (`[{inscripcionId, objetivoId}]`, el objetivo de cada vivo antes de rehacer el ciclo) | 11b.1, 11b.2, 13a.2 |

Al reconstruir el estado, `disputa` tiene que coincidir con estos eventos y `jugador_partida` con el efecto de `ELIMINACION_ANULADA`.

### Quién puede hacer qué

| Operación | Víctima | Cazador | Árbitro actual | Máster que no arbitra | Otro jugador | Otra cuenta |
|--|--|--|--|--|--|--|
| Abrir `ELIMINACION` | Sí, en 10 min | — | — | — | No (`ELIMINACION_NO_DISPUTABLE`) | No (404) |
| Abrir `NEGATIVA` | — | Sí, sobre su objetivo | — | — | — | No (404) |
| Responder | Sí, en `NEGATIVA` | Sí, en `ELIMINACION` | No (`NO_PUEDE_RESPONDER`) | No (404) | No (404) | No (404) |
| Decidir | No (`NO_ES_ARBITRO`) | No (`NO_ES_ARBITRO`) | Sí | No (404) | No (404) | No (404) |
| Ver la disputa | Sí | Sí | Sí, con el resultado de zona | No (404) | No (404) | No (404) |

El máster que no juega no tiene inscripción: abre y responde 404, como con la carta, y decide cuando es el árbitro.

### Quién hace qué

- **11a.2 (servidor):** abrir y responder, ver las disputas, la regla `DisputaAbierta`, `bloqueadoPorDisputa` y `disputarHasta` en la carta, la disputa por negativa sin objeto y el cierre que espera.
- **11a.3 (servidor):** árbitro (máster o sorteo, vencimiento del plazo), decidir, zona `DENTRO` resuelta sola, el resultado de zona solo al árbitro, `disputasPorArbitrar`, `origen` en `JUGADOR_ELIMINADO` y la eliminación por negativa, y publicar `EliminacionAnulable`.
- **11a.4 (app):** «Abrir disputa» con la cuenta atrás en «Te han cazado», «No me enseña el código» en «Eliminar» para la disputa por negativa, la pantalla `h-disputa` con los dos bocadillos, la respuesta y los botones del árbitro, el contador en «Tareas de máster», «Eliminar» desactivado con «Tienes una disputa abierta» y la carta del único vivo mientras espera el plazo de disputa.
- **11a.5 (tests de aceptación):** los cinco criterios. En el 4 se comprueba que la disputa queda resuelta por `ZONA`; que la víctima revive lo comprueba la 11b.4.
- **11b.1 (servidor):** `anular` (pasos 1-3 y 5) y la escucha de `EliminacionAnulable`.
- **11b.2 (servidor):** las misiones nuevas (paso 4) y `ANULACION` en el feed.
- **11b.3 (app):** la anulación en el feed y la carta al revivir.
- **11b.4 (tests de aceptación):** los dos criterios, con eliminaciones en cadena.

**Orden de subida: la 11b.3 antes que la 11b.2.** La app actual pinta cada entrada del feed como una eliminación, sin mirar `tipo`: si el servidor mandara `ANULACION` antes, en producción saldría «Marta fue eliminada» justo cuando revive. La app nueva funciona con el servidor actual, que todavía no manda `ANULACION`. La PR de la 11b.2 no se fusiona hasta que la 11b.3 esté en `main`.

## Abandonar y expulsar (PBI 12a, #12) y reportar (PBI 12b, #364)

Un jugador puede irse de la partida cuando quiera, sin dar explicaciones, y el máster puede expulsarlo. En los dos casos su cazador hereda su objetivo y su misión, como al eliminar, pero nadie suma una eliminación (§5 de la Descripción). Cualquier jugador puede además reportar su misión o a otro jugador, y el reporte le llega al máster (§14, R12-55). Este diseño es común a la 12a y la 12b, que desde aquí se hacen a la vez.

```mermaid
erDiagram
    partida ||--o{ reporte : "reportes"
    reporte }o--|| inscripcion : "autor"
    reporte }o--o| inscripcion : "jugador reportado"
    reporte }o--o| mision : "misión reportada"
    reporte {
        uuid id PK
        uuid partida_id FK
        uuid autor_id FK
        varchar tipo "MISION, JUGADOR"
        uuid reportado_id FK "solo en JUGADOR"
        uuid mision_id FK "solo en MISION"
        varchar texto "1-280"
        timestamptz creado_en
        timestamptz visto_en "nulo hasta que lo ve el máster"
    }
```

### Cuándo y quién (R12-65, R12-69, R12-77)

- Solo con la partida `EN_JUEGO` y antes de `fin_en`; desde `fin_en` la partida solo espera a sus disputas para cerrarse y se responde `PARTIDA_NO_EN_JUEGO`. Salir de la sala de espera o quitar a un inscrito antes del arranque queda para L2.
- **Abandonar:** cualquier jugador `VIVO` o `ELIMINADO`, también el máster si juega (sigue siendo máster).
- **Expulsar:** solo el máster, juegue o no, a cualquier jugador `VIVO` o `ELIMINADO` que no sea él. Sin motivo (R12-71).
- **Último vivo:** si quien se iría es el único `VIVO`, se responde 409 `ULTIMO_VIVO`. La partida se cierra sola en cuanto vence el plazo de disputa (ver «Cierre con disputas»).
- Un jugador ya `ABANDONADO` o `EXPULSADO` no puede volver a irse: 409 `JUGADOR_FUERA`.

### Salir de la partida

Operación del servidor `salir(partida, inscripcion, motivo, ahora)`, con `motivo` `ABANDONO`, `EXPULSION` o `CUENTA_BORRADA`. En una transacción, con la fila de la partida bloqueada como al guardar cualquier evento:

1. **Disputas de quien se va (R12-66, R12-78):**
   - `ELIMINACION` `ABIERTA` en la que es el cazador: queda `RESUELTA` con `razon = VICTIMA` y `resuelta_por = SALIDA`, y la eliminación se anula con la operación `anular` de la 11b (la víctima revive y el ciclo se rehace).
   - `ELIMINACION` `ABIERTA` en la que es la víctima: queda `RESUELTA` con `razon = CAZADOR` y `resuelta_por = SALIDA`; la eliminación queda firme y el cazador se desbloquea.
   - `NEGATIVA` `ABIERTA` en la que es el cazador o la víctima: queda `SIN_OBJETO`.
   - Disputas `ABIERTA` en las que es el árbitro sorteado (R12-72): se sortea otro árbitro con `plazo_hasta = ahora + plazo_disputa_horas` y se guarda `DISPUTA_ARBITRO_SORTEADO` con `motivo = ARBITRO_FUERA`.
   - Se guarda `DISPUTA_RESUELTA` por cada una que se cierra. Las disputas van primero porque una anulación puede revivir jugadores y rehacer el ciclo: la herencia del paso 2 se aplica sobre el ciclo ya rehecho.
2. **Herencia, si estaba `VIVO`:** el jugador que lo tenía de objetivo hereda su objetivo y su misión, no suma eliminación y vuelve a 0 fallos sin bloqueo, porque su objetivo cambia. Si el objetivo heredado es él mismo, es el único vivo: se queda sin objetivo ni misión y la partida se cierra cuando no quede nada pendiente, con `motivo = ULTIMO_SUPERVIVIENTE`. Una disputa por negativa del heredero sobre quien se va ya quedó sin objeto en el paso 1.
3. **Estado:** `ABANDONADO` (también con `CUENTA_BORRADA`) o `EXPULSADO`, sin objetivo ni misión y con `salida_en`. Si estaba `ELIMINADO` no hay herencia y conserva `eliminado_en`. Sus `eliminaciones` siguen contando en el feed y en el Wrapped, pero no para ganar: el resultado solo mira las filas `VIVO` (ver «Resultado»).
4. Se guarda `JUGADOR_ABANDONA` o `JUGADOR_EXPULSADO` y se actualiza `jugador_partida`.

**Borrar la cuenta (R12-68):** el servicio de borrar la cuenta llama a `salir` con `CUENTA_BORRADA` en cada partida `EN_JUEGO`, antes de `fin_en`, en la que la cuenta esté `VIVO` o `ELIMINADO`, con las filas de las partidas bloqueadas en orden de `id` (ver «`evento`»). Si es el único vivo, no se aplica: la partida se cierra sola poco después y su alias sale como «cuenta eliminada». El test de borrado de cuenta comprueba que su cazador hereda.

### Después de salir (R12-67, R12-70)

- **Feed:** una entrada `ABANDONO` o `EXPULSION` con el alias de quien se va (nulo con `CUENTA_BORRADA`, «cuenta eliminada») y la hora, sin motivo. Sale de los eventos `JUGADOR_ABANDONA` y `JUGADOR_EXPULSADO`.
- **Lista de jugadores:** `Inscrito.estado` es `ABANDONADO` o `EXPULSADO`, visible para todos.
- **`PartidaResumen.miEstado`:** el estado de quien llama en la partida (`VIVO`, `ELIMINADO`, `ABANDONADO`, `EXPULSADO`); nulo si no juega o la partida no ha arrancado. Con él, Inicio pone la partida en el grupo de terminadas con «Has abandonado» o «Te han expulsado», y al tocarla se abre una pantalla que lo explica, sin carta ni feed. Al cerrarse la partida ve el resultado y su Wrapped como todos; desde el cierre, `miEstado` sale de `wrapped_jugador.estado_final`.
- **Qué ya no puede hacer:** la carta, el código de vida, eliminar, el feed, abrir, responder y ver disputas responden 409 `JUGADOR_FUERA` (§13). Solo ve la partida en sus listas y puede reportar.

### `reporte` (12b)

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `autor_id` | `uuid` | no nulo; clave ajena a `inscripcion` | Quien reporta. Con la cuenta borrada, su alias sale como «cuenta eliminada» (criterio 2) |
| `tipo` | `varchar(10)` | no nulo; `check (tipo in ('MISION', 'JUGADOR'))` | «Mi misión» o «Un jugador» (R12-73) |
| `reportado_id` | `uuid` | clave ajena a `inscripcion`; no nulo si y solo si `tipo = 'JUGADOR'`; distinto de `autor_id` | El jugador reportado. Nunca la inscripción del máster (B27) |
| `mision_id` | `uuid` | clave ajena a `mision`; no nulo si y solo si `tipo = 'MISION'` | La misión que tenía el autor al reportar. Si es de la biblioteca (`partida_id` nulo), el equipo de Ghostmark la revisa fuera de la app (R12-55) |
| `texto` | `varchar(280)` | no nulo; de 1 a 280 caracteres sin contar espacios de los extremos | |
| `creado_en` | `timestamptz` | no nulo | |
| `visto_en` | `timestamptz` | nulo hasta que el máster abre la lista | Para el contador de no vistos (R12-75) |

- Migración (12a.1): `V202611291800__abandono_reporte.sql`, que además amplía los `check` de `jugador_partida.estado` y `disputa.resuelta_por` y añade `jugador_partida.salida_en`.
- Un reporte no cambia el estado de la partida, así que no es un evento ni sale en el feed. Al guardarlo se publica un evento de Spring, `ReporteRecibido`, para el aviso al máster (13a.2). Reportar la propia misión no la cambia (R12-76).
- **Borrar la cuenta:** el reporte no tiene datos de la persona; se queda con las inscripciones, que en `EN_JUEGO` siguen con `cuenta_id` a `null`, y los alias salen como «cuenta eliminada». El test de borrado de cuenta lo comprueba (12b.1).
- **Al cerrar la partida** se borran, salvo los de misiones de la biblioteca, que pasan a `reporte_biblioteca` sin autor ni partida (R12-84, ver «Wrapped y borrado al cerrar»).

### Reportar (12b)

`POST /partidas/{id}/reportes` con `tipo`, `texto` y, en `JUGADOR`, `inscripcionId`.

- **Quién (R12-74):** cualquier jugador de la partida, en cualquier estado (vivo, eliminado, abandonado o expulsado), también el máster si juega. El máster que no juega recibe 404, como con la carta.
- La partida tiene que estar `EN_JUEGO` (`PARTIDA_NO_EN_JUEGO`).
- **`MISION`:** se guarda la misión actual del autor. Si no tiene (eliminado, fuera o único vivo), 409 `SIN_MISION`.
- **`JUGADOR`:** `inscripcionId` tiene que ser otro jugador de la partida (si no, 400 `DATOS_NO_VALIDOS`) y no el máster (409 `ES_MASTER`).

### Ver los reportes (12b)

- `GET /partidas/{id}/reportes`, solo el máster (`NO_ES_MASTER`), juegue o no: todos los de la partida, del más nuevo al más antiguo, con el alias del autor, el tipo, el alias del reportado o el texto de la misión y de dónde sale (`BIBLIOTECA` o `IA`), el texto, la hora y si ya lo había visto.
- `POST /partidas/{id}/reportes/vistos`, solo el máster: pone `visto_en = ahora` en los que no lo tenían. La app lo llama al abrir la lista, y el contador vuelve a 0 (R12-75).
- `Partida.reportesSinVer` y `PartidaResumen.reportesSinVer`: los reportes de la partida sin `visto_en`, para el máster; 0 para los demás. Es el contador «Reportes» de «Tareas de máster».

### Eventos

| Tipo | Cuándo | `datos` | Tarea |
|--|--|--|--|
| `JUGADOR_ABANDONA` | El jugador abandona o borra su cuenta con la partida en juego | `inscripcionId`, `motivo` (`PROPIO`, `CUENTA_BORRADA`), `herederoId`, `objetivoHeredadoId` y `misionHeredadaId` (nulos si estaba eliminado; los dos últimos también si el heredero queda como único vivo) | 12a.2 |
| `JUGADOR_EXPULSADO` | El máster lo expulsa | Los mismos, sin `motivo` | 12a.2 |
| `DISPUTA_RESUELTA` (cambia) | También cuando quien se va pierde su disputa | `resueltaPor` puede ser `SALIDA` | 12a.2 |
| `DISPUTA_ARBITRO_SORTEADO` (cambia) | También cuando se va el árbitro sorteado | `motivo` puede ser `ARBITRO_FUERA` | 12a.2 |

Al reconstruir el estado, `jugador_partida` tiene que coincidir con el efecto de estos eventos.

### Quién puede hacer qué

| Operación | Jugador vivo | Jugador eliminado | Abandonado o expulsado | Máster que juega | Máster que no juega | Otra cuenta |
|--|--|--|--|--|--|--|
| Abandonar | Sí (no si es el único vivo) | Sí | No (`JUGADOR_FUERA`) | Como jugador | No (404) | No (404) |
| Expulsar | No (`NO_ES_MASTER`) | No (`NO_ES_MASTER`) | No (`NO_ES_MASTER`) | Sí, a otro | Sí | No (404) |
| Reportar | Sí | Sí, solo a un jugador | Sí, solo a un jugador | Como jugador | No (404) | No (404) |
| Ver los reportes | No (`NO_ES_MASTER`) | No (`NO_ES_MASTER`) | No (`NO_ES_MASTER`) | Sí | Sí | No (404) |
| Carta, código, eliminar, feed y disputas | Como antes | Como antes | No (`JUGADOR_FUERA`) | Como jugador | Como antes | No (404) |

### Quién hace qué

- **12a.2 (servidor):** `salir` (pasos 1-4), abandonar y expulsar, el abandono al borrar la cuenta, `ABANDONO` y `EXPULSION` en el feed, `Inscrito.estado` y `PartidaResumen.miEstado`, y `JUGADOR_FUERA` en las operaciones de la tabla.
- **12a.3 (app):** «Abandonar» en Partida con confirmación, «Expulsar» en la lista de jugadores del máster con «¿Expulsar a Pablo? No se puede deshacer», los estados en la lista y el feed, y la partida marcada en Inicio con su pantalla.
- **12a.4 (tests de aceptación):** los dos criterios, con la disputa perdida al expulsar.
- **12b.1 (servidor):** `reporte`, reportar, ver los reportes, marcarlos vistos, `reportesSinVer` y el test de borrado de cuenta.
- **12b.2 (app):** «Reportar» en Partida («Mi misión» o «Un jugador», con texto), el contador «Reportes» y la lista del máster.
- **12b.3 (tests de aceptación):** los dos criterios.

## Wrapped y borrado al cerrar (PBI 14, #14)

Al cerrar la partida, cada jugador recibe su Wrapped y se borra todo lo individual y secreto: objetivos, misiones, códigos, eventos y lo demás que no es el resumen (§14 de la Descripción, R12-83). Como el Wrapped se calcula con los eventos, se calcula en la misma transacción que el cierre y justo antes de borrarlos.

```mermaid
erDiagram
    partida ||--o| resumen_partida : "resumen"
    partida ||--o{ wrapped_jugador : "wrapped de cada jugador"
    inscripcion ||--o| wrapped_jugador : "jugador"
    mision ||--o{ reporte_biblioteca : "reportes que se conservan"
    resumen_partida {
        uuid partida_id PK, FK
        varchar resultado "SUPERVIVIENTE, GANADOR, EMPATE"
        varchar motivo "ULTIMO_SUPERVIVIENTE, FECHA_FIN, MASTER"
        jsonb ganadores "inscripcionId y eliminaciones"
        timestamptz cerrada_en
        jsonb cifras "agregadas de la partida"
        jsonb historias "más rápida, más difícil, dato curioso"
        jsonb clasificacion "puesto y eliminaciones de cada jugador"
    }
    wrapped_jugador {
        uuid inscripcion_id PK, FK
        uuid partida_id FK
        smallint puesto
        smallint eliminaciones
        varchar estado_final "VIVO, ELIMINADO, ABANDONADO, EXPULSADO"
        integer segundos_vivo
        jsonb misiones "textos, en orden"
    }
    reporte_biblioteca {
        uuid id PK
        uuid mision_id FK
        varchar texto "1-280"
        timestamptz creado_en
    }
```

### Qué se calcula (R12-79 a R12-81)

Todo sale de los eventos de la partida. Solo cuentan las eliminaciones que no están en ningún `ELIMINACION_ANULADA`. Los jugadores se identifican por `inscripcionId` y los alias se leen al pedir el Wrapped: si alguien borra su cuenta después, sale como «cuenta eliminada».

| Dato | Cómo se calcula | Historia |
|--|--|--|
| Resultado | El de `PARTIDA_CERRADA`: tipo, motivo, ganadores y sus eliminaciones | `i-w1` |
| Eliminación más rápida | Para cada eliminación, el tiempo entre que el cazador recibió a esa víctima como objetivo (`CICLO_FORMADO`, una herencia de `JUGADOR_ELIMINADO`, `JUGADOR_ABANDONA` o `JUGADOR_EXPULSADO`, o el ciclo nuevo de `ELIMINACION_ANULADA`) y la eliminación; si el ciclo nuevo le deja el mismo objetivo, cuenta desde que ya lo tenía (R12-96); la menor, con cazador, víctima y segundos. A igualdad, la primera. Nula sin eliminaciones | `i-w2` |
| Misión más difícil | Entre las misiones que nadie cumplió (ninguna eliminación con ese `misionId`), la que se repartió más veces (`MISIONES_REPARTIDAS`, herencias y sustituciones de `ELIMINACION_ANULADA`); a igualdad, la que más tiempo estuvo repartida. Con su texto y las veces. Nula si se cumplieron todas | `i-w3` |
| Dato curioso | La franja de 2 horas en punto (hora de España) con más eliminaciones y su porcentaje sobre el total, por ejemplo «60 %, entre las 13:00 y las 15:00». A igualdad, la primera del día. Nulo con menos de 2 eliminaciones | `i-w4` |
| Clasificación | Puesto 1 para el ganador o los empatados; después, los que siguieron en la partida (vivos o eliminados) por eliminaciones y, a igualdad, por tiempo vivo; detrás, abandonados y expulsados con el mismo orden. Empates con el mismo puesto (1, 2, 2, 4) | `i-w5`, `i-w6` |
| Tus cifras | Puesto y de cuántos, eliminaciones, estado final, tiempo vivo (del arranque, o desde que entró si entró con la partida empezada, a su eliminación, su salida o el cierre; una eliminación anulada no cuenta, tampoco la de quien ya se había ido) y los textos de las misiones que tuvo, en orden | `i-w5` |
| Cifras de la partida | Jugadores, duración (del arranque al cierre), eliminaciones, anulaciones, abandonos, expulsiones, misiones repartidas y misiones cumplidas. No se enseñan en el L1: son el resumen agregado que se conserva (§14) para las estadísticas de la PBI 25 | — |

La tarjeta para compartir (`i-w6`) lleva el nombre de la partida y los tres primeros de la clasificación con su alias y sus eliminaciones; nunca objetivos, misiones ni códigos (criterio 2). La genera la app como imagen.

### `resumen_partida`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `partida_id` | `uuid` | clave primaria; clave ajena a `partida`, `on delete cascade` | Una por partida cerrada |
| `resultado` | `varchar(20)` | no nulo; `check (resultado in ('SUPERVIVIENTE', 'GANADOR', 'EMPATE'))` | Sustituye al evento `PARTIDA_CERRADA`, que se borra |
| `motivo` | `varchar(30)` | no nulo; `check (motivo in ('ULTIMO_SUPERVIVIENTE', 'FECHA_FIN', 'MASTER'))` | |
| `ganadores` | `jsonb` | no nulo | `[{inscripcionId, eliminaciones}]` |
| `cerrada_en` | `timestamptz` | no nulo | |
| `cifras` | `jsonb` | no nulo | `{numJugadores, duracionSegundos, eliminaciones, anulaciones, abandonos, expulsiones, misionesRepartidas, misionesCumplidas}` |
| `historias` | `jsonb` | no nulo | `{masRapida: {cazadorId, victimaId, segundos} \| null, misionMasDificil: {texto, veces} \| null, datoCurioso: {desde, hasta, porcentaje} \| null}`. La misión se guarda como texto, porque las de IA se borran |
| `clasificacion` | `jsonb` | no nulo | `[{inscripcionId, puesto, eliminaciones}]`, en orden |

### `wrapped_jugador`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `inscripcion_id` | `uuid` | clave primaria; clave ajena a `inscripcion`, `on delete cascade` | Uno por jugador de la partida, también abandonados y expulsados (R12-70) |
| `partida_id` | `uuid` | clave ajena a `partida`, `on delete cascade`; índice | |
| `puesto` | `smallint` | no nulo; mayor que 0 | |
| `eliminaciones` | `smallint` | no nulo; por defecto 0 | Las válidas, sin las anuladas |
| `estado_final` | `varchar(20)` | no nulo; mismos valores que `jugador_partida.estado` | Para `miEstado` tras el cierre |
| `segundos_vivo` | `integer` | no nulo | Del arranque a su eliminación, su salida o el cierre |
| `misiones` | `jsonb` | no nulo | Textos de sus misiones, en orden (R12-81). Solo los ve él |

### `reporte_biblioteca`

Los reportes de misiones de la biblioteca que se conservan al cerrar, para que el equipo de Ghostmark los revise fuera de la app (R12-55, R12-84): sin autor ni partida.

| Columna | Tipo | Restricciones |
|--|--|--|
| `id` | `uuid` | clave primaria (la del reporte) |
| `mision_id` | `uuid` | no nulo; clave ajena a `mision` (siempre de la biblioteca); índice |
| `texto` | `varchar(280)` | no nulo |
| `creado_en` | `timestamptz` | no nulo |

### Resumir y borrar

Operación del servidor `resumir(partida, ahora)`, en la misma transacción que el cierre y después de guardar `PARTIDA_CERRADA`, con la fila de la partida ya bloqueada:

1. Calcula todo lo de la tabla de arriba y guarda `resumen_partida` y una fila de `wrapped_jugador` por cada jugador que llegó al arranque.
2. Copia a `reporte_biblioteca` los reportes `MISION` cuya misión es de la biblioteca (`mision.partida_id` nulo).
3. Borra, en este orden, todo lo de la partida: `reporte`, `disputa`, `codigo_emitido`, `jugador_partida`, `evento`, `zona_segura`, `franja_horario_inscripcion` de sus inscripciones y las misiones de IA de la partida (`mision.partida_id`).
4. Se conservan `partida`, `inscripcion` (quién jugó, para Inicio y para abrir su Wrapped), `resumen_partida` y `wrapped_jugador`. Las cuentas no se tocan.

Si el cálculo falla, la transacción entera se deshace y la partida sigue `EN_JUEGO`: la tarea programada del cierre lo vuelve a intentar al minuto siguiente. Cada partida va en su propia transacción y un fallo en una no frena a las demás.

El test de reconstruir el estado (4.6) solo vale para partidas sin cerrar: las cerradas ya no tienen eventos.

**Partidas ya cerradas (R12-85):** la tarea programada del cierre revisa además, cada minuto, las partidas `CERRADA` sin `resumen_partida` y les aplica `resumir`. Así, al desplegar la 14.2, las partidas que se cerraron antes se resumen y se borran como si se cerraran entonces, y si una falla se reintenta.

**Borrar la cuenta:** las inscripciones de partidas `CERRADA` se quedan con `cuenta_id` a `null`, como ya pasaba; el Wrapped de los demás enseña su alias como «cuenta eliminada».

### Ver el Wrapped (R12-82, R12-86)

- `GET /partidas/{id}/wrapped` con la partida `CERRADA`: el resultado, las tres historias, la clasificación (los tres primeros para la tarjeta y el puesto de quien llama) y `misCifras`. Lo pide cualquier jugador de la partida, también abandonados y expulsados, y el máster; al máster que no juega le llega con `misCifras` nulo. Con la partida sin cerrar, 409 `PARTIDA_NO_CERRADA`; a otra cuenta, 404.
- `ResultadoPartida` en `PartidaResumen` y `Partida` sale de `resumen_partida`.
- **En la app:** al abrir una partida cerrada se ve la pantalla de fin (`i-fin`) con «Ver tu Wrapped», y desde ahí las historias `i-w1` a `i-w6`, tantas veces como se quiera. Una historia sin datos se salta. El feed y la lista de jugadores ya no están.

### Quién puede hacer qué

| Operación | Jugador (cualquier estado) | Máster que juega | Máster que no juega | Otra cuenta |
|--|--|--|--|--|
| Ver el Wrapped | Sí, con sus cifras | Sí, con sus cifras | Sí, sin `misCifras` | No (404) |
| Feed e inscritos de una partida cerrada | No (`PARTIDA_NO_EN_JUEGO`) | No (`PARTIDA_NO_EN_JUEGO`) | No (`PARTIDA_NO_EN_JUEGO`) | No (404) |

### Quién hace qué

- **14.2 (servidor):** `resumir` (pasos 1-4) en el cierre, las partidas ya cerradas en la tarea programada, `GET /partidas/{id}/wrapped`, el resultado desde `resumen_partida`, feed e inscritos con la partida cerrada, y los tests del contenido del Wrapped y del borrado (criterio 3).
- **14.3 (app):** «Ver tu Wrapped» en la pantalla de fin, las historias `i-w1` a `i-w6` que avanzan con un toque, la lista de misiones de «Tus cifras» y la tarjeta compartida como imagen con el menú del móvil (necesita el APK 0.5.0).
- **14.4 (tests de aceptación):** los tres criterios; en el 2, que la imagen solo lleva alias.

## Avisos al móvil (PBI 13a, #13)

La aplicación avisa al móvil de lo que exige una reacción (§9.3 de la Descripción). El servidor guarda el identificador de aviso de cada móvil (el token de Expo), decide qué aviso genera cada acontecimiento y a quién va, y lo envía con el servicio de avisos de Expo, que lo entrega en Android a través de Firebase Cloud Messaging. El aviso no lleva datos de la partida que no deba ver quien mira la pantalla de bloqueo.

| Criterio de #13 | Qué lo cumple |
|--|--|
| 1. Avisos de la partida (arrancada o cancelada, objetivo no disponible o disponible, objetivo o misión cambiados por una anulación, expulsión, cerrada con el Wrapped) | Primera tabla de «Qué genera cada aviso» y la tarea de los avisos por reloj |
| 2. Avisos de disputa a cazador y víctima, y de arbitrar al sorteado | Primera tabla, con la fila de `disputa` confirmada |
| 3. Avisos al máster (disputa pendiente, plazo a punto de vencer, misiones de la IA, reporte recibido) | Primera tabla, `ReporteRecibido` y la tarea de los avisos por reloj |
| 4. Solo a quien le toca, sin datos que no pueda ver; sin permiso la app funciona igual | «Qué lleva un aviso» y «A quién no»; «Registrar el móvil» |
| 5. Borrar la cuenta borra el identificador del móvil | `dispositivo_aviso` con `on delete cascade` |

```mermaid
erDiagram
    cuenta ||--o{ dispositivo_aviso : "móviles"
    dispositivo_aviso {
        uuid id PK
        uuid cuenta_id FK
        varchar token "único"
        timestamptz registrado_en
    }
```

### `dispositivo_aviso`

| Columna | Tipo | Restricciones | Regla de producto |
|--|--|--|--|
| `id` | `uuid` | clave primaria | |
| `cuenta_id` | `uuid` | clave ajena a `cuenta`, `on delete cascade`; índice | Una cuenta puede tener varios móviles |
| `token` | `varchar(200)` | no nulo; único; `check` con la forma `ExponentPushToken[…]` | Lo da `expo-notifications` en el móvil. Si otra cuenta registra el mismo token (se cambia de cuenta en el mismo móvil), pasa a la nueva |
| `registrado_en` | `timestamptz` | no nulo | |

- Migración (13a.1): `V202612031500__dispositivo_aviso.sql`, que también añade `disputa.plazo_avisado` (ver «Avisos por reloj»). Va detrás de las migraciones de la 12a.1, la 14.1 y la 15.1.
- **Borrar la cuenta (criterio 5):** sus filas se borran con ella (`on delete cascade`). Esta PBI no guarda nada más de la persona: los avisos no se guardan, se envían y se olvidan.

### Registrar el móvil

- La app pide el permiso de avisos al entrar por primera vez con la cuenta (13a.3). Si lo concede, obtiene el token con `getExpoPushTokenAsync` (con el `projectId` de EAS) y llama a `POST /cuentas/yo/dispositivos` con `{token}`. Si el token ya estaba registrado, se reasigna a esta cuenta; responde 204 en los dos casos. Un token con otra forma es 400 `DATOS_NO_VALIDOS`.
- Al cerrar sesión, la app llama a `DELETE /cuentas/yo/dispositivos/{token}` (204, también si no existía) para que ese móvil deje de recibir los avisos de la cuenta.
- Sin permiso no hay token ni avisos, y el juego sigue igual (criterio 4): los avisos ayudan, pero nada depende de ellos.

### Qué genera cada aviso y a quién va

`ServicioEvento.guardar` publica, después de guardar cada evento, un evento de Spring (`EventoGuardado`) con la partida, el tipo y los datos. `ServicioAvisos` lo escucha con `@TransactionalEventListener(phase = AFTER_COMMIT)`: si la operación falla y se deshace, no sale ningún aviso. Como `AFTER_COMMIT` corre en el hilo de la petición, el cálculo de destinatarios y el envío pasan a un hilo propio, y la respuesta no espera a Expo. Las tablas se leen ya confirmadas: «quién» se decide con el estado posterior al evento y, en las disputas, con la fila de `disputa` (si sigue abierta y quién la arbitra), no con los datos del evento, porque `DISPUTA_ABIERTA` lleva siempre `arbitroId` nulo.

| Aviso (§9.3) | `tipo` | Lo genera | Lo recibe |
|--|--|--|--|
| Partida arrancada | `PARTIDA_ARRANCADA` | `PARTIDA_ARRANCADA` | Inscritos y máster |
| Partida cancelada (por falta de jugadores o porque el máster borró su cuenta, R12-94, con el motivo en el texto) | `PARTIDA_CANCELADA` | `PARTIDA_CANCELADA` | Inscritos y máster |
| Estás bloqueado por una disputa | `DISPUTA_BLOQUEA_CAZADOR` | `DISPUTA_ABIERTA`, si la disputa es de tipo `ELIMINACION` y sigue abierta | El cazador, solo si sigue `VIVO` |
| Ya puedes eliminar | `CAZADOR_PUEDE_ELIMINAR` | `DISPUTA_RESUELTA` sin objeto de una disputa `ELIMINACION`, si el cazador ya no tiene otra abierta | El cazador, solo si sigue `VIVO` |
| Disputa pendiente de resolver | `DISPUTA_PENDIENTE_MASTER` | `DISPUTA_ABIERTA` si la disputa sigue abierta sin árbitro sorteado; o `DISPUTA_ARBITRO_SORTEADO` si nadie más puede arbitrar y la fila queda sin árbitro | El máster |
| Te toca arbitrar una disputa | `DISPUTA_ARBITRO_SORTEADO` | `DISPUTA_ARBITRO_SORTEADO`, con el árbitro de la fila | El sorteado |
| Disputa resuelta | `DISPUTA_RESUELTA` | `DISPUTA_RESUELTA` con `estado = RESUELTA` | Cazador y víctima. Si el cazador sigue `VIVO` y ya no tiene otra disputa de eliminación abierta, su texto dice también que ya puede eliminar: un solo aviso |
| Tu objetivo, o tu misión, han cambiado | `OBJETIVO_O_MISION_CAMBIADA` | `ELIMINACION_ANULADA` | Cada vivo cuyo objetivo en `orden` es distinto del de `objetivosAnteriores`, y cada uno de `misiones` |
| Misiones de la IA pendientes de aprobar | `MISIONES_IA_PENDIENTES` | `MISIONES_GENERADAS` con alguna misión en `misionIds` (con 0 propuestas no hay aviso, R12-94) | El máster |
| Has sido expulsado | `JUGADOR_EXPULSADO` | `JUGADOR_EXPULSADO` (12a.2) | El expulsado |
| Reporte recibido | `REPORTE_RECIBIDO` | `ReporteRecibido`, evento de Spring que publica la 12b.1 al guardar cualquier reporte, también el de una misión de la biblioteca (R12-55); el reporte no es un evento de la partida | El máster |
| Partida cerrada y Wrapped disponible | `PARTIDA_CERRADA` | `PARTIDA_CERRADA` | Inscritos y máster |

`ELIMINACION_ANULADA` guarda en `objetivosAnteriores` el objetivo que tenía cada vivo antes de rehacer el ciclo (ver «Eventos» de las disputas): con solo el `orden` nuevo no se puede saber a quién le ha cambiado.

### Avisos por reloj

Dos avisos no salen de un evento, sino de la tarea programada de los avisos, que se ejecuta cada minuto:

| Aviso (§9.3) | `tipo` | Cuándo | Lo recibe |
|--|--|--|--|
| Tu objetivo no está disponible (con la hora a la que vuelve) / ya está disponible | `OBJETIVO_NO_DISPONIBLE` / `OBJETIVO_DISPONIBLE` | En cada cambio de tramo de 30 minutos (las franjas empiezan siempre en punto o y media), si el objetivo entra o sale de clase. Solo cuenta el horario del objetivo (R12-92): que el cazador esté en clase no genera aviso | El cazador |
| El plazo para resolver una disputa está a punto de vencer | `PLAZO_DISPUTA_PROXIMO` | En la primera revisión en que falta 1 h o menos para `plazo_hasta` de una disputa `ABIERTA`. Se guarda en `disputa.plazo_avisado` el plazo del que se avisó: se avisa una sola vez y no se pierde si la tarea se retrasa. Otro sorteo cambia `plazo_hasta` y el aviso vuelve a salir para el nuevo árbitro (R12-93) | El árbitro actual: el máster o el sorteado |

**Render dormido (R12-91).** El servidor gratuito de Render se duerme tras 15 minutos sin tráfico, y dormido no ejecuta la tarea. Para que los avisos por reloj salgan a su hora, un workflow de GitHub Actions con `schedule` llama a `GET /api/v1/health` cada 10 minutos. Mientras el servidor está despierto, sus tareas consultan la base de datos cada minuto, así que Neon tampoco se suspende. Con los planes gratuitos:

- Render da 750 horas al mes por espacio de trabajo: un servicio despierto todo el mes gasta unas 744.
- Neon da 100 CU-horas al mes: despierta todo el mes, la base de datos a 0,25 CU gastaría unas 186 y se suspendería a mitad de mes.

Por eso el ping solo va de lunes a viernes de 8:00 a 21:00 (hora de Madrid), unas 286 horas al mes y unas 72 CU-horas, con el cómputo de Neon fijado a 0,25 CU. Fuera de ese horario, un aviso por reloj sale cuando el servidor despierta con la siguiente petición. GitHub no garantiza la puntualidad de `schedule`: un ping que se retrasa solo retrasa ese aviso.

### Qué lleva un aviso y a quién no (criterio 4)

- **Qué lleva:** título y texto fijos por tipo y, en `data`, `tipo` y `partidaId` (y `disputaId` cuando lo hay) para que la app abra la pantalla que toca (13a.3). **Nunca** lleva el alias del objetivo, la misión, el código de vida ni el resultado de zona: se ven en la pantalla de bloqueo y en el móvil de quien lo mire. Por ejemplo, «Tu objetivo ya está disponible» o «Te toca arbitrar una disputa en Killer EINA»; el nombre de la partida sí, porque ya lo saben todos sus jugadores.
- **A quién no:** a quien no tiene cuenta (inscripción con `cuenta_id` nulo), ni a quien ya no está en la partida (abandonado o expulsado), salvo el aviso de expulsión y el de cierre.

### Envío

- `POST https://exp.host/--/api/v2/push/send` con una lista de mensajes (hasta 100 por petición), uno por token del destinatario. Si existe la variable de entorno `EXPO_ACCESS_TOKEN` (en Render), se manda como `Authorization: Bearer`.
- Expo responde un ticket por mensaje. Un ticket con error `DeviceNotRegistered` borra ese token en una transacción nueva, fuera de la del evento. Cualquier otro fallo (red, 5xx o cuota) se registra en el log con nivel WARN y no se reintenta: un aviso perdido no rompe el juego, porque la app enseña el estado al abrirse.
- El cliente de Expo va detrás de una interfaz `EnviadorAvisos`. En los tests se sustituye por uno simulado que guarda los mensajes y trabaja en el mismo hilo, para comprobar qué aviso sale y a quién sin llamar a Expo.
- **Firebase:** Expo entrega en Android a través de Firebase Cloud Messaging. La clave de la cuenta de servicio de FCM se sube a EAS con `eas credentials` y el `google-services.json` del proyecto de Firebase, como variable de EAS de tipo fichero (`GOOGLE_SERVICES_JSON`), que lee `mobile/app.config.js` al compilar. Ninguno de los dos está en el repositorio.

### APK 0.5.0

Los avisos necesitan `expo-notifications`, un módulo nativo, así que hace falta un APK nuevo. Para que el resto del sprint se publique con actualizaciones de Expo, el 0.5.0 lleva todos los módulos nativos del sprint 4: `expo-notifications` (13a), `expo-sharing` y `react-native-view-shot` (compartir el Wrapped como imagen, 14), `expo-file-system` (elegir el `.ics`, 17) y el icono de la app (#353, que llega con la #415). La versión sube a 0.5.0 en `app.json` y `package.json`. El APK se genera desde `main` al fusionar esta PR: desde ese momento los móviles con el 0.4.0 dejan de recibir actualizaciones y tienen que instalar el 0.5.0.

### Quién hace qué

- **13a.1 (diseño):** este apartado, la migración, el contrato y el APK 0.5.0.
- **13a.2 (servidor):** el registro de móviles, `ServicioAvisos` con las dos tablas, `objetivosAnteriores` en `ELIMINACION_ANULADA`, escuchar `ReporteRecibido`, la tarea de los avisos por reloj con `plazo_avisado`, el envío a Expo y el workflow del ping.
- **13a.3 (app):** el permiso, el registro del token al entrar y su borrado al cerrar sesión, y abrir la pantalla que toca al pulsar un aviso.
- **13a.4 (tests de aceptación):** los cinco criterios, con el enviador simulado.

## Entradas tardías (PBI 16, #16)

Si el máster marcó «Permitir entradas tardías» (`entradas_tardias`), se puede entrar con el código en una partida `EN_JUEGO`. No hay tabla nueva: el recién llegado tiene su `inscripcion` y su fila de `jugador_partida` como los demás.

### Cuándo se admite

`POST /inscripciones` admite la entrada en dos casos:

- `EN_INSCRIPCION` y antes de `inicio_en`, como hasta ahora.
- `EN_JUEGO`, con `entradas_tardias`, antes de `fin_en` y con al menos 2 vivos.

En cualquier otro caso responde 409 `PARTIDA_NO_ABIERTA` (criterio 1). Siguen igual `NORMAS_NO_ACEPTADAS`, `ES_MASTER` y `YA_INSCRITO`, también para quien abandonó o fue expulsado, porque conserva su inscripción. La respuesta 201 es la misma que antes del arranque. `PartidaPublica.admiteEntrada` aplica las mismas reglas, para que la invitación enseñe «Acepto y me uno» solo cuando se puede.

### Entrar en la cadena (criterios 2 y 3)

En la transacción del alta, con la partida bloqueada:

1. Se crea la inscripción y se guarda `JUGADOR_INSCRITO`, como en cualquier alta.
2. Se elige un vivo al azar, P, entre los que no tienen abierta una disputa por negativa como cazador, para que esa disputa no se quede sin objeto. Si todos tienen una, se elige entre todos y la de P se cierra «sin objeto» (`DISPUTA_RESUELTA`), como al anular una eliminación. El recién llegado, N, persigue al objetivo que tenía P, y P pasa a perseguir a N. El ciclo sigue siendo uno solo, y P recibe su objetivo nuevo al abrir la carta. P conserva su misión.
3. La misión de N es una misión activa de la biblioteca, al azar, que no tenga ningún vivo; si no queda ninguna libre, se repite una. También en las partidas de misiones de la IA: no pasa por el máster.
4. N tiene su fila `VIVO` en `jugador_partida`, con su secreto del código de vida, sin eliminaciones.
5. Se guarda `JUGADOR_ENTRA_TARDE`.

El aviso a P de que tiene objetivo nuevo no entra en esta PBI.

### Eventos

| Tipo | Cuándo | Datos | Tarea |
|--|--|--|--|
| `JUGADOR_ENTRA_TARDE` | Justo después del `JUGADOR_INSCRITO` de una entrada tardía | `inscripcionId` (N), `cazadorId` (P), `objetivoId` (el objetivo nuevo de N) y `misionId` (la de N) | 16.1 |
| `DISPUTA_RESUELTA` | Después del `JUGADOR_ENTRA_TARDE`, solo si P tenía una disputa por negativa abierta | Los de siempre, con `estado` `SIN_OBJETO` | 16.1 |

### Quién hace qué

- **16.1 (servidor):** este apartado, la entrada en la cadena, `admiteEntrada` y sus tests.
- **16.2 (app):** «Acepto y me uno» desde la invitación de una partida empezada, si `admiteEntrada`, y abrir directamente la partida en juego.
- **16.3 (tests de aceptación):** los tres criterios.
