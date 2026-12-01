package es.unizar.ghostmark.backend.disputa;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

@DisplayName("PBI 13b - aceptación de las disputas marcadas en Inicio")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AceptacionDisputasInicioTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";
    private static final String DISPUTAS = PARTIDA + "/disputas";

    @LocalServerPort
    int puerto;

    @Test
    void disputaAbiertaSeReflejaEnLaCartaYEnLaListaHastaResolverla() {
        Mesa mesa = arrancarPartida(false, 3);
        Persona cazador = mesa.jugadores().getFirst();
        Persona victima = objetivo(mesa, cazador);
        Persona ajeno = mesa.jugadores().stream()
                .filter(jugador -> !jugador.equals(cazador) && !jugador.equals(victima))
                .findFirst().orElseThrow();

        String codigo = given().port(puerto).auth().oauth2(victima.token())
                .get(PARTIDA + "/yo/codigo", mesa.id()).then().statusCode(200)
                .extract().path("codigo");
        given().port(puerto).auth().oauth2(cazador.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", codigo, "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
        comprobarIndicadores(mesa, cazador, false, 0);
        comprobarIndicadores(mesa, victima, false, 0);

        String disputa = abrirDisputa(mesa, victima, "ELIMINACION");
        comprobarIndicadores(mesa, cazador, true, 0);
        comprobarIndicadores(mesa, victima, true, 0);
        comprobarIndicadores(mesa, ajeno, false, 0);

        resolver(mesa, mesa.master(), disputa, "CAZADOR");
        comprobarIndicadores(mesa, cazador, false, 0);
        comprobarIndicadores(mesa, victima, false, 0);
    }

    @Test
    void soloElArbitroSorteadoVeLaDisputaPendienteEnAmbasVistas() {
        Mesa mesa = arrancarPartida(true, 4);
        Persona victima = objetivo(mesa, mesa.master());
        String disputa = abrirDisputa(mesa, mesa.master(), "NEGATIVA");

        List<Persona> arbitros = mesa.jugadores().stream()
                .filter(jugador -> !jugador.equals(mesa.master()) && !jugador.equals(victima))
                .filter(jugador -> esArbitro(mesa, jugador, disputa))
                .toList();
        assertEquals(1, arbitros.size());
        Persona arbitro = arbitros.getFirst();
        Persona ajeno = mesa.jugadores().stream()
                .filter(jugador -> !jugador.equals(mesa.master()) && !jugador.equals(victima))
                .filter(jugador -> !jugador.equals(arbitro))
                .findFirst().orElseThrow();

        comprobarIndicadores(mesa, arbitro, false, 1);
        comprobarIndicadores(mesa, mesa.master(), true, 0);
        comprobarIndicadores(mesa, victima, true, 0);
        comprobarIndicadores(mesa, ajeno, false, 0);

        resolver(mesa, arbitro, disputa, "VICTIMA");
        comprobarIndicadores(mesa, arbitro, false, 0);
    }

    private Persona objetivo(Mesa mesa, Persona cazador) {
        String alias = carta(mesa, cazador).extract().path("aliasObjetivo");
        return mesa.jugadores().stream().filter(jugador -> jugador.alias().equals(alias))
                .findFirst().orElseThrow();
    }

    private String abrirDisputa(Mesa mesa, Persona autor, String tipo) {
        return given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", tipo, "texto", "Solicito que se revise lo ocurrido"))
                .post(DISPUTAS, mesa.id()).then().statusCode(201)
                .body("estado", equalTo("ABIERTA")).extract().path("id");
    }

    private boolean esArbitro(Mesa mesa, Persona persona, String disputa) {
        Response respuesta = given().port(puerto).auth().oauth2(persona.token())
                .get(DISPUTAS + "/{disputa}", mesa.id(), disputa);
        return respuesta.statusCode() == 200 && Boolean.TRUE.equals(respuesta.path("soyArbitro"));
    }

    private void resolver(Mesa mesa, Persona arbitro, String disputa, String razon) {
        given().port(puerto).auth().oauth2(arbitro.token()).contentType(ContentType.JSON)
                .body(Map.of("razon", razon))
                .post(DISPUTAS + "/{disputa}/decision", mesa.id(), disputa).then().statusCode(200)
                .body("estado", equalTo("RESUELTA"));
    }

    private ValidatableResponse carta(Mesa mesa, Persona persona) {
        return given().port(puerto).auth().oauth2(persona.token())
                .get(PARTIDA + "/yo/carta", mesa.id()).then().statusCode(200);
    }

    private void comprobarIndicadores(Mesa mesa, Persona persona, boolean abierta, int arbitrar) {
        given().port(puerto).auth().oauth2(persona.token())
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .rootPath("find { it.id == '" + mesa.id() + "' }")
                .body("disputaAbierta", equalTo(abierta))
                .body("disputasPorArbitrar", equalTo(arbitrar));
        carta(mesa, persona).body("disputaAbierta", equalTo(abierta))
                .body("disputasPorArbitrar", equalTo(arbitrar));
    }

    private Mesa arrancarPartida(boolean masterJuega, int numJugadores) {
        Persona master = registrar();
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        var creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON)
                .body(Map.of("nombre", "Disputas en Inicio", "inicioEn", inicio.toString(),
                        "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", masterJuega))
                .post("/api/v1/partidas").then().statusCode(201).extract();
        String id = creada.path("id");
        String codigo = creada.path("codigoInvitacion");
        List<Persona> jugadores = new ArrayList<>();
        if (masterJuega) {
            jugadores.add(master);
        }
        while (jugadores.size() < numJugadores) {
            Persona jugador = registrar();
            given().port(puerto).auth().oauth2(jugador.token()).contentType(ContentType.JSON)
                    .body(Map.of("codigo", codigo, "aceptaNormas", true))
                    .post("/api/v1/inscripciones").then().statusCode(201);
            jugadores.add(jugador);
        }
        given().port(puerto).auth().oauth2(master.token())
                .post(PARTIDA + "/arranque", id).then().statusCode(200);
        return new Mesa(id, master, jugadores);
    }

    private Persona registrar() {
        String alias = "a13b_" + UUID.randomUUID().toString().substring(0, 8);
        String token = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().path("tokenAcceso");
        return new Persona(alias, token);
    }

    private record Mesa(String id, Persona master, List<Persona> jugadores) {
    }

    private record Persona(String alias, String token) {
    }
}
