package es.unizar.ghostmark.backend.aviso;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import es.unizar.ghostmark.backend.evento.EventoGuardado;
import es.unizar.ghostmark.backend.juego.CodigosDePrueba;
import es.unizar.ghostmark.backend.juego.TareaArranque;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AvisosTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";
    private static final String DISPOSITIVOS = "/api/v1/cuentas/yo/dispositivos";
    private static final String MOTIVO_DISPUTA = "No me ha eliminado";
    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EnviadorAvisos enviador;

    @Autowired
    ServicioAvisos avisos;

    @Autowired
    TareaAvisos tarea;

    @Autowired
    TareaArranque tareaArranque;

    @MockitoBean
    Clock reloj;

    @BeforeEach
    void fijarReloj() {
        fijar(Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(30));
        when(reloj.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void elMovilSeRegistraPasaALaUltimaCuentaYSeBorraAlCerrarSesion() {
        Persona ana = registrar();
        Persona luis = registrar();
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";

        registrarMovil(ana.token(), token).then().statusCode(204);
        registrarMovil(ana.token(), token).then().statusCode(204);
        assertEquals(ana.id(), duenoDe(token));
        registrarMovil(luis.token(), token).then().statusCode(204);
        assertEquals(luis.id(), duenoDe(token));

        given().port(puerto).auth().oauth2(ana.token()).delete(DISPOSITIVOS + "/{token}", token)
                .then().statusCode(204);
        assertEquals(luis.id(), duenoDe(token));
        given().port(puerto).auth().oauth2(luis.token()).delete(DISPOSITIVOS + "/{token}", token)
                .then().statusCode(204);
        assertEquals(0, jdbc.queryForObject("select count(*) from dispositivo_aviso"
                + " where token = ?", Integer.class, token));
        given().port(puerto).auth().oauth2(luis.token()).delete(DISPOSITIVOS + "/{token}", token)
                .then().statusCode(204);

        for (String malo : List.of("", "token", "ExponentPushToken[]", "ExpoPushToken[" + "x"
                .repeat(200) + "]")) {
            registrarMovil(ana.token(), malo).then().statusCode(400)
                    .body("codigo", equalTo("DATOS_NO_VALIDOS"));
        }
        given().port(puerto).contentType(ContentType.JSON).body(Map.of("token", token))
                .post(DISPOSITIVOS).then().statusCode(401);
    }

    @Test
    void borrarLaCuentaBorraSusMoviles() {
        Persona ana = registrar();
        Persona luis = registrar();
        String primero = movil(ana);
        String segundo = "ExponentPushToken[" + UUID.randomUUID() + "]";
        registrarMovil(ana.token(), segundo).then().statusCode(204);
        String ajeno = movil(luis);
        assertEquals(ana.id(), duenoDe(primero));
        assertEquals(ana.id(), duenoDe(segundo));

        given().port(puerto).auth().oauth2(ana.token()).delete("/api/v1/cuentas/yo")
                .then().statusCode(204);

        assertEquals(0, jdbc.queryForObject("select count(*) from dispositivo_aviso"
                + " where cuenta_id = ? or token in (?, ?)", Integer.class,
                ana.id(), primero, segundo));
        assertEquals(luis.id(), duenoDe(ajeno));
    }

    @Test
    void elArranqueAvisaALosInscritosYSePuedeJugarSinMovilRegistrado() {
        Mesa mesa = preparar(4);
        Persona sinMovil = mesa.jugadores().getLast();
        List<String> moviles = new ArrayList<>(List.of(movil(mesa.master())));
        mesa.jugadores().stream().filter(jugador -> !jugador.equals(sinMovil))
                .forEach(jugador -> moviles.add(movil(jugador)));
        movil(registrar());
        assertTrue(avisosDe(mesa).isEmpty());

        arrancar(mesa);

        assertEquals(ordenados(moviles), ordenados(destinos("PARTIDA_ARRANCADA", mesa)));
        List<String> secretos = datosPrivadosDeJugadores(mesa);
        avisosDe(mesa).forEach(aviso -> {
            assertEquals("La partida ha empezado", aviso.titulo());
            assertTrue(aviso.texto().startsWith("Avisos "));
            comprobarTextoSinSecretos(aviso, secretos);
        });
        carta(sinMovil, mesa).then().statusCode(200).body("estado", equalTo("VIVO"));
    }

    @Test
    void elCierreAvisaALosInscritosCuandoElWrappedEstaDisponible() {
        Mesa mesa = preparar(3);
        List<String> moviles = registrarMoviles(mesa);
        Persona jugador = mesa.jugadores().getFirst();
        Persona ajeno = registrar();
        movil(ajeno);
        arrancar(mesa);
        given().port(puerto).auth().oauth2(jugador.token()).get(PARTIDA + "/wrapped", mesa.id())
                .then().statusCode(409);
        assertTrue(destinos("PARTIDA_CERRADA", mesa).isEmpty());
        List<String> secretos = datosPrivadosDeJugadores(mesa);

        fijar(reloj.instant().plus(Duration.ofMinutes(11)));
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/cierre", mesa.id()).then().statusCode(200);

        assertEquals(ordenados(moviles), ordenados(destinos("PARTIDA_CERRADA", mesa)));
        for (MensajeAviso aviso : avisos(mesa, "PARTIDA_CERRADA")) {
            assertTrue(aviso.texto().contains("Wrapped"));
            comprobarTextoSinSecretos(aviso, secretos);
        }
        given().port(puerto).auth().oauth2(jugador.token()).get(PARTIDA + "/wrapped", mesa.id())
                .then().statusCode(200);
        given().port(puerto).auth().oauth2(ajeno.token()).get(PARTIDA + "/wrapped", mesa.id())
                .then().statusCode(404);
    }

    @Test
    void abrirLaDisputaAvisaDelBloqueoAlCazador() {
        Eliminacion eliminacion = eliminarParaDisputar();
        Mesa mesa = eliminacion.mesa();
        Persona cazador = eliminacion.cazador();
        assertTrue(destinos("DISPUTA_BLOQUEA_CAZADOR", mesa).isEmpty());
        carta(cazador, mesa).then().statusCode(200).body("bloqueadoPorDisputa", equalTo(false));

        String disputa = abrirDisputa(eliminacion);

        assertEquals(List.of(token(cazador)), destinos("DISPUTA_BLOQUEA_CAZADOR", mesa));
        assertEquals(disputa,
                avisos(mesa, "DISPUTA_BLOQUEA_CAZADOR").getFirst().datos().get("disputaId"));
        carta(cazador, mesa).then().statusCode(200).body("bloqueadoPorDisputa", equalTo(true));
    }

    @Test
    void resolverLaDisputaAvisaAlCazadorYALaVictima() {
        Eliminacion eliminacion = eliminarParaDisputar();
        Mesa mesa = eliminacion.mesa();
        String disputa = abrirDisputa(eliminacion);
        assertTrue(destinos("DISPUTA_RESUELTA", mesa).isEmpty());

        resolverAFavorDelCazador(mesa, disputa);

        assertEquals(ordenados(List.of(token(eliminacion.cazador()), token(eliminacion.victima()))),
                ordenados(destinos("DISPUTA_RESUELTA", mesa)));
        for (MensajeAviso aviso : avisos(mesa, "DISPUTA_RESUELTA")) {
            assertEquals(disputa, aviso.datos().get("disputaId"));
        }
    }

    @Test
    void resolverLaDisputaAvisaSoloAlCazadorDeQuePuedeVolverAEliminar() {
        Eliminacion eliminacion = eliminarParaDisputar();
        Mesa mesa = eliminacion.mesa();
        Persona cazador = eliminacion.cazador();
        String disputa = abrirDisputa(eliminacion);
        carta(cazador, mesa).then().statusCode(200).body("bloqueadoPorDisputa", equalTo(true));

        resolverAFavorDelCazador(mesa, disputa);

        List<String> avisados = avisos(mesa, "DISPUTA_RESUELTA").stream()
                .filter(aviso -> aviso.texto().endsWith("Ya puedes volver a eliminar."))
                .map(MensajeAviso::token).toList();
        assertEquals(List.of(token(cazador)), avisados);
        carta(cazador, mesa).then().statusCode(200).body("bloqueadoPorDisputa", equalTo(false));
    }

    @Test
    void abrirUnaDisputaPendienteAvisaSoloAlMaster() {
        Eliminacion eliminacion = eliminarParaDisputar();
        Mesa mesa = eliminacion.mesa();
        assertTrue(destinos("DISPUTA_PENDIENTE_MASTER", mesa).isEmpty());

        String disputa = abrirDisputa(eliminacion);

        assertEquals(List.of(token(mesa.master())), destinos("DISPUTA_PENDIENTE_MASTER", mesa));
        assertEquals(disputa,
                avisos(mesa, "DISPUTA_PENDIENTE_MASTER").getFirst().datos().get("disputaId"));
    }

    @Test
    void losAvisosDeDisputaNoRevelanDatosPrivadosEnElTexto() {
        Eliminacion eliminacion = eliminarParaDisputar();
        Mesa mesa = eliminacion.mesa();
        String disputa = abrirDisputa(eliminacion);
        resolverAFavorDelCazador(mesa, disputa);

        List<MensajeAviso> recibidos = avisosDe(mesa).stream()
                .filter(aviso -> disputa.equals(aviso.datos().get("disputaId"))).toList();
        assertEquals(4, recibidos.size());
        List<String> secretos = datosPrivadosDeJugadores(mesa);
        secretos.addAll(List.of(eliminacion.codigo(), MOTIVO_DISPUTA));
        recibidos.forEach(aviso -> comprobarTextoSinSecretos(aviso, secretos));
    }

    @Test
    void soloElExpulsadoRecibeElAvisoAlSalirDeLaPartida() {
        Mesa mesa = preparar(4);
        registrarMoviles(mesa);
        movil(registrar());
        arrancar(mesa);
        Persona expulsado = mesa.jugadores().getFirst();
        assertTrue(destinos("JUGADOR_EXPULSADO", mesa).isEmpty());

        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", inscripcion(expulsado, mesa).toString()))
                .post(PARTIDA + "/expulsiones", mesa.id()).then().statusCode(204);

        assertEquals(List.of(token(expulsado)), destinos("JUGADOR_EXPULSADO", mesa));
        MensajeAviso aviso = avisos(mesa, "JUGADOR_EXPULSADO").getFirst();
        assertEquals("Te han expulsado", aviso.titulo());
        comprobarTextoSinSecretos(aviso, List.of(mesa.master().alias(), expulsado.alias()));
    }

    @Test
    void lasMisionesPendientesDeRevisionAvisanSoloAlMasterAlGenerarse() {
        Mesa mesa = preparar(1, false, "IA");
        registrarMoviles(mesa);
        movil(registrar());
        assertTrue(destinos("MISIONES_IA_PENDIENTES", mesa).isEmpty());

        ValidatableResponse tanda = given().port(puerto).auth().oauth2(mesa.master().token())
                .contentType(ContentType.JSON).body(Map.of("contexto", "Campus"))
                .post(PARTIDA + "/misiones-ia/tandas", mesa.id()).then().statusCode(201)
                .body("misiones", not(empty()))
                .body("misiones.estado", everyItem(equalTo("PROPUESTA")));

        assertEquals(List.of(token(mesa.master())), destinos("MISIONES_IA_PENDIENTES", mesa));
        MensajeAviso aviso = avisos(mesa, "MISIONES_IA_PENDIENTES").getFirst();
        assertEquals("Misiones pendientes de aprobar", aviso.titulo());
        comprobarTextoSinSecretos(aviso,
                tanda.extract().jsonPath().getList("misiones.texto", String.class));
    }

    @Test
    void sinJugadoresSuficientesSeAvisaDeLaCancelacion() {
        Mesa mesa = preparar(1);
        String delMaster = movil(mesa.master());
        String delJugador = movil(mesa.jugadores().getFirst());
        jdbc.update("update partida set inicio_en = ? where id = ?",
                Timestamp.from(reloj.instant().minusSeconds(1)), mesa.id());

        assertTrue(destinos("PARTIDA_CANCELADA", mesa).isEmpty());

        tareaArranque.revisar(reloj.instant());

        assertEquals(ordenados(List.of(delMaster, delJugador)),
                ordenados(destinos("PARTIDA_CANCELADA", mesa)));
        assertTrue(avisosDe(mesa).getFirst().texto().endsWith("por falta de jugadores."));
    }

    @Test
    void cualquierReporteAvisaAlMaster() {
        Mesa mesa = preparar(3);
        String delMaster = movil(mesa.master());
        for (Persona jugador : mesa.jugadores()) {
            movil(jugador);
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        Persona autor = mesa.jugadores().getFirst();
        Persona reportado = mesa.jugadores().get(1);
        String textoMision = "Mi misión no se puede hacer";
        String textoConducta = "No respeta las normas";
        assertTrue(destinos("REPORTE_RECIBIDO", mesa).isEmpty());

        given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", "MISION", "texto", textoMision))
                .post(PARTIDA + "/reportes", mesa.id()).then().statusCode(201);
        assertEquals(List.of(delMaster), destinos("REPORTE_RECIBIDO", mesa));

        given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", "JUGADOR", "texto", textoConducta,
                        "inscripcionId", inscripcion(reportado, mesa).toString()))
                .post(PARTIDA + "/reportes", mesa.id()).then().statusCode(201);
        assertEquals(List.of(delMaster, delMaster), destinos("REPORTE_RECIBIDO", mesa));
        for (MensajeAviso aviso : avisos(mesa, "REPORTE_RECIBIDO")) {
            comprobarTextoSinSecretos(aviso,
                    List.of(textoMision, textoConducta, autor.alias(), reportado.alias()));
        }
    }

    @Test
    void alComenzarLaClaseSoloSeAvisaAlCazadorDelObjetivoNoDisponible() {
        Mesa mesa = preparar(3);
        Persona cazador = mesa.jugadores().getFirst();
        Instant clase = prepararClaseDelObjetivo(mesa, cazador);
        tarea.revisar(clase.minus(Duration.ofMinutes(1)));
        assertTrue(destinos("OBJETIVO_NO_DISPONIBLE", mesa).isEmpty());

        tarea.revisar(clase);

        assertEquals(List.of(token(cazador)), destinos("OBJETIVO_NO_DISPONIBLE", mesa));
        assertEquals("Vuelve a estar disponible a las 10:30.",
                avisos(mesa, "OBJETIVO_NO_DISPONIBLE").getFirst().texto());
    }

    @Test
    void alTerminarLaClaseSoloSeAvisaAlCazadorDelObjetivoDisponible() {
        Mesa mesa = preparar(3);
        Persona cazador = mesa.jugadores().getFirst();
        Instant clase = prepararClaseDelObjetivo(mesa, cazador);
        tarea.revisar(clase);
        tarea.revisar(clase.plus(Duration.ofMinutes(29)));
        assertTrue(destinos("OBJETIVO_DISPONIBLE", mesa).isEmpty());

        tarea.revisar(clase.plus(Duration.ofMinutes(30)));

        assertEquals(List.of(token(cazador)), destinos("OBJETIVO_DISPONIBLE", mesa));
    }

    @Test
    void laTareaAvisaUnaHoraAntesDelPlazoAlMasterOAlArbitroSorteado() {
        Mesa mesa = preparar(3);
        registrarMoviles(mesa);
        arrancar(mesa);
        String delMaster = token(mesa.master());
        UUID cazadorId = inscripcion(mesa.jugadores().getFirst(), mesa);
        UUID objetivoId = objetivo(cazadorId);
        UUID victimaId = objetivo(objetivoId);
        UUID disputa = UUID.randomUUID();
        Instant plazo = reloj.instant().plus(Duration.ofHours(5));
        jdbc.update("insert into disputa (id, partida_id, tipo, cazador_id, victima_id,"
                        + " texto_apertura, plazo_hasta, estado, abierta_en)"
                        + " values (?, ?, 'NEGATIVA', ?, ?, 'No me enseña el código', ?,"
                        + " 'ABIERTA', now())", disputa, mesa.id(), objetivoId, victimaId,
                Timestamp.from(plazo));
        tarea.revisar(plazo.minus(Duration.ofMinutes(61)));
        assertEquals(List.of(), destinos("PLAZO_DISPUTA_PROXIMO", mesa));
        tarea.revisar(plazo.minus(Duration.ofHours(1)));
        assertEquals(List.of(delMaster), destinos("PLAZO_DISPUTA_PROXIMO", mesa));
        tarea.revisar(plazo.minus(Duration.ofMinutes(44)));
        tarea.revisar(plazo.minus(Duration.ofMinutes(1)));
        assertEquals(List.of(delMaster), destinos("PLAZO_DISPUTA_PROXIMO", mesa));
        tarea.revisar(plazo);
        assertEquals(List.of(delMaster), destinos("PLAZO_DISPUTA_PROXIMO", mesa));

        UUID sorteado = cazadorId;
        jdbc.update("update disputa set arbitro_id = ?, plazo_hasta = ? where id = ?", sorteado,
                Timestamp.from(plazo.plus(Duration.ofHours(1))), disputa);
        tarea.revisar(plazo);
        assertEquals(List.of(delMaster, token(persona(mesa, sorteado))),
                destinos("PLAZO_DISPUTA_PROXIMO", mesa));
    }

    @Test
    void elCazadorEnClaseNoCuentaParaElAvisoDeSuObjetivo() {
        Mesa mesa = preparar(3);
        for (Persona jugador : mesa.jugadores()) {
            movil(jugador);
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        UUID cazadorId = inscripcion(mesa.jugadores().getFirst(), mesa);
        UUID perseguidor = jdbc.queryForObject("select inscripcion_id from jugador_partida"
                + " where objetivo_id = ?", UUID.class, cazadorId);
        Instant lunes = LocalDate.now(MADRID).plusDays(1)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(LocalTime.of(12, 0))
                .atZone(MADRID).toInstant();
        jdbc.update("update partida set fin_en = ? where id = ?",
                Timestamp.from(lunes.plus(Duration.ofDays(1))), mesa.id());
        jdbc.update("insert into franja_horario_inscripcion (inscripcion_id, dia, hora_inicio)"
                + " values (?, 1, '12:00')", cazadorId);

        tarea.revisar(lunes);

        assertEquals(List.of(token(persona(mesa, perseguidor))),
                destinos("OBJETIVO_NO_DISPONIBLE", mesa));
    }

    @Test
    void sinMisionesNuevasNoSeAvisaYElArbitroSaleDeLaDisputaConfirmada() {
        Mesa mesa = preparar(3);
        String delMaster = movil(mesa.master());
        String delSorteado = movil(mesa.jugadores().get(2));
        UUID cazador = inscripcion(mesa.jugadores().get(0), mesa);
        UUID victima = inscripcion(mesa.jugadores().get(1), mesa);
        UUID sinArbitro = disputaNegativa(mesa, cazador, victima, null);
        UUID conArbitro = disputaNegativa(mesa, victima, cazador,
                inscripcion(mesa.jugadores().get(2), mesa));
        UUID cerrada = disputaNegativa(mesa, cazador, victima, null);
        jdbc.update("update disputa set estado = 'SIN_OBJETO', cerrada_en = now() where id = ?",
                cerrada);

        avisos.alGuardar(new EventoGuardado(mesa.id(), "MISIONES_GENERADAS",
                "{\"tanda\":1,\"misionIds\":[],\"descartadas\":5}", reloj.instant()));
        for (UUID disputa : List.of(sinArbitro, conArbitro, cerrada)) {
            avisos.alGuardar(new EventoGuardado(mesa.id(), "DISPUTA_ARBITRO_SORTEADO",
                    "{\"disputaId\":\"" + disputa + "\",\"arbitroId\":null}",
                    reloj.instant()));
        }

        assertEquals(List.of(), destinos("MISIONES_IA_PENDIENTES", mesa));
        assertEquals(List.of(delMaster), destinos("DISPUTA_PENDIENTE_MASTER", mesa));
        assertEquals(List.of(delSorteado), destinos("DISPUTA_ARBITRO_SORTEADO", mesa));
        assertEquals(sinArbitro.toString(), avisosDe(mesa).stream()
                .filter(aviso -> aviso.token().equals(delMaster)).findFirst().orElseThrow()
                .datos().get("disputaId"));
    }

    @Test
    void conElMasterImplicadoElAvisoDeArbitrarSoloLlegaAlSorteado() {
        Mesa mesa = preparar(3, true);
        String delMaster = movil(mesa.master());
        for (Persona jugador : mesa.jugadores()) {
            movil(jugador);
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        UUID masterId = inscripcion(mesa.master(), mesa);
        UUID cazadorId = jdbc.queryForObject("select inscripcion_id from jugador_partida"
                + " where objetivo_id = ?", UUID.class, masterId);
        given().port(puerto).auth().oauth2(persona(mesa, cazadorId).token())
                .contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, masterId, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);

        assertTrue(destinos("DISPUTA_ARBITRO_SORTEADO", mesa).isEmpty());
        String disputa = given().port(puerto).auth().oauth2(mesa.master().token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", "No me ha eliminado"))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");

        UUID sorteado = jdbc.queryForObject("select arbitro_id from disputa where id = ?::uuid",
                UUID.class, disputa);
        assertEquals(List.of(token(persona(mesa, sorteado))),
                destinos("DISPUTA_ARBITRO_SORTEADO", mesa));
        assertEquals(List.of(token(persona(mesa, cazadorId))),
                destinos("DISPUTA_BLOQUEA_CAZADOR", mesa));
        assertTrue(avisosDe(mesa).stream().noneMatch(aviso -> aviso.token().equals(delMaster)
                && aviso.datos().get("tipo").startsWith("DISPUTA")));
    }

    @Test
    void alAnularSoloSeAvisaAQuienCambiaDeObjetivoODeMision() {
        Mesa mesa = preparar(5);
        for (Persona jugador : mesa.jugadores()) {
            movil(jugador);
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        Persona cazador = mesa.jugadores().getFirst();
        UUID cazadorId = inscripcion(cazador, mesa);
        UUID victimaId = objetivo(cazadorId);
        given().port(puerto).auth().oauth2(cazador.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, victimaId, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
        String disputa = given().port(puerto).auth().oauth2(persona(mesa, victimaId).token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", "No me ha eliminado"))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
        Map<UUID, Asignacion> antes = asignaciones(mesa);
        assertTrue(destinos("OBJETIVO_O_MISION_CAMBIADA", mesa).isEmpty());

        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "VICTIMA"))
                .post(PARTIDA + "/disputas/{disputa}/decision", mesa.id(), disputa)
                .then().statusCode(200);

        Map<UUID, Asignacion> despues = asignaciones(mesa);
        List<String> esperados = despues.entrySet().stream()
                .filter(fila -> !fila.getValue().equals(antes.get(fila.getKey())))
                .map(fila -> token(persona(mesa, fila.getKey()))).toList();
        assertTrue(esperados.contains(token(cazador)));
        assertTrue(esperados.contains(token(persona(mesa, victimaId))));
        assertEquals(ordenados(esperados),
                ordenados(destinos("OBJETIVO_O_MISION_CAMBIADA", mesa)));
    }

    @Test
    void siElMasterBorraSuCuentaSeAvisaDeLaCancelacionConElMotivo() {
        Mesa mesa = preparar(2);
        String delJugador = movil(mesa.jugadores().getFirst());

        given().port(puerto).auth().oauth2(mesa.master().token()).delete("/api/v1/cuentas/yo")
                .then().statusCode(204);

        assertEquals(List.of(delJugador), destinos("PARTIDA_CANCELADA", mesa));
        assertTrue(avisosDe(mesa).getFirst().texto()
                .endsWith("se ha cancelado porque el máster ha borrado su cuenta."));
    }

    @Test
    void elDiaDeVueltaSeNombraSiNoEsHoy() {
        Instant viernes = LocalDate.of(2026, 12, 4).atTime(20, 30).atZone(MADRID).toInstant();
        Instant lunes = LocalDate.of(2026, 12, 7).atTime(8, 0).atZone(MADRID).toInstant();
        assertEquals("el lunes a las 08:00", TareaAvisos.cuando(viernes, lunes));
        assertEquals("a las 21:00", TareaAvisos.cuando(viernes, viernes.plusSeconds(1800)));
    }

    private Eliminacion eliminarParaDisputar() {
        Mesa mesa = preparar(3);
        registrarMoviles(mesa);
        arrancar(mesa);

        Persona cazador = mesa.jugadores().getFirst();
        UUID victimaId = objetivo(inscripcion(cazador, mesa));
        String codigo = CodigosDePrueba.emitir(jdbc, victimaId, reloj.instant());
        given().port(puerto).auth().oauth2(cazador.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", codigo, "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
        return new Eliminacion(mesa, cazador, persona(mesa, victimaId), codigo);
    }

    private String abrirDisputa(Eliminacion eliminacion) {
        return given().port(puerto).auth().oauth2(eliminacion.victima().token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", MOTIVO_DISPUTA))
                .post(PARTIDA + "/disputas", eliminacion.mesa().id()).then().statusCode(201)
                .extract().path("id");
    }

    private void resolverAFavorDelCazador(Mesa mesa, String disputa) {
        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "CAZADOR"))
                .post(PARTIDA + "/disputas/{disputa}/decision", mesa.id(), disputa)
                .then().statusCode(200);
    }

    private Instant prepararClaseDelObjetivo(Mesa mesa, Persona cazador) {
        registrarMoviles(mesa);
        arrancar(mesa);
        UUID objetivoId = objetivo(inscripcion(cazador, mesa));
        Instant clase = LocalDate.ofInstant(reloj.instant(), MADRID)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(LocalTime.of(10, 0))
                .atZone(MADRID).toInstant();
        jdbc.update("update partida set fin_en = ? where id = ?",
                Timestamp.from(clase.plus(Duration.ofDays(1))), mesa.id());
        jdbc.update("insert into franja_horario_inscripcion (inscripcion_id, dia, hora_inicio)"
                + " values (?, 1, '10:00')", objetivoId);
        return clase;
    }

    private List<MensajeAviso> avisosDe(Mesa mesa) {
        List<MensajeAviso> recibidos = ((EnviadorSimulado) enviador).enviados().stream()
                .filter(aviso -> mesa.id().toString().equals(aviso.datos().get("partidaId")))
                .toList();
        for (MensajeAviso aviso : recibidos) {
            String tipo = aviso.datos().get("tipo");
            Set<String> claves = switch (tipo) {
                case "DISPUTA_BLOQUEA_CAZADOR", "DISPUTA_PENDIENTE_MASTER", "DISPUTA_RESUELTA",
                        "DISPUTA_ARBITRO_SORTEADO", "PLAZO_DISPUTA_PROXIMO",
                        "CAZADOR_PUEDE_ELIMINAR" -> Set.of("tipo", "partidaId", "disputaId");
                default -> Set.of("tipo", "partidaId");
            };
            assertEquals(claves, aviso.datos().keySet(), tipo);
        }
        return recibidos;
    }

    private List<String> datosPrivadosDeJugadores(Mesa mesa) {
        List<String> secretos = new ArrayList<>(List.of(mesa.master().alias()));
        mesa.jugadores().forEach(jugador -> secretos.add(jugador.alias()));
        secretos.addAll(jdbc.queryForList("select m.texto from mision m join jugador_partida jp"
                + " on jp.mision_id = m.id where jp.partida_id = ?", String.class, mesa.id()));
        return secretos;
    }

    private List<MensajeAviso> avisos(Mesa mesa, String tipo) {
        return avisosDe(mesa).stream().filter(aviso -> tipo.equals(aviso.datos().get("tipo")))
                .toList();
    }

    private List<String> destinos(String tipo, Mesa mesa) {
        return avisos(mesa, tipo).stream().map(MensajeAviso::token).toList();
    }

    private static void comprobarTextoSinSecretos(MensajeAviso aviso, List<String> secretos) {
        for (String secreto : secretos) {
            assertFalse(aviso.titulo().contains(secreto) || aviso.texto().contains(secreto),
                    () -> "Datos privados en el aviso " + aviso.datos().get("tipo"));
        }
    }

    private void arrancar(Mesa mesa) {
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
    }

    private Response carta(Persona jugador, Mesa mesa) {
        return given().port(puerto).auth().oauth2(jugador.token())
                .get(PARTIDA + "/yo/carta", mesa.id());
    }

    private List<String> registrarMoviles(Mesa mesa) {
        List<String> moviles = new ArrayList<>(List.of(movil(mesa.master())));
        mesa.jugadores().forEach(jugador -> moviles.add(movil(jugador)));
        return moviles;
    }

    private static List<String> ordenados(List<String> lista) {
        return lista.stream().sorted().toList();
    }

    private void fijar(Instant instante) {
        when(reloj.instant()).thenReturn(instante);
    }

    private Response registrarMovil(String acceso, String token) {
        return given().port(puerto).auth().oauth2(acceso).contentType(ContentType.JSON)
                .body(Map.of("token", token)).post(DISPOSITIVOS);
    }

    private String movil(Persona persona) {
        String token = token(persona);
        registrarMovil(persona.token(), token).then().statusCode(204);
        return token;
    }

    private static String token(Persona persona) {
        return "ExponentPushToken[" + persona.id() + "]";
    }

    private UUID duenoDe(String token) {
        return jdbc.queryForObject("select cuenta_id from dispositivo_aviso where token = ?",
                UUID.class, token);
    }

    private Mesa preparar(int numJugadores) {
        return preparar(numJugadores, false);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega) {
        return preparar(numJugadores, masterJuega, "BIBLIOTECA");
    }

    private Mesa preparar(int numJugadores, boolean masterJuega, String tipoMisiones) {
        Persona master = registrar();
        Instant arranque = reloj.instant().plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Avisos " + master.alias()
                                .substring(3, 8), "inicioEn", arranque.toString(),
                        "finEn", arranque.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", tipoMisiones, "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", masterJuega))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        UUID id = UUID.fromString(creada.path("id"));
        List<Persona> jugadores = new ArrayList<>();
        while (jugadores.size() < numJugadores) {
            Persona jugador = registrar();
            given().port(puerto).auth().oauth2(jugador.token()).contentType(ContentType.JSON)
                    .body(Map.of("codigo", creada.<String>path("codigoInvitacion"),
                            "aceptaNormas", true))
                    .post("/api/v1/inscripciones").then().statusCode(201);
            jugadores.add(jugador);
        }
        return new Mesa(id, master, jugadores);
    }

    private Persona registrar() {
        String alias = "av_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Response r = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().response();
        return new Persona(UUID.fromString(r.path("cuenta.id")), alias, r.path("tokenAcceso"));
    }

    private UUID inscripcion(Persona persona, Mesa mesa) {
        return jdbc.queryForObject("select id from inscripcion where partida_id = ?"
                + " and cuenta_id = ?", UUID.class, mesa.id(), persona.id());
    }

    private Persona persona(Mesa mesa, UUID inscripcionId) {
        UUID cuenta = jdbc.queryForObject("select cuenta_id from inscripcion where id = ?",
                UUID.class, inscripcionId);
        return mesa.jugadores().stream().filter(jugador -> jugador.id().equals(cuenta))
                .findFirst().orElseThrow();
    }

    private UUID disputaNegativa(Mesa mesa, UUID cazador, UUID victima, UUID arbitro) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into disputa (id, partida_id, tipo, cazador_id, victima_id,"
                + " texto_apertura, arbitro_id, plazo_hasta, estado, abierta_en)"
                + " values (?, ?, 'NEGATIVA', ?, ?, 'No me enseña el código', ?,"
                + " now() + interval '6 hours', 'ABIERTA', now())", id, mesa.id(), cazador,
                victima, arbitro);
        return id;
    }

    private Map<UUID, Asignacion> asignaciones(Mesa mesa) {
        Map<UUID, Asignacion> asignaciones = new HashMap<>();
        for (Map<String, Object> fila : jdbc.queryForList("select inscripcion_id, objetivo_id,"
                + " mision_id from jugador_partida where partida_id = ? and estado = 'VIVO'",
                mesa.id())) {
            asignaciones.put((UUID) fila.get("inscripcion_id"),
                    new Asignacion((UUID) fila.get("objetivo_id"), (UUID) fila.get("mision_id")));
        }
        return asignaciones;
    }

    private UUID objetivo(UUID inscripcionId) {
        return jdbc.queryForObject("select objetivo_id from jugador_partida"
                + " where inscripcion_id = ?", UUID.class, inscripcionId);
    }

    private record Eliminacion(Mesa mesa, Persona cazador, Persona victima, String codigo) {
    }

    private record Asignacion(UUID objetivo, UUID mision) {
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Mesa(UUID id, Persona master, List<Persona> jugadores) {
    }
}
