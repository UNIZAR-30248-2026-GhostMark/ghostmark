package es.unizar.ghostmark.backend.amigo;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PBI 15 - aceptación de amigos e invitaciones directas")
class AceptacionAmigosTest {

    private static final String AMIGOS = "/api/v1/cuentas/yo/amigos";
    private static final String BANDEJA = "/api/v1/cuentas/yo/invitaciones";
    private static final String MIS_PARTIDAS = "/api/v1/cuentas/yo/partidas";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void criterio1LaListaEsUnaAgendaDeAliasParaInvitar() {
        Persona master = registrar();
        Persona amiga = registrar();
        Partida partida = crear(master);

        peticion(master).body(Map.of("alias", amiga.alias().toUpperCase(Locale.ROOT)))
                .post(AMIGOS).then().statusCode(201).body("alias", equalTo(amiga.alias()));
        peticion(master).get(AMIGOS).then().statusCode(200)
                .body("", equalTo(List.of(Map.of("alias", amiga.alias()))));
        peticion(amiga).get(AMIGOS).then().statusCode(200).body("", hasSize(0));
        peticion(amiga).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
        peticion(amiga).get(MIS_PARTIDAS).then().statusCode(200).body("", hasSize(0));

        peticion(master).delete(AMIGOS + "/{alias}", amiga.alias()).then().statusCode(204);
        peticion(master).get(AMIGOS).then().statusCode(200).body("", hasSize(0));
        invitar(master, partida, amiga).then().statusCode(400)
                .body("codigo", equalTo("NO_ES_AMIGO"));
        peticion(amiga).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
    }

