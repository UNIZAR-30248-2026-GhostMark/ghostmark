package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PBI 16 - aceptación de las entradas tardías")
class AceptacionEntradaTardiaTest {

    private static final String RUTA_PARTIDA = "/api/v1/partidas/{id}";
    private static final String RUTA_MISIONES_IA = RUTA_PARTIDA + "/misiones-ia";
    private static final String MIS_PARTIDAS = "/api/v1/cuentas/yo/partidas";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void criterio1ConPermisoElJugadorEntraDirectamenteEnJuego() {
        Mesa mesa = preparar(true, "BIBLIOTECA");
        arrancar(mesa);
        Persona nuevo = registrar();

        invitacion(nuevo, mesa).then().statusCode(200).body("estado", equalTo("EN_JUEGO"))
                .body("admiteEntrada", equalTo(true));

        inscribir(nuevo, mesa).then().statusCode(201)
                .body("partidaId", equalTo(mesa.id().toString()));

        peticion(nuevo).get(MIS_PARTIDAS).then().statusCode(200).body("", hasSize(1))
                .body("[0].id", equalTo(mesa.id().toString()))
                .body("[0].estado", equalTo("EN_JUEGO"))
                .body("[0].soyJugador", equalTo(true))
                .body("[0].miEstado", equalTo("VIVO"));
        carta(nuevo, mesa).then().body("estado", equalTo("VIVO"));
        inscritos(mesa).then().statusCode(200).body("", hasSize(4))
                .body("alias", hasItem(nuevo.alias()));
    }

    @Test
    void criterio1SinPermisoElJugadorNoQuedaInscrito() {
        Mesa mesa = preparar(false, "BIBLIOTECA");
        arrancar(mesa);
        Persona nuevo = registrar();

        invitacion(nuevo, mesa).then().statusCode(200).body("estado", equalTo("EN_JUEGO"))
                .body("admiteEntrada", equalTo(false));

        inscribir(nuevo, mesa).then().statusCode(409).body("codigo", equalTo("PARTIDA_NO_ABIERTA"));

        peticion(nuevo).get(MIS_PARTIDAS).then().statusCode(200).body("", hasSize(0));
        inscritos(mesa).then().statusCode(200).body("", hasSize(3));
    }

    @Test
    void criterio2LaInsercionConservaUnSoloCicloYCambiaElObjetivoDelCazador() {
        Mesa mesa = preparar(true, "BIBLIOTECA");
        arrancar(mesa);
        Map<String, String> antes = objetivos(mesa, mesa.jugadores());
        Persona nuevo = registrar();

        inscribir(nuevo, mesa).then().statusCode(201);

        List<Persona> jugadores = new ArrayList<>(mesa.jugadores());
        jugadores.add(nuevo);
        Map<String, String> despues = objetivos(mesa, jugadores);
        List<String> cazadores = antes.keySet().stream()
                .filter(alias -> nuevo.alias().equals(despues.get(alias))).toList();
        assertEquals(1, cazadores.size());
        String cazador = cazadores.getFirst();

        // El sorteo puede elegir a cualquiera de los cazadores originales
        Map<String, String> esperado = new HashMap<>(antes);
        esperado.put(cazador, nuevo.alias());
        esperado.put(nuevo.alias(), antes.get(cazador));
        assertEquals(esperado, despues);
        comprobarCicloUnico(despues, nuevo.alias());
    }

    @Test
    void criterio2LaPosicionDelRecienLlegadoSeSorteaEntreLosCazadores() {
        // Con 3 cazadores posibles, que salga siempre el mismo en 12 partidas: 3 · (1/3)^12.
        Set<Integer> elegidos = new HashSet<>();
        for (int vez = 0; vez < 12; vez++) {
            Mesa mesa = preparar(true, "BIBLIOTECA");
            arrancar(mesa);
            Persona nuevo = registrar();

            inscribir(nuevo, mesa).then().statusCode(201);

            Map<String, String> despues = objetivos(mesa, mesa.jugadores());
            for (int i = 0; i < mesa.jugadores().size(); i++) {
                if (nuevo.alias().equals(despues.get(mesa.jugadores().get(i).alias()))) {
                    elegidos.add(i);
                }
            }
        }
        assertTrue(elegidos.size() > 1, "Siempre persigue al recién llegado el mismo jugador");
    }

