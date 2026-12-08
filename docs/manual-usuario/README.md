# Manual de usuario

Se escribe a medida que se terminan PBI: cada *pull request* que cambia lo que ve el usuario actualiza la sección correspondiente (definición de hecho). Una sección por funcionalidad, en el orden de la pila, con capturas de la app real.

## 1. Crear la cuenta e iniciar sesión

### 1.1 Crear la cuenta

1. Abre GhostMark. Sale «Iniciar sesión»; pulsa «¿No tienes cuenta? Crear cuenta».
2. En «Te damos la bienvenida a GhostMark», escribe tu alias: de 3 a 20 caracteres, con letras sin tildes, números y guion bajo. Nadie más puede tener el mismo alias, aunque cambien las mayúsculas.
3. Escribe tu email y una contraseña de al menos 8 caracteres. El email solo sirve para iniciar sesión.
4. Pulsa «Continuar». Si el alias o el email ya están en uso, o algún dato no es válido, la app te dice cuál y no crea la cuenta.

<img src="img/f1-a1-bienvenida.png" alt="Pantalla de bienvenida" width="250">

### 1.2 Tu horario lectivo

En las horas en que tienes clase nadie puede cazarte, y tú tampoco puedes cazar (apartado 8).

1. Toca la letra de un día: L, M, X, J o V.
2. Pulsa «+ Añadir franja», ajusta la hora de inicio y la de fin, entre las 08:00 y las 21:00 y en tramos de media hora, y pulsa «Guardar día».
3. Cuando tengas todos los días, pulsa «Siguiente». Si entras desde Perfil, el botón se llama «Confirmar horario».

Puedes cambiarlo más tarde en Perfil, «Mi horario lectivo».

<img src="img/f1-a2-horario.png" alt="Horario lectivo con clase el lunes y el miércoles de 9:00 a 10:00" width="250">

#### Importar el horario desde tu calendario

Si tienes las clases en un calendario, expórtalo como fichero .ics y, en la pantalla del horario, pulsa «Importar calendario (.ics)» y elige el fichero. La rejilla se rellena con tus clases y sustituye a lo que tuvieras marcado. Todavía no se guarda nada: revisa los días, corrige lo que haga falta y pulsa «Siguiente» o «Confirmar horario».

- Solo entran las clases que se repiten cada semana, de lunes a viernes. Las citas sueltas, los fines de semana y las asignaturas que ya han terminado no se importan.
- Si una clase no empieza o no acaba en punto o a y media, se marca entera la franja que toca: una clase de 9:15 a 10:45 ocupa de 9:00 a 11:00. Lo que cae antes de las 08:00 o después de las 21:00 se queda fuera.
- Si el fichero no es un calendario .ics, la app dice «El fichero no es un calendario .ics válido.». Si no tiene ninguna clase que se repita cada semana entre semana, dice «El calendario no contiene clases.» o «El calendario no contiene clases semanales de lunes a viernes dentro del horario de la rejilla.». En los dos casos la rejilla se queda como estaba.

El botón está también en Perfil y en el horario de cada partida (apartado 3.4).

<img src="img/horario-importado.png" alt="Horario lectivo con las clases importadas del calendario" width="250"> <img src="img/horario-importar-error.png" alt="Horario con «El fichero no es un calendario .ics válido.»" width="250">

### 1.3 Ubicación y disponibilidad

Se piden una sola vez, al crear la cuenta. Si cierras la app antes de aceptarlos, te los pide al volver a iniciar sesión.

- **Tu ubicación, a salvo.** Pulsa «Dar permiso» y acepta el permiso que te pide el móvil. Sin él no se puede seguir, porque las zonas seguras dependen de la ubicación. La app solo comprueba si estás en una zona segura en el momento de eliminar, y nunca guarda ni envía dónde estás.
- **Tu disponibilidad.** Pulsa «Acepto». Mientras estás en clase, tu cazador ve una cuenta atrás hasta que vuelvas a estar disponible, pero nunca tu horario ni tu ubicación.

<img src="img/f1-a3-ubicacion.png" alt="Permiso de ubicación" width="250">

### 1.4 Iniciar sesión

1. Al abrir GhostMark, escribe tu email y tu contraseña en «Iniciar sesión».
2. Pulsa «Iniciar sesión». Si alguno no es correcto, la app muestra «Email o contraseña incorrectos» y no entra.

La sesión sigue abierta en el móvil mientras uses la app al menos una vez cada 30 días. Para cerrarla, entra en Perfil y pulsa «Cerrar sesión».

### 1.5 Borrar la cuenta

1. Entra en Perfil y pulsa «Borrar mi cuenta».
2. Confirma con «Borrar cuenta».

Se borran tu alias, tus datos de acceso, tu horario y el identificador que GhostMark usa para enviar avisos a tu móvil. Después ya no podrás iniciar sesión con ese email y tu alias queda libre para otra persona. Borrar la cuenta no se puede deshacer.

## 2. Crear una partida

En Inicio, pulsa «Crear partida». El asistente tiene cinco pasos: nombre y fechas, reglas, misiones, zonas seguras (apartado 9.1) y, con la partida ya creada, compartirla.

### 2.1 Nombre y fechas

1. Escribe el nombre de la partida, de 3 a 40 caracteres.
2. Toca «Empieza» y ajusta el día y la hora con «−» y «+» (la hora va en tramos de media hora); pulsa «Listo». Haz lo mismo con «Termina».
3. Pulsa «Siguiente».

La partida tiene que empezar al menos 15 minutos después de crearla y terminar después de empezar; si no, la app te dice qué corregir y no avanza.

<img src="img/crear-datos.png" alt="Nombre y fechas de la partida" width="250">

### 2.2 Reglas

