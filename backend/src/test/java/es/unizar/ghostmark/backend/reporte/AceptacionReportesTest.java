package es.unizar.ghostmark.backend.reporte;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

@DisplayName("PBI 12b - aceptación de los reportes")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AceptacionReportesTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";
    private static final String REPORTES = PARTIDA + "/reportes";
    private static final String CARTA = PARTIDA + "/yo/carta";
    private static final String CUENTA = "/api/v1/cuentas";

    @LocalServerPort
    int puerto;

    private Cuenta master;
    private String partidaId;
    private List<Jugador> jugadores;

    @BeforeEach
    void arrancarUnaPartidaConCuatroJugadores() {
        master = registrar();
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        var creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON)
                .body(Map.of("nombre", "Aceptación de reportes", "inicioEn", inicio.toString(),
                        "finEn", inicio.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201).extract();
        partidaId = creada.path("id");
        String codigo = creada.path("codigoInvitacion");
        jugadores = List.of(inscribir(codigo), inscribir(codigo), inscribir(codigo),
                inscribir(codigo));
        given().port(puerto).auth().oauth2(master.token())
                .post(PARTIDA + "/arranque", partidaId).then().statusCode(200);
    }

    @Test
    void criterio1ReportarMiMisionLlegaATareasDeMaster() {
        Cuenta autor = jugadores.getFirst().cuenta();
        String mision = carta(autor).extract().path("mision");
        comprobarPendientes(0);

        String texto = "La misión me resulta incómoda";
        String id = reportar(autor, Map.of("tipo", "MISION", "texto", texto));

        comprobarPendientes(1);
        reportesDelMaster().body("size()", equalTo(1))
                .body("[0].id", equalTo(id))
                .body("[0].tipo", equalTo("MISION"))
                .body("[0].aliasAutor", equalTo(autor.alias()))
                .body("[0].mision", equalTo(mision))
                .body("[0].texto", equalTo(texto))
                .body("[0].visto", equalTo(false));
        carta(autor).body("mision", equalTo(mision));

        given().port(puerto).auth().oauth2(master.token())
                .post(REPORTES + "/vistos", partidaId).then().statusCode(204);
        comprobarPendientes(0);
        reportesDelMaster().body("[0].visto", equalTo(true));
    }

    @Test
    void criterio1ReportarUnaConductaComoEliminadoLlegaATareasDeMaster() {
        Jugador reportado = jugadores.getFirst();
        String aliasObjetivo = carta(reportado.cuenta()).extract().path("aliasObjetivo");
        Cuenta autor = jugadores.stream().map(Jugador::cuenta)
                .filter(cuenta -> cuenta.alias().equals(aliasObjetivo))
                .findFirst().orElseThrow();
        eliminar(reportado.cuenta(), autor);
        carta(autor).body("estado", equalTo("ELIMINADO"));

        String texto = "Me presionó para enseñar el código";
        String id = reportar(autor, reporteDeConducta(reportado, texto));

        comprobarPendientes(1);
        reportesDelMaster().body("size()", equalTo(1))
                .body("[0].id", equalTo(id))
                .body("[0].tipo", equalTo("JUGADOR"))
                .body("[0].aliasAutor", equalTo(autor.alias()))
                .body("[0].aliasReportado", equalTo(reportado.cuenta().alias()))
                .body("[0].texto", equalTo(texto))
                .body("[0].visto", equalTo(false));
    }

    @Test
    void criterio1QuienAbandonoOFueExpulsadoTambienReportaUnaConducta() {
        // Quedan dos vivos: con uno solo, la partida se cerraría.
        Jugador abandona = jugadores.get(0);
        Jugador expulsado = jugadores.get(1);
        Jugador reportado = jugadores.get(2);
        given().port(puerto).auth().oauth2(abandona.cuenta().token())
                .post(PARTIDA + "/abandono", partidaId).then().statusCode(204);
        given().port(puerto).auth().oauth2(master.token()).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", expulsado.inscripcionId()))
                .post(PARTIDA + "/expulsiones", partidaId).then().statusCode(204);

        reportar(abandona.cuenta(), reporteDeConducta(reportado, "Por eso me fui"));
        reportar(expulsado.cuenta(), reporteDeConducta(reportado, "No fui yo"));

        comprobarPendientes(2);
        reportesDelMaster().body("size()", equalTo(2))
                .body("aliasAutor", containsInAnyOrder(abandona.cuenta().alias(),
                        expulsado.cuenta().alias()))
                .body("aliasReportado", everyItem(equalTo(reportado.cuenta().alias())));
    }

    @Test
    void criterio2BorrarLaCuentaConservaAmbosReportesSinIdentificarAlAutor() {
        Cuenta autor = jugadores.getFirst().cuenta();
        Jugador reportado = jugadores.get(1);
        final String mision = reportar(autor,
                Map.of("tipo", "MISION", "texto", "Revisar la misión"));
        final String conducta = reportar(autor,
                reporteDeConducta(reportado, "Revisar la conducta"));
        reportesDelMaster().body("size()", equalTo(2))
                .body("aliasAutor", everyItem(equalTo(autor.alias())));

        given().port(puerto).auth().oauth2(autor.token())
                .delete(CUENTA + "/yo").then().statusCode(204);

        comprobarPendientes(2);
        reportesDelMaster().body("size()", equalTo(2))
                .body("id", containsInAnyOrder(mision, conducta))
                .body("aliasAutor", everyItem(nullValue()))
                .body("find { it.tipo == 'MISION' }.texto", equalTo("Revisar la misión"))
                .body("find { it.tipo == 'JUGADOR' }.texto", equalTo("Revisar la conducta"))
                .body("find { it.tipo == 'JUGADOR' }.aliasReportado",
                        equalTo(reportado.cuenta().alias()))
                .body(not(containsString(autor.alias())))
                .body(not(containsString(autor.id())));
    }

    private Jugador inscribir(String codigo) {
        Cuenta cuenta = registrar();
        String id = given().port(puerto).auth().oauth2(cuenta.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", codigo, "aceptaNormas", true))
                .post("/api/v1/inscripciones").then().statusCode(201).extract().path("id");
        return new Jugador(cuenta, id);
    }

    private Cuenta registrar() {
        String alias = "a12b_" + UUID.randomUUID().toString().substring(0, 8);
        var alta = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post(CUENTA).then().statusCode(201).extract();
        return new Cuenta(alias, alta.path("tokenAcceso"), alta.path("cuenta.id"));
    }

    private ValidatableResponse carta(Cuenta cuenta) {
        return given().port(puerto).auth().oauth2(cuenta.token())
                .get(CARTA, partidaId).then().statusCode(200);
    }

    private void eliminar(Cuenta cazador, Cuenta objetivo) {
        String codigo = given().port(puerto).auth().oauth2(objetivo.token())
                .get(PARTIDA + "/yo/codigo", partidaId).then().statusCode(200)
                .extract().path("codigo");
        given().port(puerto).auth().oauth2(cazador.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", codigo, "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", partidaId).then().statusCode(200);
    }

    private String reportar(Cuenta autor, Map<String, String> peticion) {
        return given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(peticion).post(REPORTES, partidaId).then().statusCode(201)
                .extract().path("id");
    }

    private static Map<String, String> reporteDeConducta(Jugador reportado, String texto) {
        return Map.of("tipo", "JUGADOR", "inscripcionId", reportado.inscripcionId(),
                "texto", texto);
    }

    private ValidatableResponse reportesDelMaster() {
        return given().port(puerto).auth().oauth2(master.token())
                .get(REPORTES, partidaId).then().statusCode(200);
    }

    private void comprobarPendientes(int pendientes) {
        given().port(puerto).auth().oauth2(master.token())
                .get(PARTIDA, partidaId).then().statusCode(200)
                .body("reportesSinVer", equalTo(pendientes));
    }

    private record Cuenta(String alias, String token, String id) {
    }

    private record Jugador(Cuenta cuenta, String inscripcionId) {
    }
}
