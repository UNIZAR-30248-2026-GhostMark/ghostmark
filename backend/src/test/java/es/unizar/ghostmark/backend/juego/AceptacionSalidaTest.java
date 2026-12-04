package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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

/**
 * PBI 12a (#12), tarea 12a.4 (#369): un test de aceptación por cada caso de los dos criterios.
 * Todo pasa por la API real (abandono, expulsiones, carta, feed, inscritos y disputas); la base
 * de datos solo se lee para saber quién persigue a quién al preparar cada caso.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AceptacionSalidaTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    Clock reloj;

    @BeforeEach
    void fijarReloj() {
        when(reloj.instant()).thenReturn(
                Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(30));
        when(reloj.getZone()).thenReturn(ZoneOffset.UTC);
    }

    // Criterio 1: un jugador puede abandonar cuando quiera, sin dar explicaciones.

    @Test
    void criterio1UnJugadorVivoAbandonaSinDarExplicaciones() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();

        // Sin cuerpo: no se pide motivo.
        given().port(puerto).auth().oauth2(token(mesa, saliente))
                .post(PARTIDA + "/abandono", mesa.id()).then().statusCode(204);

        inscritos(mesa, mesa.master().token()).then().statusCode(200)
                .body("find { it.id == '" + saliente + "' }.estado", equalTo("ABANDONADO"));
        given().port(puerto).auth().oauth2(token(mesa, saliente))
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .body("find { it.id == '" + mesa.id() + "' }.miEstado", equalTo("ABANDONADO"));
        carta(mesa, saliente).then().statusCode(409).body("codigo", equalTo("JUGADOR_FUERA"));
    }

    @Test
    void criterio1UnJugadorEliminadoTambienPuedeAbandonar() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);

        abandonar(mesa, victima).then().statusCode(204);

        inscritos(mesa, token(mesa, cazador)).then().statusCode(200)
                .body("find { it.id == '" + victima + "' }.estado", equalTo("ABANDONADO"));
    }

    @Test
    void criterio1SuCazadorHeredaSuObjetivoYSuMision() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(saliente);
        Response suya = carta(mesa, saliente);

        abandonar(mesa, saliente).then().statusCode(204);

        carta(mesa, cazador).then().statusCode(200)
                .body("aliasObjetivo", equalTo(suya.path("aliasObjetivo")))
                .body("mision", equalTo(suya.path("mision")));
    }

    @Test
    void criterio1ElCazadorQueHeredaNoSumaEliminacion() {
        Mesa mesa = preparar(4, false);
        UUID saliente = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(saliente);

        abandonar(mesa, saliente).then().statusCode(204);

        carta(mesa, cazador).then().statusCode(200).body("eliminaciones", equalTo(0));
        List<String> tipos = tiposFeed(mesa, token(mesa, cazador));
        assertEquals(List.of("ABANDONO"), tipos);
    }

    // Criterio 2: el máster puede expulsar a un jugador.

    @Test
    void criterio2SoloElMasterPuedeExpulsar() {
        Mesa mesa = preparar(4, false);
        UUID jugador = mesa.inscritos().getFirst();
        UUID otro = mesa.inscritos().get(1);

        expulsar(mesa, token(mesa, jugador), otro).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));
        expulsar(mesa, mesa.master().token(), otro).then().statusCode(204);
    }

    @Test
    void criterio2ElExpulsadoQuedaComoExpulsadoALaVistaDeTodos() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID eliminado = objetivo(cazador);
        eliminar(mesa, cazador, eliminado);
        UUID expulsado = objetivo(cazador);

        expulsar(mesa, mesa.master().token(), expulsado).then().statusCode(204);

        // Lo ven el máster, un vivo y un eliminado, en la lista y en el feed.
        for (String lector : List.of(mesa.master().token(), token(mesa, cazador),
                token(mesa, eliminado))) {
            inscritos(mesa, lector).then().statusCode(200)
                    .body("find { it.id == '" + expulsado + "' }.estado", equalTo("EXPULSADO"));
            feed(mesa, lector).then().statusCode(200)
                    .body("[0].tipo", equalTo("EXPULSION"))
                    .body("[0].alias", equalTo(persona(mesa, expulsado).alias()));
        }
        given().port(puerto).auth().oauth2(token(mesa, expulsado))
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .body("find { it.id == '" + mesa.id() + "' }.miEstado", equalTo("EXPULSADO"));
    }

    @Test
    void criterio2SuCazadorHeredaIgualQueEnUnAbandono() {
        Mesa mesa = preparar(4, false);
        UUID expulsado = mesa.inscritos().getFirst();
        UUID cazador = cazadorDe(expulsado);
        Response suya = carta(mesa, expulsado);

        expulsar(mesa, mesa.master().token(), expulsado).then().statusCode(204);

        carta(mesa, cazador).then().statusCode(200)
                .body("aliasObjetivo", equalTo(suya.path("aliasObjetivo")))
                .body("mision", equalTo(suya.path("mision")))
                .body("eliminaciones", equalTo(0));
    }

    @Test
    void criterio2SusEliminacionesAnterioresSiguenContando() {
        Mesa mesa = preparar(4, false);
        UUID expulsado = mesa.inscritos().getFirst();
        UUID victima = objetivo(expulsado);
        eliminar(mesa, expulsado, victima);
        assertEquals(1, (int) carta(mesa, expulsado).path("eliminaciones"));

        expulsar(mesa, mesa.master().token(), expulsado).then().statusCode(204);

        assertEquals(1, jdbc.queryForObject("select eliminaciones from jugador_partida"
                + " where inscripcion_id = ?", Integer.class, expulsado));
        List<String> tipos = tiposFeed(mesa, mesa.master().token());
        assertEquals(List.of("EXPULSION", "ELIMINACION"), tipos);
        feed(mesa, mesa.master().token()).then()
                .body("[1].alias", equalTo(persona(mesa, victima).alias()));
    }

    @Test
    void criterio2SiEraLaVictimaDeUnaDisputaAbiertaLaPierde() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        String disputa = abrir(mesa, victima);
        carta(mesa, cazador).then().body("bloqueadoPorDisputa", equalTo(true));

        expulsar(mesa, mesa.master().token(), victima).then().statusCode(204);

        disputa(mesa, cazador, disputa).then().statusCode(200)
                .body("estado", equalTo("RESUELTA"))
                .body("razon", equalTo("CAZADOR"));
        carta(mesa, cazador).then().statusCode(200)
                .body("bloqueadoPorDisputa", equalTo(false))
                .body("eliminaciones", equalTo(1));
    }

    @Test
    void criterio2SiEraElCazadorDeUnaDisputaAbiertaLaPierde() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        String disputa = abrir(mesa, victima);

        expulsar(mesa, mesa.master().token(), cazador).then().statusCode(204);

        disputa(mesa, victima, disputa).then().statusCode(200)
                .body("estado", equalTo("RESUELTA"))
                .body("razon", equalTo("VICTIMA"));
        // La víctima gana: su eliminación se anula y vuelve a jugar con carta.
        carta(mesa, victima).then().statusCode(200).body("estado", equalTo("VIVO"));
        List<String> tipos = tiposFeed(mesa, token(mesa, victima));
        assertTrue(tipos.contains("ANULACION"));
    }

    private Response abandonar(Mesa mesa, UUID inscripcionId) {
        return given().port(puerto).auth().oauth2(token(mesa, inscripcionId))
                .post(PARTIDA + "/abandono", mesa.id());
    }

    private Response expulsar(Mesa mesa, String token, UUID inscripcionId) {
        return given().port(puerto).auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", inscripcionId.toString()))
                .post(PARTIDA + "/expulsiones", mesa.id());
    }

    private Response carta(Mesa mesa, UUID jugador) {
        return given().port(puerto).auth().oauth2(token(mesa, jugador))
                .get(PARTIDA + "/yo/carta", mesa.id());
    }

    private Response inscritos(Mesa mesa, String token) {
        return given().port(puerto).auth().oauth2(token).get(PARTIDA + "/inscritos", mesa.id());
    }

    private Response feed(Mesa mesa, String token) {
        return given().port(puerto).auth().oauth2(token).get(PARTIDA + "/feed", mesa.id());
    }

    private List<String> tiposFeed(Mesa mesa, String token) {
        return feed(mesa, token).then().statusCode(200).extract().path("tipo");
    }

    private Response disputa(Mesa mesa, UUID lector, String disputa) {
        return given().port(puerto).auth().oauth2(token(mesa, lector))
                .get(PARTIDA + "/disputas/" + disputa, mesa.id());
    }

    private String abrir(Mesa mesa, UUID victima) {
        return given().port(puerto).auth().oauth2(token(mesa, victima))
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", "No fue así."))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
    }

    private void eliminar(Mesa mesa, UUID cazador, UUID victima) {
        given().port(puerto).auth().oauth2(token(mesa, cazador)).contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, victima, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega) {
        Persona master = registrar();
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Aceptación 12a", "inicioEn",
                        inicio.toString(), "finEn", inicio.plus(Duration.ofDays(7)).toString(),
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
        given().port(puerto).auth().oauth2(master.token())
                .post(PARTIDA + "/arranque", id).then().statusCode(200);
        List<UUID> inscritos = new ArrayList<>();
        for (Persona jugador : jugadores) {
            inscritos.add(jdbc.queryForObject("select id from inscripcion"
                    + " where partida_id = ? and cuenta_id = ?", UUID.class, id, jugador.id()));
        }
        return new Mesa(id, master, jugadores, inscritos);
    }

    private Persona registrar() {
        String alias = "ac_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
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

    private UUID cazadorDe(UUID victima) {
        return jdbc.queryForObject("select inscripcion_id from jugador_partida"
                + " where objetivo_id = ? and estado = 'VIVO'", UUID.class, victima);
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Mesa(UUID id, Persona master, List<Persona> jugadores, List<UUID> inscritos) {
    }
}