    @Test
    void criterio2ElMasterInvitaYLaBandejaSeActualizaParaCadaInvitado() {
        Persona master = registrar();
        Persona primera = registrar();
        Persona segunda = registrar();
        Persona inscrito = registrar();
        Partida partida = crear(master);
        anadir(master, primera);
        anadir(master, segunda);
        anadir(inscrito, primera);
        inscribir(inscrito, partida.codigo(), true).then().statusCode(201);

        invitar(inscrito, partida, primera).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));
        peticion(primera).get(BANDEJA).then().statusCode(200).body("", hasSize(0));

        invitar(master, partida, primera, segunda).then().statusCode(204);

        String fin = partida.inicio().plus(Duration.ofDays(7)).toString();
        for (Persona invitada : List.of(primera, segunda)) {
            peticion(invitada).get(BANDEJA).then().statusCode(200).body("", hasSize(1))
                    .body("[0].nombre", equalTo(partida.nombre()))
                    .body("[0].aliasInvitante", equalTo(master.alias()))
                    .body("[0].codigoInvitacion", equalTo(partida.codigo()))
                    .body("[0].inicioEn", equalTo(partida.inicio().toString()))
                    .body("[0].finEn", equalTo(fin))
                    .body("[0].numInscritos", equalTo(1));
        }
        peticion(inscrito).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
    }

    @Test
    void criterio2PasadaLaHoraDeArranqueNoSeInvitaYLaInvitacionSaleDeLaBandeja() {
        Persona master = registrar();
        Persona invitada = registrar();
        Persona tarde = registrar();
        Partida partida = crear(master);
        anadir(master, invitada);
        anadir(master, tarde);
        invitar(master, partida, invitada).then().statusCode(204);
        peticion(invitada).get(BANDEJA).then().statusCode(200).body("", hasSize(1));

        // Sigue en inscripción, pero su hora de arranque ya ha pasado (R12-102)
        jdbc.update("update partida set inicio_en = ? where id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(1))), partida.id());

        peticion(invitada).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
        invitar(master, partida, tarde).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_ABIERTA"));
        peticion(tarde).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
    }

    @Test
    void criterio3AplazarConservaLaInvitacionYAceptarInscribeComoElQr() {
        Persona master = registrar();
        Persona invitada = registrar();
        Persona conQr = registrar();
        Partida partida = crear(master);
        anadir(master, invitada);
        invitar(master, partida, invitada).then().statusCode(204);

        Response primeraConsulta = peticion(invitada).get(BANDEJA).then().statusCode(200)
                .body("", hasSize(1)).extract().response();
        String id = primeraConsulta.path("[0].id");
        String codigo = primeraConsulta.path("[0].codigoInvitacion");

        // «Más tarde» no llama al servidor: al volver a la bandeja sigue la misma invitación
        peticion(invitada).get(BANDEJA).then().statusCode(200).body("id", equalTo(List.of(id)));
        peticion(invitada).get(MIS_PARTIDAS).then().statusCode(200).body("", hasSize(0));

        peticion(invitada).get("/api/v1/partidas/codigo/{codigo}", codigo).then().statusCode(200)
                .body("nombre", equalTo(partida.nombre()))
                .body("estado", equalTo("EN_INSCRIPCION"));
        inscribir(invitada, codigo, false).then().statusCode(400)
                .body("codigo", equalTo("NORMAS_NO_ACEPTADAS"));
        peticion(invitada).get(BANDEJA).then().statusCode(200).body("id", equalTo(List.of(id)));
        peticion(invitada).get(MIS_PARTIDAS).then().statusCode(200).body("", hasSize(0));

        inscribir(invitada, codigo, true).then().statusCode(201)
                .body("partidaId", equalTo(partida.id().toString()));
        inscribir(conQr, partida.codigo(), true).then().statusCode(201)
                .body("partidaId", equalTo(partida.id().toString()));
        peticion(invitada).get(MIS_PARTIDAS).then().statusCode(200)
                .body("id", equalTo(List.of(partida.id().toString())));
        peticion(master).get("/api/v1/partidas/{id}/inscritos", partida.id()).then()
                .statusCode(200).body("", hasSize(2))
                .body("alias", hasItems(invitada.alias(), conQr.alias()));
        peticion(invitada).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
    }

    @Test
    void criterio4BorrarLaCuentaLimpiaSusAmistadesYAnonimizaLasInvitacionesEnviadas() {
        Persona seBorra = registrar();
        Persona otra = registrar();
        anadir(otra, seBorra);
        anadir(seBorra, otra);
        Partida recibida = crear(otra);
        Partida enviada = crear(seBorra);
        invitar(otra, recibida, seBorra).then().statusCode(204);
        invitar(seBorra, enviada, otra).then().statusCode(204);
        UUID idRecibida = idInvitacion(seBorra);
        UUID idEnviada = idInvitacion(otra);

        peticion(seBorra).delete("/api/v1/cuentas/yo").then().statusCode(204);

        peticion(otra).get(AMIGOS).then().statusCode(200).body("", hasSize(0));
        assertEquals(0, jdbc.queryForObject("select count(*) from amistad"
                + " where cuenta_id = ? or amigo_id = ?",
                Integer.class, seBorra.id(), seBorra.id()));
        assertEquals(0, jdbc.queryForObject("select count(*) from invitacion where id = ?",
                Integer.class, idRecibida));

        // La invitación enviada conserva su fila sin identificar a quien invitó
        assertNull(jdbc.queryForObject("select invitante_id from invitacion where id = ?",
                UUID.class, idEnviada));
        peticion(otra).get(BANDEJA).then().statusCode(200).body("", hasSize(0));
    }

    private RequestSpecification peticion(Persona persona) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON);
    }

    private void anadir(Persona duenio, Persona amiga) {
        peticion(duenio).body(Map.of("alias", amiga.alias())).post(AMIGOS).then().statusCode(201);
    }

    private Response invitar(Persona quienInvita, Partida partida, Persona... invitadas) {
        List<String> aliases = Arrays.stream(invitadas).map(Persona::alias).toList();
        return peticion(quienInvita).body(Map.of("aliases", aliases))
                .post("/api/v1/partidas/{id}/invitaciones", partida.id());
    }

    private Response inscribir(Persona invitada, String codigo, boolean aceptaNormas) {
        return peticion(invitada).body(Map.of("codigo", codigo, "aceptaNormas", aceptaNormas))
                .post("/api/v1/inscripciones");
    }

    private UUID idInvitacion(Persona invitada) {
        String id = peticion(invitada).get(BANDEJA).then().statusCode(200)
                .body("", hasSize(1)).extract().path("[0].id");
        return UUID.fromString(id);
    }

    private Persona registrar() {
        String alias = "am_" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        Response respuesta = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().response();
        return new Persona(UUID.fromString(respuesta.path("cuenta.id")), alias,
                respuesta.path("tokenAcceso"));
    }

    private Partida crear(Persona master) {
        String nombre = "Amigos " + master.alias();
        Instant inicio = Instant.now().plus(Duration.ofDays(1)).truncatedTo(ChronoUnit.SECONDS);
        Response respuesta = peticion(master).body(Map.of("nombre", nombre,
                "inicioEn", inicio.toString(), "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                "entradasTardias", false, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201)
                .body("estado", equalTo("EN_INSCRIPCION")).extract().response();
        return new Partida(UUID.fromString(respuesta.path("id")), nombre,
                respuesta.path("codigoInvitacion"), inicio);
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Partida(UUID id, String nombre, String codigo, Instant inicio) {
    }
}