- **Yo también juego.** Activado, juegas como uno más y la app no te enseña nada que no te toque como jugador; desactivado, solo diriges la partida.
- **Permitir entradas tardías.** Activado, se puede unir gente con el QR o el enlace aunque la partida ya haya empezado ([apartado 3.6](#36-unirse-a-una-partida-empezada)); desactivado, nadie entra una vez empezada.
- **Plazo para resolver disputas.** 2, 6, 12 o 24 horas; por defecto, 12.

Pulsa «Siguiente».

<img src="img/crear-reglas.png" alt="Reglas de la partida" width="250">

### 2.3 Misiones

Elige de dónde salen las misiones de la partida:

- **Biblioteca.** Se usan las misiones revisadas de GhostMark. Pulsa «Crear partida».
- **Generar con IA.** Elige un contexto («Campus», «Fiesta de bienvenida», «Semana de exámenes» u «Otro…», donde lo escribes tú, de 3 a 40 caracteres) y pulsa «Generar misiones». La partida se crea en ese momento y la IA propone una tanda de hasta 8 misiones pensadas para ese contexto.

<img src="img/crear-misiones-ia.png" alt="Paso de misiones con la IA y el contexto" width="250">

Ninguna misión de la IA entra en la partida si no la apruebas tú. La app te las enseña de una en una, con el contador arriba («1 de 8»):

1. Lee la misión y desliza la carta a la derecha para aprobarla o a la izquierda para rechazarla. También puedes pulsar «Aprobar» o «Rechazar».
2. La decisión es definitiva: una misión rechazada no vuelve a salir y una aprobada no se puede quitar.
3. Al revisar la última, la app muestra «Tanda revisada» y cuántas has aprobado.

<img src="img/revisar-mision-ia.png" alt="Misión propuesta por la IA, con Aprobar y Rechazar" width="250"> <img src="img/tanda-revisada.png" alt="Tanda revisada, con otra tanda o continuar" width="250">

Desde ahí, «Pedir otra tanda» trae hasta ocho más con el mismo contexto; el número entre paréntesis son las tandas que te quedan, hasta 5 por partida. «Continuar» lleva a la pantalla para compartirla.

Antes de enseñártelas, GhostMark descarta las que no tienen el formato de una misión y las que tocan algo prohibido, como el contacto físico o los objetos que simulen armas. Por eso una tanda puede traer menos de 8.

**Si la IA no responde.** La IA puede fallar, tardar más de 15 segundos o haber agotado su cuota gratuita. Si pasa al pulsar «Generar misiones», la app vuelve a «Biblioteca» y avisa: «La IA no responde: se usarán misiones de la biblioteca». Pulsa «Crear partida» y sigues con la misma partida, ya con misiones de la biblioteca, o vuelve a «Generar con IA» para intentarlo otra vez. Si falla al pedir otra tanda, el aviso sale debajo de «Tanda revisada»: las misiones que ya aprobaste se mantienen y, si no llegan para todos, el resto sale de la biblioteca («La IA no responde: el resto de misiones saldrán de la biblioteca»). Una tanda que falla no cuenta entre las 5. La partida nunca se queda sin misiones: al arrancar, las que falten salen de la biblioteca.

Al arrancar, cada jugador recibe una de las que aprobaste; si hay menos aprobadas que jugadores, el resto sale de la biblioteca. Las misiones de la IA solo se piden en este paso: si sales con la flecha, la partida se queda con las que hayas aprobado.

### 2.4 Compartirla

La app muestra «¡Partida creada!» con el nombre, el código de invitación, un QR y el enlace de la partida.

- Enséñale el QR a quien quieras invitar, o pulsa «Copiar enlace» y envíaselo. Si el móvil no deja copiarlo, mantén pulsado el enlace para seleccionarlo.
- Si eres el máster, también puedes [invitar directamente a tus amigos](#152-invitar-a-tus-amigos).
- «Ir a la partida» muestra su nombre, estado, máster, fechas y número de inscritos.

Quien abre el enlace con GhostMark instalado ve esa misma partida; si tiene que iniciar sesión o aceptar los permisos, la invitación se conserva hasta terminar. La partida aparece también en tu Inicio.

<img src="img/crear-compartir.png" alt="Compartir la partida con QR y enlace" width="250">

## 3. Unirse a una partida

### 3.1 Entrar por QR o por enlace

- **Con el QR.** En Inicio, pulsa «Unirse». La app pide permiso para usar la cámara la primera vez; acéptalo y apunta al código QR que te enseña el máster. Si el QR no es de una partida de GhostMark, la app avisa y sigue leyendo. Si bloqueaste la cámara, «Abrir ajustes» te lleva a los ajustes del móvil para activarla.
- **Con el enlace.** Abre el enlace que te ha pasado el máster con GhostMark instalado. Si tienes que iniciar sesión o aceptar los permisos de la cuenta, hazlo primero: la invitación se conserva hasta terminar.

Las dos formas llevan a la misma pantalla: el nombre de la partida, su estado, el máster, las fechas y cuántos inscritos tiene. Si el código no existe, la app lo dice. Mirarla no te inscribe.

Si el máster te ha invitado directamente, abre la invitación [desde la pestaña Amigos](#153-aceptar-o-dejar-para-después).

<img src="img/unirse-invitacion.png" alt="Invitación a una partida" width="250">

### 3.2 Aceptar las normas

1. Pulsa «Ver normas».
2. Lee las cuatro normas de la partida: sin contacto físico, sin objetos que simulen armas, zonas y horarios seguros, y puedes abandonar cuando quieras.
3. Pulsa «Acepto y me uno». Solo entonces quedas inscrito; si vuelves atrás sin pulsarlo, no te apuntas.

Si ya estabas inscrito, la app te lo dice y te ofrece «Ir a mis partidas». Si la partida se ha cancelado, o ya ha empezado y no admite entradas tardías, no te deja unirte.

<img src="img/unirse-normas.png" alt="Normas de la partida" width="250">

### 3.3 La sala de espera

Al unirte entras en la sala de espera: la cuenta atrás hasta el inicio y los inscritos, cada uno con su fantasma y su alias, tú también. Si alguien ha borrado su cuenta, aparece como «Cuenta eliminada».

<img src="img/unirse-sala.png" alt="Sala de espera con los inscritos" width="250">

### 3.4 Tu horario en esta partida

Al unirte, la partida copia tu horario lectivo de la cuenta. En la sala, «Revisar mi horario» abre el horario de esta partida: los cambios que hagas ahí solo valen para ella, no para tu cuenta ni para tus otras partidas. Se puede cambiar hasta la hora de inicio; desde entonces queda fijo para toda la partida. Si eres el máster y no juegas, la sala no muestra «Revisar mi horario», porque no tienes horario en la partida.

### 3.5 Varias partidas a la vez

Puedes estar en varias partidas a la vez, aunque coincidan en fechas. Cada una aparece en Inicio con su estado y tiene su propia inscripción y su propio horario.

### 3.6 Unirse a una partida empezada

Si el máster permitió las entradas tardías, puedes unirte con el QR o el enlace mientras la partida siga en juego.

1. La invitación sale con la etiqueta «En juego» y el aviso «Ya ha empezado, pero admite entradas: entrarás en la cadena con una misión de la biblioteca».
2. Pulsa «Ver normas» y después «Acepto y me uno».
3. No pasas por la sala de espera: se abre tu carta y se revela tu objetivo, como al empezar la partida. «Atrás» te lleva a Inicio.

Entras en la cadena en un sitio al azar: un jugador vivo pasa a perseguirte y tú te quedas con el objetivo que tenía él. Los demás siguen con el suyo. Tu misión sale de la biblioteca de GhostMark, aunque la partida use misiones de la IA, y el máster no la revisa. Tu horario en la partida es el de tu cuenta y ya no se puede cambiar.

Si la partida no admite entradas, la invitación dice «¡Llegas tarde!» y «No admite jugadores nuevos. Pídele al máster que te avise de la próxima».

<img src="img/unirse-en-juego.png" alt="Invitación «En juego» que admite entradas" width="250"> <img src="img/unirse-llegas-tarde.png" alt="«¡Llegas tarde!» en una partida que no admite entradas" width="250">

## 4. Arranque y cancelación

### 4.1 Arrancar antes de la hora

Si eres el máster, pulsa la partida en Inicio para abrir su sala de espera: verás «Eres el máster», la cuenta atrás y los inscritos. La sala se actualiza sola cada pocos segundos. «Arrancar ya» empieza la partida en ese momento, sin esperar a la hora de inicio, y solo se activa cuando hay al menos 3 inscritos. Desde entonces, la hora de inicio de la partida es la del arranque.

<img src="img/arranque-sala.png" alt="Sala de espera del máster con «Arrancar ya»" width="250">

### 4.2 La partida empieza

Al llegar la hora de inicio, la partida arranca sola si tiene al menos 3 inscritos. Cada jugador recibe como objetivo a otro jugador, y entre todos forman una única cadena cerrada: nadie se persigue a sí mismo y todos son el objetivo de alguien. Desde ese momento tu horario en esta partida queda fijo.

Si estás en la sala, pasas a «¡La partida ha empezado!»; con el botón atrás vuelves a Inicio. En Inicio, la partida aparece «En juego» y, al pulsarla, se abre directamente tu carta. Si eres el máster y no juegas, se abre «¡La partida ha empezado!» con «Volver a mis partidas», porque no tienes carta.

<img src="img/arranque-empezada.png" alt="La partida ha empezado" width="250">

### 4.3 La partida se cancela

Si a la hora de inicio hay menos de 3 inscritos, la partida no empieza: se cancela. En Inicio aparece como «Cancelada» y, al pulsarla, la pantalla dice «No hay jugadores suficientes», con los inscritos que había y los 3 que hacían falta. Una partida también se cancela si el máster borra su cuenta antes de que empiece, y en ese caso la pantalla lo indica.

<img src="img/arranque-cancelada.png" alt="Partida cancelada por falta de jugadores" width="250">

## 5. Tu objetivo y tu misión

### 5.1 Ver tu carta

Cuando la partida empieza, pulsa «Ver mi carta» en «¡La partida ha empezado!» o pulsa la partida en Inicio. La carta sale boca abajo para que nadie la vea por encima de tu hombro: mantenla pulsada para leer tu objetivo, el alias del jugador al que tienes que eliminar, y tu misión. Al soltarla se vuelve a tapar.

<img src="img/carta-boca-abajo.png" alt="Carta boca abajo" width="250"> <img src="img/carta-vista.png" alt="Carta con el objetivo y la misión" width="250">

Si tu objetivo ha borrado su cuenta, en su lugar pone «Cuenta eliminada».

### 5.2 Solo tú la ves

Tu objetivo y tu misión solo los ves tú. Nadie más puede verlos, tampoco el máster, aunque juegue. Si el máster no juega, no tiene carta.

### 5.3 Las misiones

Si el máster eligió generar las misiones con IA, la tuya es una de las que aprobó. Si no, o si no llegan para todos, sale de una biblioteca de misiones revisadas, y en una misma partida no se repite hasta que se acaban. Ninguna implica contacto físico ni objetos que simulen armas: son cosas como conseguir que tu objetivo te diga la hora o que te recomiende una canción.

## 6. Código de vida y eliminación

Bajo tu carta tienes dos botones: «Mi código» y «Eliminar».

<img src="img/eliminar-carta.png" alt="Carta con «Mi código» y «Eliminar»" width="250">

### 6.1 Tu código de vida

Cada jugador vivo tiene un código de 6 dígitos que cambia cada 60 segundos. Pulsa «Mi código» para verlo: el círculo y el contador marcan los segundos que le quedan, y al llegar a 0 sale el siguiente. Solo lo ves tú, ni siquiera el máster.

Si tu cazador cumple su misión contigo, gira el móvil hacia él para que vea tu código. Con la «×» vuelves a tu carta.

<img src="img/eliminar-mi-codigo.png" alt="«Mi código» con los seis dígitos y la cuenta atrás" width="250">

### 6.2 Eliminar a tu objetivo

1. Cumple tu misión con tu objetivo y pídele que te enseñe su código.
2. Pulsa «Eliminar». La pantalla dice de quién es el código que tienes que escribir.
3. Escribe los 6 dígitos con el teclado; con «⌫» borras el último. Al escribir el sexto, la app lo comprueba sola.

Si el código no es el de tu objetivo, o ya ha caducado, la app lo dice, lo borra y puedes volver a escribirlo. Si el código acaba de cambiar, el anterior todavía vale durante 15 segundos.

<img src="img/eliminar-teclado.png" alt="Teclado de «Eliminar» con tres dígitos escritos y tres intentos" width="250"> <img src="img/eliminar-error.png" alt="«El código no es el de tu objetivo» y dos intentos" width="250">

### 6.3 Intentos y bloqueo

Tienes 3 intentos seguidos para escribir el código de tu objetivo. Debajo de las casillas, la app dice cuántos te quedan. Cuenta como fallo cualquier código que no valga:

- uno de tu objetivo que ya ha caducado («El código ha caducado»);
- el de otro jugador, o el de alguien que ya está eliminado («El código no es el de tu objetivo»).

Al tercer fallo seguido salen «Intentos bloqueados» y una cuenta atrás: no puedes escribir hasta que cambie el código, como mucho 60 segundos. Después vuelves a tener 3 intentos, y cuando eliminas a tu objetivo también se reinician. Los intentos que te quedan y el bloqueo se mantienen aunque salgas de «Eliminar» y vuelvas a entrar.

<img src="img/eliminar-bloqueado.png" alt="«Intentos bloqueados» con la cuenta atrás" width="250">

Si dos eliminaciones de la misma cadena llegan a la vez, por ejemplo tú eliminas a tu objetivo justo cuando tu cazador te elimina a ti, vale la que GhostMark registra primero. Si es la de tu cazador, la tuya no cuenta: la app dice «El jugador está eliminado» y, al volver a tu carta, sale «Te han cazado». Si es la tuya, valen las dos: heredas el objetivo de tu víctima y después tu cazador te elimina.

### 6.4 Heredas su objetivo y su misión

Con el código correcto sale «¡Eliminado!»: tu objetivo queda fuera de la partida y se te suma una eliminación. Heredas su objetivo y su misión, así que la cadena sigue cerrada: cuando solo quedan dos jugadores, cada uno es el objetivo del otro.

Pulsa «Ver mi nueva carta». La carta se gira sola una vez para enseñarte tu nuevo objetivo y tu nueva misión, y vuelve a taparse. Si no queda nadie más en juego, la pantalla dice «Ya no tienes objetivo. ¡Eres la última persona en juego!» y el botón es «Ver mi carta». La carta dice «Esperando el plazo de disputa» y la partida se cierra cuando ya no se puede disputar tu última eliminación (apartado 7.1).

<img src="img/eliminar-acierto.png" alt="«¡Eliminado!» con el objetivo heredado" width="250"> <img src="img/eliminar-carta-heredada.png" alt="La carta enseña el nuevo objetivo y la nueva misión" width="250">

### 6.5 Te han cazado

Si te eliminan, la primera vez que abres tu carta sale «Te han cazado». Pulsa «Cerrar». Desde entonces eres espectador: tu carta queda en gris, sin objetivo ni misión, y ya no tienes código ni puedes eliminar. Puedes seguir la partida en Feed y en Partida hasta el final.

Si crees que tu eliminación no fue limpia, «Te han cazado» te deja abrir una disputa durante 10 minutos (apartado 11.1).

<img src="img/cazado.png" alt="«Te han cazado»" width="250"> <img src="img/cazado-espectador.png" alt="Carta de espectador" width="250">

### 6.6 El feed

La pestaña Feed, en la carta y en Partida, lista las eliminaciones de la partida, de la más reciente a la más antigua, con su hora: «Pablo_23 fue eliminado». Nunca dice quién eliminó a quién. Si el eliminado borró su cuenta, pone «Una cuenta eliminada fue eliminada». Lo ven todos los jugadores, vivos o eliminados, y el máster, aunque no juegue.

<img src="img/feed.png" alt="Feed con una eliminación" width="250">

## 7. El cierre de la partida

### 7.1 Cuándo termina

Una partida termina de tres formas:

- **Queda un solo jugador vivo.** La partida se cierra 10 minutos después de la última eliminación, cuando ya no se puede disputar; si la víctima la disputa, espera a que se decida. Mientras tanto, la carta del último vivo dice «Esperando el plazo de disputa».
- **Llega la fecha de fin** que puso el máster al crearla. Desde esa hora ya no se puede eliminar. Si queda alguna disputa abierta o una eliminación de los 10 minutos anteriores, la partida se cierra cuando se resuelven.
- **El máster la cierra** antes de tiempo, juegue o no.

<img src="img/cierre-esperando-plazo.png" alt="Carta del último vivo: «Esperando el plazo de disputa»" width="250">

Cuando termina, ya no se puede ver la carta, ni el código de vida, ni el feed, ni eliminar ([apartado 7.7](#77-qué-se-borra-al-cerrar)).

### 7.2 Cerrar la partida (máster)

En la pestaña Partida, el máster ve la lista de jugadores con su estado y, abajo, el botón «Cerrar partida». La app pregunta «¿Cerrar la partida?» y avisa de que termina para todos y no se puede deshacer; con «Cerrar» se cierra y con «Cancelar» sigue en juego. Mientras quede una disputa abierta o una eliminación que todavía se pueda disputar, no se puede cerrar: la app dice «Hay una disputa abierta o una eliminación que aún se puede disputar».

<img src="img/cierre-pestana-partida.png" alt="Pestaña Partida del máster con los jugadores y «Cerrar partida»" width="250">

### 7.3 Quién gana

Solo cuentan los jugadores que siguen vivos al cerrar:

- Si queda uno, gana él: «Marta_eina, último superviviente».
- Si quedan varios, gana el que más eliminaciones tiene: «Gana Marta_eina con 1 eliminación». Pasa igual si la partida termina por la fecha de fin o porque la cierra el máster.
- Si varios empatan con el máximo de eliminaciones, la partida acaba en empate: «Empate entre Pablo_23 y Lucia_k».

Las eliminaciones de quien ya está eliminado no cuentan para ganar.

<img src="img/cierre-fin-ganador.png" alt="Fin con «Gana Marta_eina con 1 eliminación»" width="250"> <img src="img/cierre-fin-superviviente.png" alt="Fin con «Marta_eina, último superviviente»" width="250"> <img src="img/cierre-fin-empate.png" alt="Fin con «Empate entre Pablo_23 y Lucia_k»" width="250">

### 7.4 La pantalla de fin

Todos, jugadores y máster, ven «La partida ha terminado» con el resultado. Encima va la fecha y la hora en que se cerró, y debajo, el nombre de la partida, cuántos jugadores tuvo y cuántos días duró, desde el arranque hasta el cierre. Si duró menos de un día, pone «1 día». «Ver tu Wrapped» abre tu resumen de la partida ([apartado 7.6](#76-tu-wrapped)) y «Volver a mis partidas» te lleva a Inicio.

### 7.5 La partida cerrada en Inicio

En la lista de tus partidas, una cerrada sale con su resultado: «Cerrada · Gana Sara_93 con 1 eliminación». Solo ocupa la tarjeta grande de arriba si no tienes ninguna en juego ni en inscripción; entonces pone «Cerrada el» y la fecha del cierre. Al pulsarla vuelves a su pantalla de fin.

<img src="img/cierre-inicio-cerradas.png" alt="Inicio con partidas cerradas y su resultado" width="250">

### 7.6 Tu Wrapped

En la pantalla de fin, pulsa «Ver tu Wrapped». Puedes volver a verlo siempre que quieras, abriendo la partida cerrada desde Inicio.

El Wrapped son historias a pantalla completa. Toca la pantalla para pasar a la siguiente:

- **Gana la partida.** El ganador y sus eliminaciones, o los jugadores empatados.
- **La eliminación más rápida.** El tiempo y quién cazó a quién: «Marta cazó a Sara 4 minutos después de recibir su carta».
- **La misión más difícil.** La que salió más veces sin que nadie la consiguiera.
- **Dato curioso.** El porcentaje de eliminaciones que hubo en la franja de dos horas con más eliminaciones.
- **Tus cifras.** Tu puesto, tus eliminaciones, cuánto tiempo aguantaste vivo y cuántas misiones jugaste. Toca «misiones jugadas» para ver sus textos, y otro toque las cierra. Si entraste con la partida empezada, el tiempo cuenta desde que entraste.

Si una historia no tiene datos, por ejemplo porque nadie eliminó a nadie, no sale. Si eres el máster y no jugabas, no tienes «Tus cifras».

La última es la tarjeta para compartir, con el nombre de la partida y los tres primeros puestos, cada uno con su alias y sus eliminaciones. «Compartir imagen» abre el menú del móvil para enviar la tarjeta como imagen. La tarjeta nunca lleva objetivos, misiones ni códigos. Si el móvil no puede compartirla, la app pone «No se ha podido compartir. Prueba de nuevo desde el móvil». «Volver a mis partidas» te lleva a Inicio.

<img src="img/wrapped-mas-rapida.png" alt="Historia «La eliminación más rápida»" width="250"> <img src="img/wrapped-cifras.png" alt="«Tus cifras» con el puesto, las eliminaciones, el tiempo vivo y las misiones" width="250"> <img src="img/wrapped-tarjeta.png" alt="Tarjeta para compartir con el top 3 y «Compartir imagen»" width="250">

### 7.7 Qué se borra al cerrar

Al cerrarse la partida se borran sus datos de juego: los objetivos, las misiones de la IA de la partida, los códigos de vida, el feed, las disputas con sus textos, las zonas, los horarios de la partida y los reportes. Los reportes de misiones de la biblioteca se guardan sin autor ni partida, para que el equipo de GhostMark revise esas misiones.

Se conservan el nombre, las fechas y el resultado de la partida, quién jugó y el Wrapped de cada jugador. Tu cuenta no cambia: sigues pudiendo iniciar sesión y tus otras partidas siguen igual.

## 8. Horarios seguros

Mientras estás en clase, nadie puede eliminarte y tú tampoco puedes eliminar. Cuenta el horario lectivo que tienes en la partida (apartados 1.2 y 3.4), que queda fijo cuando la partida empieza.

### 8.1 Cuándo estás en clase

Estás en clase de lunes a viernes, en las franjas de tu horario, con la hora de España. Las franjas seguidas cuentan como un solo tramo: si tienes marcadas 9:00, 9:30 y 10:00, estás en clase de 9:00 a 10:30. Los fines de semana y fuera de tus franjas no lo estás, y si no tienes ninguna franja, nunca.

### 8.2 La carta dormida

Si tu objetivo está en clase, tu carta se duerme: sale el fantasma dormido con «Pablo_23 está en clase» y la cuenta atrás «DISPONIBLE EN 1 H 15 MIN». «Eliminar» queda desactivado y debajo pone «Tu objetivo está en horario lectivo».

Si el que está en clase eres tú, la carta dice «Estás en clase» y debajo «Estás en horario lectivo». Si lo estáis los dos, la carta dice lo tuyo. La cuenta atrás llega hasta el momento en que ninguno de los dos está en clase.

La carta cambia sola cuando empieza o acaba una clase, aunque la tengas abierta. Como las franjas empiezan a en punto o a y media, los cambios llegan a esas horas.

GhostMark no avisa antes de que tu objetivo entre en clase ni enseña el horario de nadie: solo ves que no está disponible y cuándo vuelve a estarlo.

<img src="img/horario-carta-objetivo.png" alt="Carta dormida con «Pablo_23 está en clase» y la cuenta atrás" width="250"> <img src="img/horario-carta-yo.png" alt="Carta dormida con «Estás en clase»" width="250">

### 8.3 Si la clase empieza mientras escribes el código

Si estás en «Eliminar» y en ese momento empieza tu clase o la de tu objetivo, al escribir el sexto dígito la app dice «Tu objetivo está en clase. Disponible en 1 h 15 min.» o «Estás en clase. Disponible en 45 min.». El código no se comprueba y el intento no cuenta como fallo: te quedan los mismos intentos. Vuelve a probar cuando acabe la clase.

<img src="img/horario-eliminar-rechazo.png" alt="«Eliminar» con «Tu objetivo está en clase. Disponible en 1 h 15 min.»" width="250">

## 9. Zonas seguras

Las zonas seguras son lugares del campus, como la biblioteca o un aulario, que el máster marca en un mapa al crear la partida. Dentro de una zona segura no se elimina a nadie.

### 9.1 Dibujar las zonas (máster)

Es el paso 4 del asistente, después de las misiones.

1. Toca el mapa en cada esquina de la zona. La app une los puntos con una línea discontinua; con «Deshacer punto» quitas el último.
2. Con 3 puntos o más, pulsa «Terminar», escribe el nombre de la zona y pulsa «Guardar». La zona sale debajo del mapa, con su nombre y cuántos puntos tiene.
3. Repite con cada zona y pulsa «Siguiente» para pasar a compartir la partida. Si no quieres zonas, pulsa «Siguiente» sin dibujar ninguna.

Una partida puede tener hasta 10 zonas. Cada una lleva de 3 a 20 puntos, sin repetir ninguno y sin que sus lados se crucen, y un nombre de hasta 30 caracteres que no tenga otra zona de la partida. Dos zonas no pueden pisarse, tocarse ni estar una dentro de otra. Si una zona no cumple alguna de estas reglas, la app avisa y no la guarda: por ejemplo, al pulsar «Terminar» con una zona dibujada dentro de «Biblioteca» sale «Esta zona se solapa con «Biblioteca». Cambia sus puntos antes de terminar.»

Para cambiar una zona, pulsa «Editar»: sus puntos vuelven al mapa, quitas los que sobren con «Deshacer punto», marcas los nuevos y pulsas «Terminar». «Eliminar» la borra, después de confirmar «¿Borrar zona?».

<img src="img/zonas-asistente-puntos.png" alt="Mapa con cuatro puntos marcados" width="250"> <img src="img/zonas-asistente-nombre.png" alt="«Nombra la zona» con «Biblioteca»" width="250"> <img src="img/zonas-asistente-guardada.png" alt="La zona «Biblioteca» dibujada y en la lista" width="250">

### 9.2 Cambiarlas antes de empezar (máster)

En la sala de espera, el máster ve el botón «Zonas seguras · 2» encima de «Arrancar ya»; el número es el de zonas de la partida. Abre el mismo mapa con las zonas ya dibujadas: cambia lo que quieras como en el asistente y pulsa «Guardar» para volver a la sala.

Las zonas se pueden cambiar hasta que la partida arranca. Desde entonces quedan fijas.

<img src="img/zonas-sala-espera.png" alt="Sala de espera del máster con «Zonas seguras · 2»" width="250"> <img src="img/zonas-sala-editor.png" alt="Mapa con las zonas de la partida para cambiarlas" width="250">

### 9.3 Ver las zonas

Con la partida en juego, todos ven en la pestaña Partida el bloque «Zonas seguras»: cuántas zonas hay y un mapa con cada zona y su nombre. «Ver mapa» lo abre a pantalla completa, donde se mueve y se amplía con dos dedos; «Cerrar» vuelve a Partida.

El mapa no enseña dónde está nadie, tampoco tú, y para verlo no hace falta dar la ubicación.

<img src="img/zonas-partida.png" alt="Pestaña Partida con el mapa de las zonas" width="250"> <img src="img/zonas-mapa.png" alt="Mapa de las zonas a pantalla completa" width="250">

## 10. La zona segura al eliminar

Cuando escribes el código de tu objetivo, el móvil comprueba si estás en una zona segura. La eliminación cuenta igual estés donde estés: el resultado solo lo ve el árbitro si tu objetivo abre una disputa.

### 10.1 El permiso de ubicación

Para eliminar hace falta que el móvil dé permiso de ubicación a GhostMark, también en una partida sin zonas. Sin él, «Eliminar» dice «Para eliminar hace falta la ubicación» y no deja escribir el código. Pulsa «Dar permiso» y acepta en el aviso del móvil.

Si lo negaste y el móvil ya no vuelve a preguntar, el botón es «Abrir ajustes»: activa allí la ubicación y vuelve a GhostMark, que lo nota sola.

<img src="img/zona-sin-permiso.png" alt="«Para eliminar hace falta la ubicación» con «Dar permiso»" width="250"> <img src="img/zona-teclado.png" alt="«Eliminar» con el teclado, ya con permiso" width="250">

### 10.2 Dentro, fuera o no concluyente

Al escribir el sexto dígito, el móvil mira una vez dónde estás, durante 10 segundos como mucho, y lo compara con las zonas de la partida:

- **Dentro:** estás en una zona segura, sin duda.
- **Fuera:** estás lejos de todas las zonas.
- **No concluyente:** estás en el borde de una zona, la ubicación tiene un margen de error de más de 50 m o no llega en 10 segundos.

En una partida sin zonas el resultado es siempre «fuera» y el móvil no mira dónde estás. Si las zonas no se pueden cargar, por ejemplo sin conexión, es «no concluyente».

### 10.3 Tu ubicación no sale del móvil

El móvil solo envía «dentro», «fuera» o «no concluyente», nunca dónde estabas. GhostMark no guarda tu posición en ningún sitio, y nadie ve dónde estás, tampoco el máster.

## 11. Disputas

Si crees que una eliminación no fue limpia, o tu objetivo se niega a enseñarte su código, puedes abrir una disputa. La decide un árbitro, que da la razón al cazador o a la víctima. Las disputas solo las ven los dos implicados y el árbitro: no salen en el feed.

### 11.1 Disputar tu eliminación (víctima)

Tienes 10 minutos desde que te eliminan. En «Te han cazado» sale «¿No fue limpio? Tienes 9:48 para abrir una disputa» con la cuenta atrás y el botón «Abrir disputa».

1. Pulsa «Abrir disputa» y cuenta qué pasó, en 280 caracteres como mucho.
2. Pulsa «Enviar disputa». Se abre la disputa, con tu versión a la izquierda.

Cada eliminación se disputa una sola vez. Pasados los 10 minutos, «Te han cazado» ya no ofrece la disputa. Una eliminación que decidió un árbitro, como la de una disputa por negativa, no se puede disputar.

Mientras la disputa está abierta, tu cazador no puede eliminar. En su carta, «Eliminar» queda desactivado y aparece la marca «Disputa abierta» (apartado 11.6).

<img src="img/disputa-cazado.png" alt="«Te han cazado» con la cuenta atrás y «Abrir disputa»" width="250"> <img src="img/disputa-abrir.png" alt="«Abrir disputa» con la versión de la víctima" width="250">

### 11.2 Tu objetivo no te enseña el código (cazador)

En «Eliminar», bajo las casillas, pulsa «No me enseña el código», cuenta qué pasó y pulsa «Enviar disputa». Puedes tener abierta una de estas como mucho, y hasta la fecha de fin de la partida.

Esta disputa no te impide seguir jugando. Si tu objetivo deja de serlo antes de que se decida, porque lo eliminas con su código o porque eliminan a alguno de los dos, la disputa se cierra sola: «Disputa cerrada: ya no es su objetivo».

### 11.3 Responder

El otro implicado puede contar su versión una vez: el cazador en una disputa por eliminación y la víctima en una por negativa. Abre la disputa, escribe en «Escribe tu versión…» y pulsa «Responder». Mientras tanto sale «Esperando la respuesta de la otra persona.» y, cuando ya están las dos versiones, «Esperando la decisión del árbitro.». El árbitro puede decidir sin esperar la respuesta.

Todas tus disputas, abiertas o cerradas, como implicado o como árbitro, se abren desde la pestaña Partida con el botón «Ver disputas», que sale encima de los de abajo en cuanto tienes alguna. En la lista, cada una dice si está abierta o resuelta. También puedes abrir la lista desde la marca de tu carta (apartado 11.6).

<img src="img/disputa-victima.png" alt="Disputa vista por la víctima, esperando la respuesta" width="250"> <img src="img/disputa-cazador.png" alt="Disputa con las dos versiones, esperando al árbitro" width="250">

### 11.4 Quién arbitra

Arbitra el máster. Si el máster juega y es el cazador o la víctima de la disputa, o si ha borrado su cuenta, la app sortea un árbitro entre los demás jugadores con cuenta, vivos o eliminados.

El árbitro tiene para decidir el plazo de disputas de la partida (2, 6, 12 o 24 horas, apartado 2.2). Si no decide a tiempo, la app sortea otro árbitro, que tiene el mismo plazo, y evita a quien ya la tuvo mientras haya otros.

El máster ve en la pestaña Partida, en «Tareas de máster», cuántas disputas tiene por decidir, y las abre con el botón «Ver disputas», que a él le sale siempre. Un jugador sorteado la encuentra con el mismo botón.

<img src="img/disputa-tareas-master.png" alt="«Tareas de máster» con 2 disputas y el botón «Ver disputas»" width="250"> <img src="img/disputa-lista.png" alt="Lista de disputas del árbitro" width="250">

### 11.5 Decidir (árbitro)

El árbitro ve la misión, las dos versiones y, en una disputa por eliminación, el resultado de zona de esa eliminación: «Dentro», «Fuera» o «No concluyente» (apartado 10). Nadie más lo ve. Abajo tiene dos botones:

| Disputa | Da la razón al cazador | Da la razón a la víctima |
|--|--|--|
| Por eliminación | «Confirmar eliminación»: la eliminación queda firme y el cazador puede volver a eliminar | «Anular»: la eliminación se anula y la víctima vuelve a la partida (apartado 12) |
| Por negativa | «Eliminar a Lucia» (el alias de la víctima): la víctima queda eliminada como si hubiera enseñado el código | «Rechazar»: no cambia nada y el cazador sigue con su objetivo |

Al final de la disputa sale quién gana: «Gana el cazador» o «Gana la víctima».

Si la eliminación disputada se hizo dentro de una zona segura, la disputa no espera a nadie: al abrirla se resuelve a favor de la víctima y debajo pone «Estaba en una zona segura».

<img src="img/disputa-arbitro.png" alt="Disputa por eliminación vista por el árbitro, con la zona y los dos botones" width="250"> <img src="img/disputa-negativa.png" alt="Disputa por negativa con «Eliminar a Lucia» y «Rechazar»" width="250"> <img src="img/disputa-resuelta.png" alt="Disputa por negativa resuelta: «Gana la víctima»" width="250">

### 11.6 Ver tus disputas desde Inicio y la carta

No hace falta entrar en Partida para saber que tienes una disputa pendiente: la tarjeta de la partida en Inicio y tu carta de misión llevan una marca.

- **«Disputa abierta»**, en rojo, si eres el cazador o la víctima de una disputa que sigue abierta.
- **«Disputa por arbitrar»**, en verde, si te toca decidir una, seas el máster o el jugador eliminado al que le ha tocado arbitrar. Si tienes varias, dice cuántas, como «2 disputas por arbitrar». Si te pasan las dos cosas a la vez, se ve esta.

En Inicio, la marca sale en la tarjeta grande de la partida y, en pequeño, en «Tus otras partidas». En la carta sale encima de «Mi código»; si te han eliminado, en tu carta de espectador. Toca la marca para abrir «Mis disputas», la lista del apartado 11.3, donde las abiertas dicen «Abierta · Ver y actuar».

<img src="img/disputa-marca-inicio.png" alt="Inicio con la marca «Disputa abierta» en la tarjeta de la partida" width="250"> <img src="img/disputa-marca-carta.png" alt="Carta del cazador con la marca «Disputa abierta» y «Eliminar» desactivado" width="250"> <img src="img/disputa-pendiente-lista.png" alt="Pantalla «Mis disputas» con una disputa abierta para ver y actuar y otra resuelta" width="250">

## 12. Eliminaciones anuladas

Cuando la víctima gana una disputa por su eliminación, porque el árbitro pulsa «Anular» o porque estaba en una zona segura (apartado 11.5), la eliminación se anula y la víctima vuelve a la partida.

### 12.1 Qué se anula

Se anula la eliminación disputada y también las que el mismo cazador hizo después, porque esos objetivos le llegaron heredados de la víctima. Por ejemplo, Imad elimina a Marta, hereda a Pablo y lo elimina también; si Marta gana la disputa, se anulan las dos y vuelven Marta y Pablo. Las eliminaciones de otros cazadores no cambian. Si al cazador ya lo había eliminado otro jugador, sigue eliminado: solo vuelven sus víctimas.

### 12.2 Qué cambia en la partida

- **Vuelven a jugar** todas las víctimas de las eliminaciones anuladas, con su código de vida y 3 intentos.
- **El cazador pierde** una eliminación por cada una que se anula.
- **Misiones nuevas** para el cazador y para cada jugador que vuelve. Los demás conservan la suya.
- **Objetivos nuevos:** se reparten otra vez los objetivos entre todos los vivos, procurando que el cazador no tenga como objetivo a nadie que acaba de volver ni al revés. Con dos o tres vivos a veces no se puede evitar, y con solo dos la cadena es la misma.
- **Intentos completos:** todos los vivos vuelven a tener 3 intentos, porque su objetivo puede haber cambiado.
- **Disputas que se cierran solas:** si alguno de los que vuelven había abierto una disputa por su eliminación, esa disputa se cierra, porque la eliminación ya está anulada. Dentro de la disputa, que se abre con «Ver disputas» en la pestaña Partida (apartado 11.3), sale «Disputa cerrada: eliminación anulada».

Mira tu carta después de una anulación: puede que tengas otro objetivo y otra misión.

### 12.3 En el feed

Por cada jugador que vuelve sale una entrada verde, «Eliminación de Marta anulada», con la hora y «vuelve al juego». Como las demás entradas, no dice quién la eliminó.

Quien vuelve a jugar ve otra vez su carta normal. Si más tarde lo eliminan de nuevo, «Te han cazado» vuelve a salir.

<img src="img/anulacion-feed.png" alt="Feed con «Eliminación de Marta anulada · vuelve al juego»" width="250">

## 13. Abandonar y expulsar

Mientras la partida está en juego puedes irte cuando quieras, sin dar explicaciones, y el máster puede expulsar a un jugador. En los dos casos tu cazador hereda tu objetivo y tu misión, como si te hubiera eliminado, pero no suma ninguna eliminación. Ninguna de las dos cosas se puede deshacer.

### 13.1 Abandonar

En la pestaña Partida, pulsa «Abandonar». La app pregunta «¿Abandonar la partida?» y explica que tu cazador heredará tu objetivo y que no cuenta como una eliminación. Pulsa «Abandonar» otra vez para confirmar o «Cancelar» para seguir jugando.

Puedes abandonar estés vivo o eliminado. El máster que juega también puede abandonar: deja de jugar, pero sigue siendo el máster y sigue entrando en la pestaña Partida.

Al confirmar vuelves a Inicio. La partida pasa a «Tus otras partidas», detrás de las que sigues jugando, con «Has abandonado» y, al tocarla, se abre una pantalla que te recuerda que ya no juegas: no tienes carta, ni código, ni feed, ni disputas. Cuando la partida se cierre, desde ahí verás el resultado como los demás.

Si eres el único vivo no puedes abandonar: la app te avisa de que la partida se cierra sola en unos minutos (apartado 7.1).

<img src="img/abandonar-confirmar.png" alt="«¿Abandonar la partida?» con «Cancelar» y «Abandonar»" width="250"> <img src="img/abandonar-inicio.png" alt="Inicio con la partida en «Has abandonado»" width="250"> <img src="img/abandonar-pantalla.png" alt="Pantalla «Has abandonado»" width="250">

### 13.2 Expulsar (máster)

En la pestaña Partida, el máster tiene el botón «Expulsar» junto a cada jugador vivo o eliminado, nunca junto a sí mismo. Al pulsarlo sale «¿Expulsar a Pablo?» con «No se puede deshacer»; pulsa «Expulsar» para confirmar. No hay que dar ningún motivo. Al único vivo no se le puede expulsar: la partida se cierra sola en unos minutos.

El expulsado ve la partida en Inicio con «Te han expulsado» y, al tocarla, la misma pantalla que quien abandona.

<img src="img/expulsar-confirmar.png" alt="«¿Expulsar a Pablo?» con «Cancelar» y «Expulsar»" width="250"> <img src="img/expulsar-lista.png" alt="Lista de jugadores con «Abandonó» y «Expulsado»" width="250">

### 13.3 Qué cambia en la partida

- **Herencia:** si quien se va estaba vivo, su cazador hereda su objetivo y su misión, y vuelve a tener 3 intentos. No suma eliminación.
- **Lista de jugadores:** quien se va sale como «Abandonó» o «Expulsado», debajo de los vivos, y todos lo ven.
- **Sus eliminaciones** siguen contando en el feed, pero ya no puede ganar.
- **Sus disputas abiertas:** si era la víctima de una disputa por su eliminación, la pierde y la eliminación queda firme; si era el cazador, la gana la víctima y su eliminación se anula (apartado 12). Una disputa por negativa en la que estaba se cierra sin decidir. Si le tocaba arbitrar alguna, se sortea otro árbitro.
- **Feed:** sale «Lucía abandonó» o «Dani fue expulsado», con la hora y sin motivo. Si alguien sale de la partida porque ha borrado su cuenta, aparece como «Cuenta eliminada abandonó».

<img src="img/salida-feed.png" alt="Feed con «… abandonó» y «… fue expulsado»" width="250">

## 14. Reportar

Si tu misión te parece inadecuada o un jugador se comporta mal, puedes reportarlo al máster de la partida. El reporte solo lo ve el máster, que decide qué hacer: hablarlo fuera de la app o expulsar al jugador (apartado 13.2). Reportar no cambia tu misión ni la partida.

### 14.1 Enviar un reporte

En la pestaña Partida, pulsa «Reportar» y elige qué reportas:

- **Mi misión:** la que tienes ahora en tu carta. Si no tienes carta, porque te han eliminado, has salido de la partida o eres el único vivo, «Mi misión» sale desactivada y solo puedes reportar a un jugador.
- **Un jugador:** elige a cualquier otro jugador de la partida, esté vivo, eliminado o fuera de ella. Al máster no se le puede reportar.

Cuenta qué ha pasado, en 280 caracteres como mucho, y pulsa «Enviar reporte». Sale «Reporte enviado»: el máster lo verá en «Tareas de máster». El máster que no juega no tiene «Reportar».

<img src="img/reportar-formulario.png" alt="«Reportar» con «Mi misión» y «Un jugador» y el texto" width="250"> <img src="img/reportar-enviado.png" alt="«Reporte enviado»" width="250">

### 14.2 Los reportes que recibes (máster)

En la pestaña Partida, «Tareas de máster» tiene la tarjeta «Reportes» con el número de reportes que aún no has visto. Pulsa «Ver reportes», junto a «Ver disputas», para abrir la lista, de la más reciente a la más antigua. Al abrirla, el número vuelve a 0.

Cada reporte dice si es de una misión de la biblioteca, de una misión de IA o de un jugador. Si es de una misión, enseña la misión; si es de un jugador, «Sobre Pablo». Debajo van quién lo envió, cuándo y lo que escribió. Los que no habías visto llevan «Nuevo».

Si quien envió el reporte o el jugador reportado borran su cuenta, el reporte se queda, pero en su lugar pone «cuenta eliminada». Cuando la partida se cierra, sus reportes se borran, salvo los de misiones de la biblioteca: se guardan sin quién los envió ni de qué partida eran, para que el equipo de GhostMark revise esas misiones.

<img src="img/reportes-master.png" alt="Lista de reportes del máster con un reporte «Nuevo»" width="250">

## 15. Amigos e invitaciones directas

Abre «Amigos» en la barra inferior de Inicio o de Perfil. Arriba están las invitaciones que has recibido y debajo está «Tus amigos».

### 15.1 Añadir o quitar un amigo

- **Añadir.** Pulsa «Añadir», arriba junto al título «Amigos», escribe el alias de la persona y pulsa «Añadir amigo». Puedes escribirlo en mayúsculas o minúsculas.
- **Quitar.** Pulsa el icono para quitar que aparece junto al alias y confirma con «Quitar».

Tu lista sirve para invitar a partidas. La otra persona no tiene que aceptar y añadirla no te añade a su lista.

### 15.2 Invitar a tus amigos

1. Si eres el máster, pulsa «Invitar a amigos» en «Compartir» al crear la partida o desde su sala de espera mientras siga abierta la inscripción.
2. Marca los alias de las personas a las que quieres invitar y pulsa «Enviar invitaciones».
3. La invitación aparece en «Amigos» de cada destinatario, con el nombre de la partida, las fechas y los inscritos. Si ya estaba inscrito o tenía una invitación pendiente, no se genera otra. Queda inscrito al aceptar las normas y confirmar que se une.

### 15.3 Aceptar o dejar para después

- **Unirte.** En «Amigos», pulsa «Unirme» en la invitación y vuelve a pulsar «Unirme» al abrirla. Lee las normas y pulsa «Acepto y me uno». Entras en la sala de espera igual que con el QR y la invitación desaparece de tu bandeja.
- **Dejarla para después.** Pulsa «Más tarde» en la bandeja. La invitación queda plegada como pendiente y puedes tocarla para desplegarla otra vez. Desde el detalle, «Ahora no» vuelve a la bandeja. La invitación sigue disponible mientras la partida admita inscripciones.

### 15.4 Si alguien borra su cuenta

Al [borrar tu cuenta](#15-borrar-la-cuenta), se borra tu lista de amigos, desapareces de las listas que te tenían y se eliminan tus invitaciones recibidas. Las invitaciones que enviaste dejan de identificarte. Si quien te invitó borra su cuenta, su invitación pone «cuenta eliminada». Si eras el máster de una partida en inscripción, se cancela y la invitación deja de salir en la bandeja.
## 16. Avisos al móvil

### 16.1 Permitir avisos

Al entrar por primera vez con tu cuenta, Android te pregunta si permites que GhostMark te envíe notificaciones. Pulsa «Permitir» si quieres recibirlas. Si pulsas «No permitir», puedes seguir jugando y consultar el estado de tus partidas en la app.

<img src="img/avisos-permiso-android.png" alt="Permiso de Android para recibir notificaciones de GhostMark" width="250">

### 16.2 Qué avisos recibes

- **De la partida.** Te puede llegar un aviso cuando empieza, se cancela o termina con el Wrapped disponible. Si te expulsan, el aviso de expulsión te llega a ti.
- **De tu carta.** Si tu objetivo entra en horario lectivo, te llega un aviso con la hora a la que vuelve a estar disponible y otro cuando vuelve. Si una anulación cambia tu objetivo o tu misión, GhostMark te avisa para que mires tu carta.
- **De disputas.** Si una disputa bloquea al cazador, él recibe el aviso. Cuando se resuelve, avisa al cazador y a la víctima, y le indica al cazador si puede volver a eliminar. Si te sortean como árbitro, recibes el aviso para decidir y otro cuando falta una hora o menos para que venza el plazo.
- **Del máster.** Te avisa cuando tienes una disputa pendiente, cuando falta una hora o menos para que venza el plazo de una que te toca arbitrar, cuando tienes misiones de la IA por revisar o cuando llega un reporte.

Los avisos pueden mostrar el nombre de la partida. El objetivo, la misión, el código de vida y el resultado de zona quedan en la app.

<img src="img/avisos-arranque-y-disputa.png" alt="Avisos de partida empezada y disputa pendiente de resolver" width="350">

### 16.3 Abrir un aviso

1. Desliza desde arriba de la pantalla para ver las notificaciones de Android.
2. Toca el aviso de GhostMark. Según el caso, se abre la partida, tu carta o la disputa. El aviso de expulsión abre Inicio. Desde la pantalla de fin puedes abrir «Ver tu Wrapped».

<img src="img/avisos-resolucion-y-cambio.png" alt="Avisos de disputa resuelta y de cambio de objetivo o misión" width="350">