    @Test
    void criterio3InclusoConIaElRecienLlegadoRecibeUnaMisionDeBibliotecaSinRevision() {
        Mesa mesa = preparar(true, "IA");
        String propuesta = peticion(mesa.master()).body(Map.of("contexto", "Campus"))
                .post(RUTA_MISIONES_IA + "/tandas", mesa.id()).then().statusCode(201)
                .extract().path("misiones[0].id");
        peticion(mesa.master()).body(Map.of("estado", "APROBADA"))
                .patch(RUTA_MISIONES_IA + "/{mision}", mesa.id(), propuesta)
                .then().statusCode(200).body("estado", equalTo("APROBADA"));
        arrancar(mesa);
        Persona nuevo = registrar();

        String id = inscribir(nuevo, mesa).then().statusCode(201).extract().path("id");

        Map<String, Object> mision = jdbc.queryForMap("select m.texto, m.activa, m.partida_id,"
                + " m.estado, m.revisada_en from jugador_partida j"
                + " join mision m on m.id = j.mision_id"
                + " where j.partida_id = ? and j.inscripcion_id = ?",
                mesa.id(), UUID.fromString(id));
        assertEquals(true, mision.get("activa"));
        assertNull(mision.get("partida_id"));
        assertNull(mision.get("estado"));
        assertNull(mision.get("revisada_en"));
        carta(nuevo, mesa).then().body("estado", equalTo("VIVO"))
                .body("mision", equalTo(mision.get("texto")));
    }

    private Map<String, String> objetivos(Mesa mesa, List<Persona> jugadores) {
        return jugadores.stream().collect(Collectors.toMap(Persona::alias,
                jugador -> carta(jugador, mesa).path("aliasObjetivo")));
    }

    private void comprobarCicloUnico(Map<String, String> objetivos, String inicial) {
        assertEquals(objetivos.keySet(), new HashSet<>(objetivos.values()));
        Set<String> visitados = new HashSet<>();
        String actual = inicial;
        for (int i = 0; i < objetivos.size(); i++) {
            assertTrue(visitados.add(actual), "La cadena vuelve a un alias antes de recorrerlos");
            actual = objetivos.get(actual);
        }
        assertEquals(inicial, actual);
    }

    private Mesa preparar(boolean entradasTardias, String tipoMisiones) {
        Persona master = registrar();
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        Response partida = peticion(master).body(Map.of("nombre", "Aceptación PBI 16",
                "inicioEn", inicio.toString(), "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                "tipoMisiones", tipoMisiones, "plazoDisputaHoras", 6,
                "entradasTardias", entradasTardias, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        Mesa mesa = new Mesa(UUID.fromString(partida.path("id")), partida.path("codigoInvitacion"),
                master, new ArrayList<>());
        for (int i = 0; i < 3; i++) {
            Persona jugador = registrar();
            inscribir(jugador, mesa).then().statusCode(201);
            mesa.jugadores().add(jugador);
        }
        return mesa;
    }

    private void arrancar(Mesa mesa) {
        peticion(mesa.master()).post(RUTA_PARTIDA + "/arranque", mesa.id()).then().statusCode(200)
                .body("estado", equalTo("EN_JUEGO"));
    }

    private Response invitacion(Persona jugador, Mesa mesa) {
        return peticion(jugador).get("/api/v1/partidas/codigo/{codigo}", mesa.codigo());
    }

    private Response inscribir(Persona jugador, Mesa mesa) {
        return peticion(jugador).body(Map.of("codigo", mesa.codigo(), "aceptaNormas", true))
                .post("/api/v1/inscripciones");
    }

    private Response inscritos(Mesa mesa) {
        return peticion(mesa.master()).get(RUTA_PARTIDA + "/inscritos", mesa.id());
    }

    private Response carta(Persona jugador, Mesa mesa) {
        return peticion(jugador).get(RUTA_PARTIDA + "/yo/carta", mesa.id()).then()
                .statusCode(200).extract().response();
    }

    private RequestSpecification peticion(Persona persona) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON);
    }

    private Persona registrar() {
        String alias = "at_" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        String token = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().path("tokenAcceso");
        return new Persona(alias, token);
    }

    private record Persona(String alias, String token) {
    }

    private record Mesa(UUID id, String codigo, Persona master, List<Persona> jugadores) {
    }
}
