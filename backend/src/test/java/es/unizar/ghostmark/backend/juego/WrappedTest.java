package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.Locale;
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
class WrappedTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TareaCierre tarea;

    @MockitoBean
    Clock reloj;

    private Instant inicio;

    @BeforeEach
    void fijarReloj() {
        inicio = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(30);
        fijar(inicio);
        when(reloj.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void alCerrarSeCalculaElWrappedYSeBorraLoIndividual() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID primera = objetivo(cazador);
        UUID segunda = objetivo(primera);
        UUID ultimo = objetivo(segunda);
        List<String> misiones = new ArrayList<>(List.of(textoMision(cazador),
                textoMision(primera), textoMision(segunda)));
        wrapped(mesa, mesa.master().token()).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_CERRADA"));

        fijar(inicio.plusSeconds(60));
        eliminar(mesa, cazador, primera);
        fijar(inicio.plusSeconds(80));
        eliminar(mesa, cazador, segunda);
        Instant cierre = inicio.plus(Duration.ofMinutes(12));
        fijar(cierre);
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/cierre", mesa.id()).then().statusCode(200)
                .body("resultado.tipo", equalTo("GANADOR"));

        String desde = String.format(Locale.ROOT, "%02d:00", inicio.plusSeconds(60)
                .atZone(HorarioLectivo.ZONA).getHour() / 2 * 2);
        wrapped(mesa, token(mesa, cazador)).then().statusCode(200)
                .body("nombre", equalTo("Wrapped"))
                .body("cerradaEn", equalTo(cierre.toString()))
                .body("resultado.aliasGanadores[0]", equalTo(persona(mesa, cazador).alias()))
                .body("masRapida.aliasCazador", equalTo(persona(mesa, cazador).alias()))
                .body("masRapida.aliasVictima", equalTo(persona(mesa, segunda).alias()))
                .body("masRapida.segundos", equalTo(20))
                .body("misionMasDificil.texto", equalTo(misiones.get(2)))
                .body("misionMasDificil.veces", equalTo(2))
                .body("datoCurioso.desde", equalTo(desde))
                .body("datoCurioso.porcentaje", equalTo(100))
                .body("numJugadores", equalTo(4))
                .body("podio.alias", equalTo(List.of(persona(mesa, cazador).alias(),
                        persona(mesa, ultimo).alias(), persona(mesa, segunda).alias())))
                .body("podio.puesto", equalTo(List.of(1, 2, 3)))
                .body("misCifras.puesto", equalTo(1))
                .body("misCifras.eliminaciones", equalTo(2))
                .body("misCifras.estadoFinal", equalTo("VIVO"))
                .body("misCifras.segundosVivo", equalTo(720))
                .body("misCifras.misiones", equalTo(misiones));
        wrapped(mesa, token(mesa, primera)).then().statusCode(200)
                .body("misCifras.puesto", equalTo(4))
                .body("misCifras.estadoFinal", equalTo("ELIMINADO"))
                .body("misCifras.segundosVivo", equalTo(60));
        wrapped(mesa, mesa.master().token()).then().statusCode(200)
                .body("misCifras", nullValue());
        wrapped(mesa, registrar().token()).then().statusCode(404);

        for (String tabla : List.of("evento", "jugador_partida", "disputa", "codigo_emitido",
                "zona_segura", "reporte")) {
            assertEquals(0, contar(tabla, mesa.id()), tabla);
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from franja_horario_inscripcion f"
                + " join inscripcion i on i.id = f.inscripcion_id where i.partida_id = ?",
                Integer.class, mesa.id()));
        assertEquals(1, contar("resumen_partida", mesa.id()));
        assertEquals(4, contar("wrapped_jugador", mesa.id()));
        assertEquals(4, contar("inscripcion", mesa.id()));
        given().port(puerto).auth().oauth2(token(mesa, cazador))
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .body("find { it.id == '" + mesa.id() + "' }.miEstado", equalTo("VIVO"))
                .body("find { it.id == '" + mesa.id() + "' }.resultado.tipo",
                        equalTo("GANADOR"));
        for (String ruta : List.of("/feed", "/inscritos")) {
            given().port(puerto).auth().oauth2(token(mesa, cazador)).get(PARTIDA + ruta, mesa.id())
                    .then().statusCode(409).body("codigo", equalTo("PARTIDA_NO_EN_JUEGO"));
        }
    }

    @Test
    void quienSeFueQuedaDetrasYTambienVeSuWrapped() {
        Mesa mesa = preparar(5, false);
        UUID saliente = mesa.inscritos().getFirst();
        given().port(puerto).auth().oauth2(token(mesa, saliente))
                .post(PARTIDA + "/abandono", mesa.id()).then().statusCode(204);
        fijar(inicio.plus(Duration.ofMinutes(5)));
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/cierre", mesa.id()).then().statusCode(200)
                .body("resultado.tipo", equalTo("EMPATE"));

        wrapped(mesa, token(mesa, saliente)).then().statusCode(200)
                .body("podio.puesto", equalTo(List.of(1, 1, 1)))
                .body("misCifras.puesto", equalTo(5))
                .body("misCifras.estadoFinal", equalTo("ABANDONADO"))
                .body("misCifras.segundosVivo", equalTo(0))
                .body("masRapida", nullValue())
                .body("datoCurioso", nullValue());
    }

    @Test
    void laTareaResumeLasPartidasQueSeCerraronAntes() {
        Mesa mesa = preparar(3, false);
        jdbc.update("insert into evento (id, partida_id, secuencia, tipo, datos, ocurrido_en)"
                + " select ?, ?, max(secuencia) + 1, 'PARTIDA_CERRADA', ?::jsonb, now()"
                + " from evento where partida_id = ?", UUID.randomUUID(), mesa.id(),
                "{\"motivo\":\"MASTER\",\"resultado\":\"EMPATE\",\"ganadores\":"
                        + mesa.inscritos().stream().map(id -> "\"" + id + "\"").toList()
                        + ",\"eliminaciones\":0}", mesa.id());
        jdbc.update("update partida set estado = 'CERRADA' where id = ?", mesa.id());

        tarea.revisar(Instant.now());

        assertEquals(1, contar("resumen_partida", mesa.id()));
        assertEquals(0, contar("evento", mesa.id()));
        wrapped(mesa, token(mesa, mesa.inscritos().getFirst())).then().statusCode(200)
                .body("resultado.tipo", equalTo("EMPATE"))
                .body("misCifras.puesto", equalTo(1));
    }

    private Response wrapped(Mesa mesa, String token) {
        return given().port(puerto).auth().oauth2(token).get(PARTIDA + "/wrapped", mesa.id());
    }

    private void fijar(Instant instante) {
        when(reloj.instant()).thenReturn(instante);
    }

    private void eliminar(Mesa mesa, UUID cazador, UUID victima) {
        given().port(puerto).auth().oauth2(token(mesa, cazador)).contentType(ContentType.JSON)
                .body(Map.of("codigo", CodigosDePrueba.emitir(jdbc, victima, reloj.instant()),
                        "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", mesa.id()).then().statusCode(200);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega) {
        Persona master = registrar();
        Instant arranque = inicio.plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Wrapped", "inicioEn",
                        arranque.toString(), "finEn", arranque.plus(Duration.ofDays(7)).toString(),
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
        String alias = "wr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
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

    private String textoMision(UUID jugador) {
        return jdbc.queryForObject("select m.texto from jugador_partida jp"
                + " join mision m on m.id = jp.mision_id where jp.inscripcion_id = ?",
                String.class, jugador);
    }

    private int contar(String tabla, UUID partidaId) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where partida_id = ?",
                Integer.class, partidaId);
    }

    private record Persona(UUID id, String alias, String token) {
    }

    private record Mesa(UUID id, Persona master, List<Persona> jugadores, List<UUID> inscritos) {
    }
}
