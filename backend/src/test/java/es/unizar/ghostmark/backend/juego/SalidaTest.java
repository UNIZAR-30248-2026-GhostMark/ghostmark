package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
class SalidaTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ServicioCierre cierre;

    @MockitoBean
    Clock reloj;

    @BeforeEach
    void fijarReloj() {
        when(reloj.instant()).thenReturn(
                Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(30));
        when(reloj.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void quienAbandonaVivoLoHeredaSuCazadorSinSumarYYaNoJuega() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(saliente);
        UUID objetivo = objetivo(saliente);
        UUID mision = mision(saliente);
        jdbc.update("update jugador_partida set intentos_fallidos = 2 where inscripcion_id = ?",
                cazador);

        abandonar(mesa, saliente).then().statusCode(204);

        assertEquals(objetivo, objetivo(cazador));
        assertEquals(mision, mision(cazador));
        assertEquals(0, entero("eliminaciones", cazador));
        assertEquals(0, entero("intentos_fallidos", cazador));
        assertEquals("ABANDONADO", estado(saliente));
        assertNull(objetivo(saliente));
        assertNotNull(jdbc.queryForObject("select salida_en from jugador_partida"
                + " where inscripcion_id = ?", OffsetDateTime.class, saliente));
        assertEquals("PROPIO", ultimoEvento(mesa, "JUGADOR_ABANDONA", "motivo"));
        assertEquals(cazador.toString(), ultimoEvento(mesa, "JUGADOR_ABANDONA", "herederoId"));
        feed(mesa, mesa.master().token()).then().statusCode(200)
                .body("[0].tipo", equalTo("ABANDONO"))
                .body("[0].alias", equalTo(persona(mesa, saliente).alias()));
        given().port(puerto).auth().oauth2(mesa.master().token())
                .get(PARTIDA + "/inscritos", mesa.id()).then().statusCode(200)
                .body("find { it.id == '" + saliente + "' }.estado", equalTo("ABANDONADO"));
        given().port(puerto).auth().oauth2(token(mesa, saliente))
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .body("find { it.id == '" + mesa.id() + "' }.miEstado", equalTo("ABANDONADO"));

        String fuera = token(mesa, saliente);
        for (String ruta : List.of("/yo/carta", "/yo/codigo", "/feed", "/disputas")) {
            given().port(puerto).auth().oauth2(fuera).get(PARTIDA + ruta, mesa.id())
                    .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        }
        abandonar(mesa, saliente).then().statusCode(409)
                .body("codigo", equalTo("JUGADOR_FUERA"));
    }

    @Test
    void elMasterExpulsaYNadieMasPuede() {
        Mesa mesa = preparar(4, true);
        UUID master = mesa.inscritos().getFirst();
        UUID jugador = mesa.inscritos().get(1);
        UUID expulsado = mesa.inscritos().get(2);

        expulsar(mesa, token(mesa, jugador), expulsado.toString()).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));
        expulsar(mesa, registrar().token(), expulsado.toString()).then().statusCode(404);
        expulsar(mesa, mesa.master().token(), "no-es-un-id").then().statusCode(400)
                .body("codigo", equalTo("DATOS_NO_VALIDOS"));
        expulsar(mesa, mesa.master().token(), UUID.randomUUID().toString())
                .then().statusCode(404);
        expulsar(mesa, mesa.master().token(), master.toString()).then().statusCode(409)
                .body("codigo", equalTo("ES_MASTER"));

        UUID cazador = cazadorDe(expulsado);
        UUID objetivo = objetivo(expulsado);
        expulsar(mesa, mesa.master().token(), expulsado.toString()).then().statusCode(204);
        assertEquals("EXPULSADO", estado(expulsado));
        assertEquals(objetivo, objetivo(cazador));
        assertNull(ultimoEvento(mesa, "JUGADOR_EXPULSADO", "motivo"));
        feed(mesa, token(mesa, jugador)).then().statusCode(200)
                .body("[0].tipo", equalTo("EXPULSION"));
        expulsar(mesa, mesa.master().token(), expulsado.toString()).then().statusCode(409)
                .body("codigo", equalTo("JUGADOR_FUERA"));
    }

    @Test
    void unEliminadoSeVaSinHerenciaYElUnicoVivoNoPuedeIrse() {
        Mesa mesa = preparar(3, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID primera = objetivo(cazador);
        eliminar(mesa, cazador, primera);
        UUID segunda = objetivo(cazador);

        abandonar(mesa, primera).then().statusCode(204);
        assertEquals("ABANDONADO", estado(primera));
        assertEquals(segunda, objetivo(cazador));
        assertNull(ultimoEvento(mesa, "JUGADOR_ABANDONA", "herederoId"));

        eliminar(mesa, cazador, segunda);
        abandonar(mesa, cazador).then().statusCode(409).body("codigo", equalTo("ULTIMO_VIVO"));
        expulsar(mesa, mesa.master().token(), cazador.toString()).then().statusCode(409)
                .body("codigo", equalTo("ULTIMO_VIVO"));
        expulsar(mesa, mesa.master().token(), segunda.toString()).then().statusCode(204);
    }

    @Test
    void conLaPartidaSinArrancarNoSePuedeSalir() {
        Persona master = registrar();
        Response creada = crear(master, false);
        Persona jugador = registrar();
        inscribir(jugador, creada);
        given().port(puerto).auth().oauth2(jugador.token())
                .post(PARTIDA + "/abandono", creada.<String>path("id")).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_EN_JUEGO"));
        given().port(puerto).auth().oauth2(master.token())
                .post(PARTIDA + "/abandono", creada.<String>path("id")).then().statusCode(404);
    }

    @Test
    void elCazadorAcusadoQueSeVaPierdeLaDisputaYLaVictimaRevive() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        String disputa = abrir(mesa, victima, "ELIMINACION");

        expulsar(mesa, mesa.master().token(), cazador.toString()).then().statusCode(204);

        assertEquals("RESUELTA", campoDisputa(disputa, "estado"));
        assertEquals("VICTIMA", campoDisputa(disputa, "razon"));
        assertEquals("SALIDA", campoDisputa(disputa, "resuelta_por"));
        assertEquals("VIVO", estado(victima));
        assertEquals("EXPULSADO", estado(cazador));
        assertEquals(1, eventos(mesa, "ELIMINACION_ANULADA"));
        comprobarCiclo(mesa, 3);
    }

    @Test
    void laVictimaQueSeVaPierdeLaDisputaYElCazadorSeDesbloquea() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        String disputa = abrir(mesa, victima, "ELIMINACION");

        abandonar(mesa, victima).then().statusCode(204);

        assertEquals("RESUELTA", campoDisputa(disputa, "estado"));
        assertEquals("CAZADOR", campoDisputa(disputa, "razon"));
        assertEquals("SALIDA", campoDisputa(disputa, "resuelta_por"));
        given().port(puerto).auth().oauth2(token(mesa, cazador))
                .get(PARTIDA + "/yo/carta", mesa.id()).then().statusCode(200)
                .body("bloqueadoPorDisputa", equalTo(false));
        comprobarCiclo(mesa, 3);
    }

    @Test
    void lasNegativasQuedanSinObjetoYSiSeVaElArbitroSeSorteaOtro() {
        Mesa mesa = preparar(5, true);
        UUID master = mesa.inscritos().getFirst();
        UUID negado = objetivo(master);
        String negativa = abrir(mesa, master, "NEGATIVA");
        UUID arbitro = jdbc.queryForObject("select arbitro_id from disputa where id = ?",
                UUID.class, UUID.fromString(negativa));
        assertNotNull(arbitro);

        abandonar(mesa, arbitro).then().statusCode(204);
        UUID nuevo = jdbc.queryForObject("select arbitro_id from disputa where id = ?",
                UUID.class, UUID.fromString(negativa));
        assertNotEquals(arbitro, nuevo);
        assertEquals("ARBITRO_FUERA", ultimoEvento(mesa, "DISPUTA_ARBITRO_SORTEADO", "motivo"));
        assertEquals("ABIERTA", campoDisputa(negativa, "estado"));

        abandonar(mesa, negado).then().statusCode(204);
        assertEquals("SIN_OBJETO", campoDisputa(negativa, "estado"));
    }

    @Test
    void alBorrarLaCuentaEnJuegoSuCazadorLoHereda() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(saliente);
        UUID objetivo = objetivo(saliente);

        given().port(puerto).auth().oauth2(token(mesa, saliente))
                .delete("/api/v1/cuentas/yo").then().statusCode(204);

        assertEquals("ABANDONADO", estado(saliente));
        assertEquals(objetivo, objetivo(cazador));
        assertEquals("CUENTA_BORRADA", ultimoEvento(mesa, "JUGADOR_ABANDONA", "motivo"));
        feed(mesa, mesa.master().token()).then().statusCode(200)
                .body("[0].tipo", equalTo("ABANDONO")).body("[0].alias", nullValue());
    }

    @Test
    void quienYaSeFueNoReviveAlAnularLaCadenaPeroSuEliminacionSePierde() {
        Mesa mesa = preparar(5, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID primera = objetivo(cazador);
        eliminar(mesa, cazador, primera);
        UUID segunda = objetivo(cazador);
        eliminar(mesa, cazador, segunda);
        abandonar(mesa, segunda).then().statusCode(204);

        String disputa = abrir(mesa, primera, "ELIMINACION");
        decidir(mesa, disputa, "VICTIMA");

        assertEquals("VIVO", estado(primera));
        assertEquals("ABANDONADO", estado(segunda));
        assertNull(mision(segunda));
        assertEquals(0, entero("eliminaciones", cazador));
        comprobarCiclo(mesa, 4);
        feed(mesa, mesa.master().token()).then().statusCode(200)
                .body("findAll { it.tipo == 'ANULACION' }.alias",
                        equalTo(List.of(persona(mesa, primera).alias())));
    }

    @Test
    void expulsarAlCazadorConLaCadenaAbiertaNoReviveAQuienYaSeFue() {
        Mesa mesa = preparar(5, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID primera = objetivo(cazador);
        eliminar(mesa, cazador, primera);
        UUID segunda = objetivo(cazador);
        eliminar(mesa, cazador, segunda);
        abandonar(mesa, segunda).then().statusCode(204);
        abrir(mesa, primera, "ELIMINACION");

        expulsar(mesa, mesa.master().token(), cazador.toString()).then().statusCode(204);

        assertEquals("VIVO", estado(primera));
        assertEquals("ABANDONADO", estado(segunda));
        comprobarCiclo(mesa, 3);
    }

    @Test
    void elUnicoVivoVuelveATenerMisionSiLaVictimaRevive() {
        for (boolean abandona : List.of(true, false)) {
            Mesa mesa = preparar(3, false);
            UUID cazador = mesa.inscritos().getFirst();
            UUID victima = objetivo(cazador);
            eliminar(mesa, cazador, victima);
            UUID solo = objetivo(cazador);
            if (abandona) {
                abandonar(mesa, cazador).then().statusCode(204);
            } else {
                eliminar(mesa, solo, cazador);
            }
            assertNull(objetivo(solo));
            assertNull(mision(solo));

            decidir(mesa, abrir(mesa, victima, "ELIMINACION"), "VICTIMA");

            comprobarCiclo(mesa, 2);
            assertNotNull(mision(victima));
            assertNotNull(mision(solo));
            assertNotEquals(mision(victima), mision(solo));
        }
    }

    @Test
    void quienEstaFueraNiEliminaNiAbreNiRespondeNiVeDisputas() {
        Mesa mesa = preparar(5, true);
        UUID master = mesa.inscritos().getFirst();
        UUID victima = objetivo(master);
        eliminar(mesa, master, victima);
        UUID jugador = objetivo(master);
        UUID otra = objetivo(jugador);
        eliminar(mesa, jugador, otra);
        abandonar(mesa, jugador).then().statusCode(204);
        abandonar(mesa, master).then().statusCode(204);
        String deMaster = abrir(mesa, victima, "ELIMINACION");
        String deJugador = abrir(mesa, otra, "ELIMINACION");

        String fuera = token(mesa, jugador);
        peticion(fuera, Map.of("codigo", "123456", "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        peticion(fuera, Map.of("tipo", "NEGATIVA", "texto", "No fue así."))
                .post(PARTIDA + "/disputas", mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        peticion(fuera, Map.of("texto", "Sí fue."))
                .post(PARTIDA + "/disputas/" + deJugador + "/respuesta", mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        given().port(puerto).auth().oauth2(fuera)
                .get(PARTIDA + "/disputas/" + deJugador, mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        // El máster que jugaba sigue viendo las disputas, pero no responde la suya.
        given().port(puerto).auth().oauth2(mesa.master().token())
                .get(PARTIDA + "/disputas/" + deMaster, mesa.id())
                .then().statusCode(200).body("puedoResponder", equalTo(false));
        peticion(mesa.master().token(), Map.of("texto", "Sí fue."))
                .post(PARTIDA + "/disputas/" + deMaster + "/respuesta", mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
    }

    @Test
    void elHerederoBloqueadoPorFallosQuedaLibre() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(saliente);
        jdbc.update("update jugador_partida set bloqueado_hasta = ? where inscripcion_id = ?",
                OffsetDateTime.ofInstant(reloj.instant().plusSeconds(60), ZoneOffset.UTC),
                cazador);

        abandonar(mesa, saliente).then().statusCode(204);

        assertNull(jdbc.queryForObject("select bloqueado_hasta from jugador_partida"
                + " where inscripcion_id = ?", OffsetDateTime.class, cazador));
    }

    @Test
    void siQuedanDosYUnoAbandonaElOtroGana() {
        Mesa mesa = preparar(3, false);
        UUID queda = mesa.inscritos().getFirst();
        abandonar(mesa, objetivo(queda)).then().statusCode(204);
        abandonar(mesa, objetivo(queda)).then().statusCode(204);

        assertNull(objetivo(queda));
        assertNull(mision(queda));
        assertNull(ultimoEvento(mesa, "JUGADOR_ABANDONA", "objetivoHeredadoId"));
        assertTrue(cierre.aplicarCierre(mesa.id(), reloj.instant()));
        Map<String, Object> resumen = jdbc.queryForMap("select motivo, ganadores::text as ganadores"
                + " from resumen_partida where partida_id = ?", mesa.id());
        assertEquals("ULTIMO_SUPERVIVIENTE", resumen.get("motivo"));
        assertTrue(resumen.get("ganadores").toString().contains(queda.toString()));
    }

    @Test
    void desdeLaFechaDeFinNadieSale() {
        Mesa mesa = preparar(3, false);
        // Con una disputa abierta la partida no se cierra sola al llegar la fecha de fin.
        UUID jugador = mesa.inscritos().getFirst();
        abrir(mesa, jugador, "NEGATIVA");
        OffsetDateTime fin = OffsetDateTime.ofInstant(reloj.instant(), ZoneOffset.UTC);
        jdbc.update("update partida set inicio_en = ?, fin_en = ? where id = ?",
                fin.minusDays(2), fin, mesa.id());

        abandonar(mesa, jugador).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_EN_JUEGO"));
        expulsar(mesa, mesa.master().token(), jugador.toString()).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_EN_JUEGO"));
        given().port(puerto).auth().oauth2(token(mesa, jugador))
                .delete("/api/v1/cuentas/yo").then().statusCode(204);
        assertEquals("VIVO", estado(jugador));
    }

    @Test
    void elUnicoVivoQueBorraSuCuentaSigueVivo() {
        Mesa mesa = preparar(3, false);
        UUID jugador = mesa.inscritos().getFirst();
        eliminar(mesa, jugador, objetivo(jugador));
        eliminar(mesa, jugador, objetivo(jugador));

        given().port(puerto).auth().oauth2(token(mesa, jugador))
                .delete("/api/v1/cuentas/yo").then().statusCode(204);

        assertEquals("VIVO", estado(jugador));
        assertEquals(0, eventos(mesa, "JUGADOR_ABANDONA"));
    }

    @Test
    void elSorteoNoEligeANadieQueEsteFuera() {
        // Cuatro jugadores con el máster: solo hay dos candidatos para arbitrar su negativa.
        for (int i = 0; i < 5; i++) {
            Mesa mesa = preparar(4, true);
            UUID master = mesa.inscritos().getFirst();
            UUID negado = objetivo(master);
            List<UUID> candidatos = mesa.inscritos().stream()
                    .filter(id -> !id.equals(master) && !id.equals(negado)).toList();
            abandonar(mesa, candidatos.getFirst()).then().statusCode(204);
            UUID disputa = UUID.fromString(abrir(mesa, master, "NEGATIVA"));
            assertEquals(candidatos.getLast(), arbitro(disputa));

            abandonar(mesa, candidatos.getLast()).then().statusCode(204);
            assertNull(arbitro(disputa));
            assertEquals("ABIERTA", campoDisputa(disputa.toString(), "estado"));
        }
    }

    @Test
    void quienSeVaConservaSusEliminacionesYLaHoraEnQueLoEliminaron() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        expulsar(mesa, mesa.master().token(), cazador.toString()).then().statusCode(204);
        expulsar(mesa, mesa.master().token(), victima.toString()).then().statusCode(204);

        assertEquals(1, entero("eliminaciones", cazador));
        assertNotNull(jdbc.queryForObject("select eliminado_en from jugador_partida"
                + " where inscripcion_id = ?", OffsetDateTime.class, victima));
    }

    @Test
    void elMasterQueJuegaYAbandonaSigueSiendoMaster() {
        Mesa mesa = preparar(4, true);
        UUID master = mesa.inscritos().getFirst();
        abandonar(mesa, master).then().statusCode(204);
        String token = mesa.master().token();

        given().port(puerto).auth().oauth2(token).get(PARTIDA + "/yo/carta", mesa.id())
                .then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
        feed(mesa, token).then().statusCode(200);
        given().port(puerto).auth().oauth2(token).get(PARTIDA + "/disputas", mesa.id())
                .then().statusCode(200);
        expulsar(mesa, token, mesa.inscritos().get(1).toString()).then().statusCode(204);
    }

    private UUID arbitro(UUID disputa) {
        return jdbc.queryForObject("select arbitro_id from disputa where id = ?", UUID.class,
                disputa);
    }

    private RequestSpecification peticion(String token, Map<String, Object> cuerpo) {
        return given().port(puerto).auth().oauth2(token).contentType(ContentType.JSON)
                .body(cuerpo);
    }

    private void decidir(Mesa mesa, String disputa, String razon) {
        peticion(mesa.master().token(), Map.of("razon", razon))
                .post(PARTIDA + "/disputas/" + disputa + "/decision", mesa.id())
                .then().statusCode(200);
    }

    private Response abandonar(Mesa mesa, UUID inscripcionId) {
        return given().port(puerto).auth().oauth2(token(mesa, inscripcionId))
                .post(PARTIDA + "/abandono", mesa.id());
    }

    private Response expulsar(Mesa mesa, String token, String inscripcionId) {
        return given().port(puerto).auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", inscripcionId))
                .post(PARTIDA + "/expulsiones", mesa.id());
    }

    private Response feed(Mesa mesa, String token) {
        return given().port(puerto).auth().oauth2(token).get(PARTIDA + "/feed", mesa.id());
    }

    private String abrir(Mesa mesa, UUID quien, String tipo) {
        return given().port(puerto).auth().oauth2(token(mesa, quien))
                .contentType(ContentType.JSON).body(Map.of("tipo", tipo, "texto", "No fue así."))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
    }

    private void eliminar(Mesa mesa, UUID cazador, UUID victima) {
        given().port(puerto).auth().oauth2(token(mesa, cazador)).contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, victima, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
    }

    private void comprobarCiclo(Mesa mesa, int vivos) {
        List<UUID> ids = jdbc.queryForList("select inscripcion_id from jugador_partida"
                + " where partida_id = ? and estado = 'VIVO'", UUID.class, mesa.id());
        assertEquals(vivos, ids.size());
        UUID actual = ids.getFirst();
        for (int i = 0; i < vivos; i++) {
            actual = objetivo(actual);
            assertEquals("VIVO", estado(actual));
        }
        assertEquals(ids.getFirst(), actual);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega) {
        Persona master = registrar();
        Response creada = crear(master, masterJuega);
        UUID id = UUID.fromString(creada.path("id"));
        List<Persona> jugadores = new ArrayList<>();
        if (masterJuega) {
            jugadores.add(master);
        }
        while (jugadores.size() < numJugadores) {
            Persona jugador = registrar();
            inscribir(jugador, creada);
            jugadores.add(jugador);
        }
        given().port(puerto).auth().oauth2(master.token())
                .post(PARTIDA + "/arranque", id).then().statusCode(200);
        List<UUID> inscritos = new ArrayList<>();
        for (Persona jugador : jugadores) {
            inscritos.add(jdbc.queryForObject("select id from inscripcion"
                    + " where partida_id = ? and cuenta_id = ?", UUID.class, id, jugador.id()));
        }
        return new Mesa(id, master, jugadores, inscritos);
    }

    private Response crear(Persona master, boolean masterJuega) {
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        return given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Salidas", "inicioEn",
                        inicio.toString(), "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", masterJuega))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
    }

    private void inscribir(Persona jugador, Response partida) {
        given().port(puerto).auth().oauth2(jugador.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", partida.<String>path("codigoInvitacion"),
                        "aceptaNormas", true))
                .post("/api/v1/inscripciones").then().statusCode(201);
    }

    private Persona registrar() {
        String alias = "sa_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Response r = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().response();
        return new Persona(UUID.fromString(r.path("cuenta.id")), alias, r.path("tokenAcceso"));
    }

    private Persona persona(Mesa mesa, UUID inscripcionId) {
        return mesa.jugadores().get(mesa.inscritos().indexOf(inscripcionId));
    }

    private String token(Mesa mesa, UUID inscripcionId) {
        return persona(mesa, inscripcionId).token();
    }

    private UUID objetivo(UUID jugador) {
        return jdbc.queryForObject("select objetivo_id from jugador_partida"
                + " where inscripcion_id = ?", UUID.class, jugador);
    }

    private UUID mision(UUID jugador) {
        return jdbc.queryForObject("select mision_id from jugador_partida"
                + " where inscripcion_id = ?", UUID.class, jugador);
    }

    private UUID cazadorDe(UUID victima) {
        return jdbc.queryForObject("select inscripcion_id from jugador_partida"
                + " where objetivo_id = ? and estado = 'VIVO'", UUID.class, victima);
    }

    private String estado(UUID jugador) {
        return jdbc.queryForObject("select estado from jugador_partida"
                + " where inscripcion_id = ?", String.class, jugador);
    }

    private int entero(String columna, UUID jugador) {
        return jdbc.queryForObject("select " + columna + " from jugador_partida"
                + " where inscripcion_id = ?", Integer.class, jugador);
    }

    private String campoDisputa(String disputa, String columna) {
        return jdbc.queryForObject("select " + columna + " from disputa where id = ?",
                String.class, UUID.fromString(disputa));
    }

    private String ultimoEvento(Mesa mesa, String tipo, String campo) {
        return jdbc.queryForObject("select datos->>? from evento where partida_id = ?"
                + " and tipo = ? order by secuencia desc limit 1",
                String.class, campo, mesa.id(), tipo);
    }

    private int eventos(Mesa mesa, String tipo) {
        return jdbc.queryForObject("select count(*) from evento"
                + " where partida_id = ? and tipo = ?", Integer.class, mesa.id(), tipo);
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Mesa(UUID id, Persona master, List<Persona> jugadores, List<UUID> inscritos) {
    }
}
