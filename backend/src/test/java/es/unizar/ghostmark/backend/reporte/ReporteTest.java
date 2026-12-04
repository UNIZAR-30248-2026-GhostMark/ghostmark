package es.unizar.ghostmark.backend.reporte;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReporteTest {

    private static final String REPORTES = "/api/v1/partidas/{id}/reportes";
    private static final String MIS_PARTIDAS = "/api/v1/cuentas/yo/partidas";
    private static final List<ReporteRecibido> RECIBIDOS = new CopyOnWriteArrayList<>();
    private static final Set<UUID> EN_TRANSACCION = ConcurrentHashMap.newKeySet();

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @TestConfiguration
    static class Escucha {

        @EventListener
        void alRecibir(ReporteRecibido recibido) {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                EN_TRANSACCION.add(recibido.reporteId());
            }
            RECIBIDOS.add(recibido);
        }
    }

    @Test
    void guardaAmbosTiposYActualizaSoloElContadorDelMaster() {
        PartidaPrueba partida = crearPartida(false);
        Jugador autor = inscribir(partida);
        Jugador destino = inscribir(partida);
        inscribir(partida);
        arrancar(partida);
        UUID mision = jdbc.queryForObject(
                "select mision_id from jugador_partida where inscripcion_id = ?",
                UUID.class, autor.id());
        Integer eventos = jdbc.queryForObject("select count(*) from evento where partida_id = ?",
                Integer.class, UUID.fromString(partida.id()));

        String reporteMision = given().port(puerto).auth().oauth2(autor.token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "MISION", "texto", "  No encaja en la partida  "))
                .post(REPORTES, partida.id()).then().statusCode(201)
                .body("tipo", equalTo("MISION")).body("aliasAutor", equalTo(autor.alias()))
                .body("texto", equalTo("No encaja en la partida"))
                .body("aliasReportado", nullValue()).body("origenMision", equalTo("BIBLIOTECA"))
                .body("mision", equalTo(jdbc.queryForObject("select texto from mision where id = ?",
                        String.class, mision)))
                .body("visto", equalTo(false)).extract().path("id");
        String reporteJugador = given().port(puerto).auth().oauth2(autor.token())
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "JUGADOR", "texto", "Conducta", "inscripcionId", destino.id()))
                .post(REPORTES, partida.id()).then().statusCode(201)
                .body("tipo", equalTo("JUGADOR")).body("aliasReportado", equalTo(destino.alias()))
                .body("mision", nullValue()).body("origenMision", nullValue())
                .extract().path("id");

        assertEquals(mision, jdbc.queryForObject(
                "select mision_id from reporte where id = ?", UUID.class,
                UUID.fromString(reporteMision)));
        assertEquals(mision, jdbc.queryForObject(
                "select mision_id from jugador_partida where inscripcion_id = ?",
                UUID.class, autor.id()));
        assertEquals(eventos, jdbc.queryForObject(
                "select count(*) from evento where partida_id = ?",
                Integer.class, UUID.fromString(partida.id())));

        given().port(puerto).auth().oauth2(partida.master())
                .get(REPORTES, partida.id()).then().statusCode(200)
                .body("id", contains(reporteJugador, reporteMision))
                .body("visto", contains(false, false));
        comprobarContador(partida, partida.master(), 2);
        comprobarContador(partida, autor.token(), 0);

        given().port(puerto).auth().oauth2(partida.master())
                .post(REPORTES + "/vistos", partida.id()).then().statusCode(204);
        comprobarContador(partida, partida.master(), 0);
        given().port(puerto).auth().oauth2(partida.master())
                .get(REPORTES, partida.id()).then().statusCode(200)
                .body("visto", contains(true, true));
        given().port(puerto).auth().oauth2(partida.master())
                .post(REPORTES + "/vistos", partida.id()).then().statusCode(204);
        comprobarContador(partida, partida.master(), 0);
    }

    @Test
    void aplicaLosPermisosYValidaElReporte() {
        PartidaPrueba partida = crearPartida(true);
        Jugador autor = inscribir(partida);
        inscribir(partida);
        String externo = registrar().token();
        Map<String, Object> mision = Map.of("tipo", "MISION", "texto", "Revisar");
        given().port(puerto).get(REPORTES, partida.id()).then().statusCode(401);
        comprobarError(partida, autor.token(), mision, 409, "PARTIDA_NO_EN_JUEGO");
        arrancar(partida);
        comprobarError(partida, externo, mision, 404, "NO_ENCONTRADA");
        given().port(puerto).auth().oauth2(externo)
                .get(REPORTES, partida.id()).then().statusCode(404)
                .body("codigo", equalTo("NO_ENCONTRADA"));
        given().port(puerto).auth().oauth2(autor.token())
                .get(REPORTES, partida.id()).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));
        given().port(puerto).auth().oauth2(autor.token())
                .post(REPORTES + "/vistos", partida.id()).then().statusCode(403)
                .body("codigo", equalTo("NO_ES_MASTER"));

        UUID idMaster = jdbc.queryForObject("""
                select i.id from inscripcion i join partida p on p.id = i.partida_id
                where i.partida_id = ? and i.cuenta_id = p.master_id
                """, UUID.class, UUID.fromString(partida.id()));
        comprobarError(partida, autor.token(), reporteA(idMaster), 409, "ES_MASTER");
        comprobarError(partida, autor.token(), reporteA(autor.id()), 400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), reporteA(UUID.randomUUID()),
                400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), Map.of("tipo", "JUGADOR", "texto", "Conducta"),
                400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), Map.of("tipo", "OTRO", "texto", "Revisar"),
                400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), Map.of("tipo", "MISION", "texto", "   "),
                400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), Map.of("tipo", "MISION", "texto", "a".repeat(281)),
                400, "DATOS_NO_VALIDOS");
        comprobarContador(partida, partida.master(), 0);
    }

    @Test
    void cadaReporteGuardadoPublicaUnEventoYUnoRechazadoNinguno() {
        PartidaPrueba partida = crearPartida(false);
        Jugador autor = inscribir(partida);
        Jugador destino = inscribir(partida);
        inscribir(partida);
        arrancar(partida);
        RECIBIDOS.clear();

        comprobarError(partida, autor.token(), reporteA(autor.id()), 400, "DATOS_NO_VALIDOS");
        comprobarError(partida, autor.token(), Map.of("tipo", "MISION", "texto", " "), 400,
                "DATOS_NO_VALIDOS");
        assertEquals(0, RECIBIDOS.size());

        List<UUID> esperados = new ArrayList<>();
        for (Map<String, Object> cuerpo : List.of(reporteA(destino.id()),
                Map.<String, Object>of("tipo", "MISION", "texto", "Revisar"))) {
            esperados.add(UUID.fromString(given().port(puerto).auth().oauth2(autor.token())
                    .contentType(ContentType.JSON).body(cuerpo).post(REPORTES, partida.id())
                    .then().statusCode(201).extract().path("id")));
        }
        assertEquals(esperados, RECIBIDOS.stream().map(ReporteRecibido::reporteId).toList());
        for (ReporteRecibido recibido : RECIBIDOS) {
            assertEquals(UUID.fromString(partida.id()), recibido.partidaId());
            assertTrue(EN_TRANSACCION.contains(recibido.reporteId()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"ELIMINADO", "ABANDONADO", "EXPULSADO"})
    void unJugadorQueYaNoCazaPuedeReportarConducta(String estado) {
        PartidaPrueba partida = crearPartida(false);
        Jugador autor = inscribir(partida);
        Jugador destino = inscribir(partida);
        inscribir(partida);
        arrancar(partida);
        jdbc.update("""
                update jugador_partida
                set estado = ?, objetivo_id = null, mision_id = null,
                    eliminado_en = case when ? = 'ELIMINADO' then now() end,
                    salida_en = case when ? <> 'ELIMINADO' then now() end
                where inscripcion_id = ?
                """, estado, estado, estado, autor.id());

        comprobarError(partida, partida.master(), reporteA(destino.id()), 404, "NO_ENCONTRADA");
        comprobarError(partida, autor.token(), Map.of("tipo", "MISION", "texto", "Revisar"),
                409, "SIN_MISION");
        given().port(puerto).auth().oauth2(autor.token()).contentType(ContentType.JSON)
                .body(reporteA(destino.id())).post(REPORTES, partida.id()).then().statusCode(201);
    }

    private void comprobarContador(PartidaPrueba partida, String token, int esperados) {
        given().port(puerto).auth().oauth2(token)
                .get("/api/v1/partidas/{id}", partida.id()).then().statusCode(200)
                .body("reportesSinVer", equalTo(esperados));
        given().port(puerto).auth().oauth2(token)
                .get(MIS_PARTIDAS).then().statusCode(200)
                .body("find { it.id == '" + partida.id() + "' }.reportesSinVer",
                        equalTo(esperados));
    }

    private void comprobarError(PartidaPrueba partida, String token, Map<String, Object> cuerpo,
            int estado, String codigo) {
        given().port(puerto).auth().oauth2(token).contentType(ContentType.JSON)
                .body(cuerpo).post(REPORTES, partida.id()).then().statusCode(estado)
                .body("codigo", equalTo(codigo));
    }

    private static Map<String, Object> reporteA(UUID id) {
        return Map.of("tipo", "JUGADOR", "texto", "Conducta", "inscripcionId", id);
    }

    private PartidaPrueba crearPartida(boolean masterJuega) {
        String master = registrar().token();
        Instant inicio = Instant.now().plus(1, ChronoUnit.DAYS);
        var respuesta = given().port(puerto).auth().oauth2(master).contentType(ContentType.JSON)
                .body(Map.of("nombre", "Partida de reportes", "inicioEn", inicio.toString(),
                        "finEn", inicio.plus(7, ChronoUnit.DAYS).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", false, "masterJuega", masterJuega))
                .post("/api/v1/partidas").then().statusCode(201).extract();
        return new PartidaPrueba(respuesta.path("id"), respuesta.path("codigoInvitacion"), master);
    }

    private Jugador inscribir(PartidaPrueba partida) {
        Credenciales cuenta = registrar();
        String id = given().port(puerto).auth().oauth2(cuenta.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", partida.codigo(), "aceptaNormas", true))
                .post("/api/v1/inscripciones").then().statusCode(201).extract().path("id");
        return new Jugador(UUID.fromString(id), cuenta.alias(), cuenta.token());
    }

    private void arrancar(PartidaPrueba partida) {
        given().port(puerto).auth().oauth2(partida.master())
                .post("/api/v1/partidas/{id}/arranque", partida.id()).then().statusCode(200);
    }

    private Credenciales registrar() {
        String alias = "rep_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String token = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().path("tokenAcceso");
        return new Credenciales(alias, token);
    }

    private record PartidaPrueba(String id, String codigo, String master) {
    }

    private record Credenciales(String alias, String token) {
    }

    private record Jugador(UUID id, String alias, String token) {
    }
}
