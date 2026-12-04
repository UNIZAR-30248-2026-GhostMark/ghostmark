package es.unizar.ghostmark.backend.aviso;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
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
        String token = movil(ana);
        given().port(puerto).auth().oauth2(ana.token()).delete("/api/v1/cuentas/yo")
                .then().statusCode(204);
        assertEquals(0, jdbc.queryForObject("select count(*) from dispositivo_aviso"
                + " where token = ?", Integer.class, token));
    }

    @Test
    void elArranqueLaDisputaYElCierreAvisanAQuienTocaSinDatosSecretos() {
        Mesa mesa = preparar(4);
        Persona sinMovil = mesa.jugadores().getLast();
        List<String> moviles = new ArrayList<>(List.of(movil(mesa.master())));
        for (Persona jugador : mesa.jugadores()) {
            if (jugador != sinMovil) {
                moviles.add(movil(jugador));
            }
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        assertEquals(ordenados(moviles), ordenados(destinos("PARTIDA_ARRANCADA", mesa)));
        avisosDe(mesa).forEach(aviso -> {
            assertEquals("La partida ha empezado", aviso.titulo());
            assertTrue(aviso.texto().startsWith("Avisos "));
        });

        UUID cazadorId = inscripcion(mesa.jugadores().getFirst(), mesa);
        UUID victimaId = objetivo(cazadorId);
        Persona victima = persona(mesa, victimaId);
        given().port(puerto).auth().oauth2(mesa.jugadores().getFirst().token())
                .contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, victimaId, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
        String disputa = given().port(puerto).auth().oauth2(victima.token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", "No me ha eliminado"))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
        assertEquals(List.of(token(mesa.jugadores().getFirst())),
                destinos("DISPUTA_BLOQUEA_CAZADOR", mesa));
        assertEquals(List.of(moviles.getFirst()), destinos("DISPUTA_PENDIENTE_MASTER", mesa));
        assertEquals(disputa, avisosDe(mesa).stream()
                .filter(aviso -> "DISPUTA_PENDIENTE_MASTER".equals(aviso.datos().get("tipo")))
                .findFirst().orElseThrow().datos().get("disputaId"));

        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "CAZADOR"))
                .post(PARTIDA + "/disputas/{disputa}/decision", mesa.id(), disputa)
                .then().statusCode(200);
        assertEquals(ordenados(List.of(token(mesa.jugadores().getFirst()), token(victima))
                .stream().filter(moviles::contains).toList()),
                ordenados(destinos("DISPUTA_RESUELTA", mesa)));
        assertTrue(avisosDe(mesa).stream().anyMatch(aviso -> aviso.token()
                .equals(token(mesa.jugadores().getFirst()))
                && "DISPUTA_RESUELTA".equals(aviso.datos().get("tipo"))
                && aviso.texto().endsWith("Ya puedes volver a eliminar.")));

        List<String> secretos = new ArrayList<>();
        for (Persona jugador : mesa.jugadores()) {
            secretos.add(jugador.alias());
        }
        secretos.addAll(jdbc.queryForList("select m.texto from mision m join jugador_partida jp"
                + " on jp.mision_id = m.id where jp.partida_id = ?", String.class, mesa.id()));
        fijar(reloj.instant().plus(Duration.ofMinutes(11)));
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/cierre", mesa.id()).then().statusCode(200);
        assertEquals(ordenados(moviles), ordenados(destinos("PARTIDA_CERRADA", mesa)));

        for (MensajeAviso aviso : avisosDe(mesa)) {
            for (String secreto : secretos) {
                assertFalse(aviso.titulo().contains(secreto) || aviso.texto().contains(secreto));
            }
        }
    }

    @Test
    void sinJugadoresSuficientesSeAvisaDeLaCancelacion() {
        Mesa mesa = preparar(1);
        String delMaster = movil(mesa.master());
        String delJugador = movil(mesa.jugadores().getFirst());
        jdbc.update("update partida set inicio_en = ? where id = ?",
                Timestamp.from(reloj.instant().minusSeconds(1)), mesa.id());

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

        given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", "MISION", "texto", "Mi misión no se puede hacer"))
                .post(PARTIDA + "/reportes", mesa.id()).then().statusCode(201);
        given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", "JUGADOR", "texto", "No respeta las normas",
                        "inscripcionId", inscripcion(mesa.jugadores().get(1), mesa).toString()))
                .post(PARTIDA + "/reportes", mesa.id()).then().statusCode(201);

        assertEquals(List.of(delMaster, delMaster), destinos("REPORTE_RECIBIDO", mesa));
        assertTrue(avisosDe(mesa).stream()
                .filter(aviso -> "REPORTE_RECIBIDO".equals(aviso.datos().get("tipo")))
                .noneMatch(aviso -> aviso.texto().contains("misión no")
                        || aviso.texto().contains(autor.alias())));
    }

    @Test
    void laTareaAvisaDelPlazoDeUnaDisputaYDeLaDisponibilidadDelObjetivo() {
        Mesa mesa = preparar(3);
        String delMaster = movil(mesa.master());
        for (Persona jugador : mesa.jugadores()) {
            movil(jugador);
        }
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/arranque", mesa.id()).then().statusCode(200);
        UUID cazadorId = inscripcion(mesa.jugadores().getFirst(), mesa);
        UUID objetivoId = objetivo(cazadorId);

        Instant lunes = LocalDate.now(MADRID).plusDays(1)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(LocalTime.of(10, 0))
                .atZone(MADRID).toInstant();
        jdbc.update("update partida set fin_en = ? where id = ?",
                Timestamp.from(lunes.plus(Duration.ofDays(1))), mesa.id());
        jdbc.update("insert into franja_horario_inscripcion (inscripcion_id, dia, hora_inicio)"
                + " values (?, 1, '10:00')", objetivoId);
        tarea.revisar(lunes.minus(Duration.ofMinutes(30)));
        assertEquals(List.of(), destinos("OBJETIVO_NO_DISPONIBLE", mesa));
        tarea.revisar(lunes);
        List<String> afectados = List.of(token(persona(mesa, cazadorId)));
        assertEquals(afectados, destinos("OBJETIVO_NO_DISPONIBLE", mesa));
        assertEquals("Vuelve a estar disponible a las 10:30.", avisosDe(mesa).stream()
                .filter(aviso -> "OBJETIVO_NO_DISPONIBLE".equals(aviso.datos().get("tipo")))
                .findFirst().orElseThrow().texto());
        tarea.revisar(lunes.plus(Duration.ofMinutes(15)));
        assertEquals(List.of(), destinos("OBJETIVO_DISPONIBLE", mesa));
        tarea.revisar(lunes.plus(Duration.ofMinutes(30)));
        assertEquals(afectados, destinos("OBJETIVO_DISPONIBLE", mesa));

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
        tarea.revisar(plazo.minus(Duration.ofMinutes(45)));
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
        Map<UUID, UUID> antes = objetivos(mesa);

        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "VICTIMA"))
                .post(PARTIDA + "/disputas/{disputa}/decision", mesa.id(), disputa)
                .then().statusCode(200);

        Map<UUID, UUID> despues = objetivos(mesa);
        List<String> esperados = new ArrayList<>();
        for (Map.Entry<UUID, UUID> fila : despues.entrySet()) {
            if (!fila.getValue().equals(antes.get(fila.getKey()))
                    || fila.getKey().equals(cazadorId) || fila.getKey().equals(victimaId)) {
                esperados.add(token(persona(mesa, fila.getKey())));
            }
        }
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

    private List<MensajeAviso> avisosDe(Mesa mesa) {
        return ((EnviadorSimulado) enviador).enviados().stream()
                .filter(aviso -> mesa.id().toString().equals(aviso.datos().get("partidaId")))
                .toList();
    }

    private List<String> destinos(String tipo, Mesa mesa) {
        return avisosDe(mesa).stream().filter(aviso -> tipo.equals(aviso.datos().get("tipo")))
                .map(MensajeAviso::token).toList();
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
        Persona master = registrar();
        Instant arranque = reloj.instant().plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Avisos " + master.alias()
                                .substring(3, 9), "inicioEn", arranque.toString(),
                        "finEn", arranque.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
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

    private Map<UUID, UUID> objetivos(Mesa mesa) {
        Map<UUID, UUID> objetivos = new HashMap<>();
        for (Map<String, Object> fila : jdbc.queryForList("select inscripcion_id, objetivo_id"
                + " from jugador_partida where partida_id = ? and estado = 'VIVO'", mesa.id())) {
            objetivos.put((UUID) fila.get("inscripcion_id"), (UUID) fila.get("objetivo_id"));
        }
        return objetivos;
    }

    private UUID objetivo(UUID inscripcionId) {
        return jdbc.queryForObject("select objetivo_id from jugador_partida"
                + " where inscripcion_id = ?", UUID.class, inscripcionId);
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Mesa(UUID id, Persona master, List<Persona> jugadores) {
    }
}
