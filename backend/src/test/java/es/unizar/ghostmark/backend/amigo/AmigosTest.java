package es.unizar.ghostmark.backend.amigo;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AmigosTest {

    private static final String AMIGOS = "/api/v1/cuentas/yo/amigos";
    private static final String BANDEJA = "/api/v1/cuentas/yo/invitaciones";
    private static final String INVITAR = "/api/v1/partidas/{id}/invitaciones";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void seAnadenYSeQuitanAmigosPorSuAlias() {
        Persona ana = registrar("zz");
        Persona pablo = registrar("bb");
        Persona lucia = registrar("aa");

        anadir(ana, pablo.alias().toUpperCase()).then().statusCode(201)
                .body("alias", equalTo(pablo.alias()));
        anadir(ana, lucia.alias()).then().statusCode(201);
        given().port(puerto).auth().oauth2(ana.token()).get(AMIGOS).then().statusCode(200)
                .body("alias", equalTo(List.of(lucia.alias(), pablo.alias())));
        given().port(puerto).auth().oauth2(pablo.token()).get(AMIGOS).then().statusCode(200)
                .body("", hasSize(0));

        anadir(ana, pablo.alias()).then().statusCode(409).body("codigo", equalTo("YA_ES_AMIGO"));
        anadir(ana, ana.alias()).then().statusCode(400)
                .body("codigo", equalTo("DATOS_NO_VALIDOS"));
        anadir(ana, "nadie_" + UUID.randomUUID().toString().substring(0, 8)).then()
                .statusCode(404).body("codigo", equalTo("NO_ENCONTRADA"));
        for (String malo : List.of("", "ab", "con espacio", "x".repeat(21))) {
            anadir(ana, malo).then().statusCode(400).body("codigo", equalTo("DATOS_NO_VALIDOS"));
        }

        for (int vez = 0; vez < 2; vez++) {
            given().port(puerto).auth().oauth2(ana.token())
                    .delete(AMIGOS + "/{alias}", pablo.alias().toUpperCase())
                    .then().statusCode(204);
        }
        given().port(puerto).auth().oauth2(ana.token()).get(AMIGOS).then().statusCode(200)
                .body("alias", equalTo(List.of(lucia.alias())));
        given().port(puerto).get(AMIGOS).then().statusCode(401);
        given().port(puerto).get(BANDEJA).then().statusCode(401);
    }

    @Test
    void elMasterInvitaASusAmigosYLaInvitacionLesLlegaALaBandeja() {
        Persona master = registrar("ma");
        Persona amiga = registrar("am");
        Persona amigo = registrar("ag");
        Persona inscrita = registrar("in");
        Persona jugador = registrar("ju");
        Persona ajeno = registrar("aj");
        for (Persona persona : List.of(amiga, amigo, inscrita)) {
            anadir(master, persona.alias()).then().statusCode(201);
        }
        Partida partida = crear(master, "Killer Amigos");
        unirse(jugador, partida).then().statusCode(201);
        unirse(inscrita, partida).then().statusCode(201);

        invitar(jugador, partida, List.of(amiga.alias())).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));
        invitar(ajeno, partida, List.of(amiga.alias())).then().statusCode(404);
        given().port(puerto).auth().oauth2(master.token()).contentType(ContentType.JSON)
                .body(Map.of("aliases", List.of(amiga.alias())))
                .post(INVITAR, UUID.randomUUID()).then().statusCode(404);
        for (List<String> mala : List.of(List.<String>of(), List.of(amiga.alias(),
                amiga.alias().toUpperCase()), List.of("x"))) {
            invitar(master, partida, mala).then().statusCode(400)
                    .body("codigo", equalTo("DATOS_NO_VALIDOS"));
        }
        invitar(master, partida, List.of(amiga.alias(), jugador.alias())).then().statusCode(400)
                .body("codigo", equalTo("NO_ES_AMIGO"));
        assertEquals(0, invitaciones(partida));

        invitar(master, partida, List.of(amiga.alias(), amigo.alias(), inscrita.alias()))
                .then().statusCode(204);
        invitar(master, partida, List.of(amiga.alias())).then().statusCode(204);
        assertEquals(2, invitaciones(partida));
        bandeja(inscrita).then().statusCode(200).body("", hasSize(0));

        Partida otra = crear(master, "Killer Segunda");
        invitar(master, otra, List.of(amiga.alias())).then().statusCode(204);
        bandeja(amiga).then().statusCode(200)
                .body("nombre", equalTo(List.of("Killer Segunda", "Killer Amigos")))
                .body("[1].aliasInvitante", equalTo(master.alias()))
                .body("[1].codigoInvitacion", equalTo(partida.codigo()))
                .body("[1].inicioEn", equalTo(partida.inicio().toString()))
                .body("[1].finEn", equalTo(partida.inicio().plus(Duration.ofDays(7)).toString()))
                .body("[1].numInscritos", equalTo(2));

        unirse(amiga, partida).then().statusCode(201);
        bandeja(amiga).then().statusCode(200).body("nombre", equalTo(List.of("Killer Segunda")));
        assertEquals(1, invitaciones(partida));

        given().port(puerto).auth().oauth2(master.token())
                .post("/api/v1/partidas/{id}/arranque", partida.id()).then().statusCode(200);
        bandeja(amigo).then().statusCode(200).body("", hasSize(0));
        invitar(master, partida, List.of(amigo.alias())).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_ABIERTA"));
    }

    @Test
    void borrarLaCuentaBorraSusAmistadesYSusInvitaciones() {
        Persona master = registrar("mb");
        Persona invitada = registrar("ib");
        Persona otra = registrar("ob");
        anadir(master, invitada.alias()).then().statusCode(201);
        anadir(master, otra.alias()).then().statusCode(201);
        anadir(invitada, master.alias()).then().statusCode(201);
        Partida partida = crear(master, "Killer Borrado");
        invitar(master, partida, List.of(invitada.alias(), otra.alias())).then()
                .statusCode(204);

        borrar(invitada);
        assertEquals(0, jdbc.queryForObject("select count(*) from amistad"
                + " where cuenta_id = ? or amigo_id = ?", Integer.class, invitada.id(),
                invitada.id()));
        assertEquals(0, jdbc.queryForObject("select count(*) from invitacion"
                + " where invitada_id = ?", Integer.class, invitada.id()));
        given().port(puerto).auth().oauth2(master.token()).get(AMIGOS).then().statusCode(200)
                .body("alias", equalTo(List.of(otra.alias())));

        jdbc.update("update invitacion set invitante_id = null where partida_id = ?",
                partida.id());
        bandeja(otra).then().statusCode(200).body("[0].aliasInvitante", nullValue());
        jdbc.update("update invitacion set invitante_id = ? where partida_id = ?",
                master.id(), partida.id());

        borrar(master);
        assertEquals(0, jdbc.queryForObject("select count(*) from amistad"
                + " where cuenta_id = ? or amigo_id = ?", Integer.class, master.id(),
                master.id()));
        assertEquals(1, jdbc.queryForObject("select count(*) from invitacion"
                + " where partida_id = ? and invitante_id is null", Integer.class, partida.id()));
        bandeja(otra).then().statusCode(200).body("", hasSize(0));
    }

    private int invitaciones(Partida partida) {
        return jdbc.queryForObject("select count(*) from invitacion where partida_id = ?",
                Integer.class, partida.id());
    }

    private Response anadir(Persona persona, String alias) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON)
                .body(Map.of("alias", alias)).post(AMIGOS);
    }

    private Response invitar(Persona persona, Partida partida, List<String> aliases) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON)
                .body(Map.of("aliases", aliases)).post(INVITAR, partida.id());
    }

    private Response bandeja(Persona persona) {
        return given().port(puerto).auth().oauth2(persona.token()).get(BANDEJA);
    }

    private Response unirse(Persona persona, Partida partida) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", partida.codigo(), "aceptaNormas", true))
                .post("/api/v1/inscripciones");
    }

    private void borrar(Persona persona) {
        given().port(puerto).auth().oauth2(persona.token()).delete("/api/v1/cuentas/yo")
                .then().statusCode(204);
    }

    private Partida crear(Persona master, String nombre) {
        Instant inicio = Instant.now().plus(Duration.ofDays(1)).truncatedTo(ChronoUnit.SECONDS);
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", nombre,
                        "inicioEn", inicio.toString(),
                        "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        return new Partida(UUID.fromString(creada.path("id")), creada.path("codigoInvitacion"),
                inicio);
    }

    private Persona registrar(String prefijo) {
        String alias = prefijo + "_" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 14);
        Response r = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().response();
        return new Persona(UUID.fromString(r.path("cuenta.id")), alias, r.path("tokenAcceso"));
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Partida(UUID id, String codigo, Instant inicio) {
    }
}
