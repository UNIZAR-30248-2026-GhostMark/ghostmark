package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@Import({TestcontainersConfiguration.class, AceptacionWrappedTest.ConfiguracionReloj.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PBI 14 - aceptación del Wrapped y del borrado al cerrar")
class AceptacionWrappedTest {

    private static final String PARTIDA = "/api/v1/partidas/{id}";
    private static final String CARTA = PARTIDA + "/yo/carta";
    private static final String CODIGO = PARTIDA + "/yo/codigo";
    private static final String MISIONES_IA = PARTIDA + "/misiones-ia";
    private static final String CLAVE_PRUEBA = "fantasma2026";

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    RelojPruebas reloj;

    private Instant inicio;

    @BeforeEach
    void fijarHoraDeArranque() {
        inicio = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        reloj.fijar(inicio);
    }

    @Test
    void criterio1CadaJugadorRecibeSuParticipacionEliminacionesYMisionesAlCerrar() {
        Persona master = registrar();
        Persona cazador = registrar();
        List<Persona> jugadores = List.of(cazador, registrar(), registrar());
        UUID partida = preparar(master, jugadores, "BIBLIOTECA");
        arrancar(master, partida);
        Map<Persona, Response> cartas = jugadores.stream().collect(
                Collectors.toMap(jugador -> jugador, jugador -> carta(jugador, partida)));
        String aliasVictima = cartas.get(cazador).path("aliasObjetivo");
        Persona victima = jugadores.stream().filter(jugador -> jugador.alias().equals(aliasVictima))
                .findFirst().orElseThrow();

        peticion(cazador).get(PARTIDA + "/wrapped", partida).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_CERRADA"));
        reloj.fijar(inicio.plusSeconds(60));
        String codigoVictima = codigo(victima, partida);
        peticion(cazador).body(Map.of("codigo", codigoVictima, "resultadoZona", "FUERA"))
                .post(PARTIDA + "/eliminaciones", partida).then().statusCode(200);
        String misionHeredada = carta(cazador, partida).path("mision");

        Instant cierre = inicio.plus(Duration.ofMinutes(12));
        reloj.fijar(cierre);
        cerrar(master, partida);

        for (Persona jugador : jugadores) {
            String misionInicial = cartas.get(jugador).path("mision");
            List<String> misiones = jugador.equals(cazador)
                    ? List.of(misionInicial, misionHeredada) : List.of(misionInicial);
            peticion(jugador).get(PARTIDA + "/wrapped", partida).then().statusCode(200)
                    .body("inicioEn", equalTo(inicio.toString()))
                    .body("cerradaEn", equalTo(cierre.toString()))
                    .body("numJugadores", equalTo(jugadores.size()))
                    .body("misCifras.eliminaciones", equalTo(jugador.equals(cazador) ? 1 : 0))
                    .body("misCifras.estadoFinal",
                            equalTo(jugador.equals(victima) ? "ELIMINADO" : "VIVO"))
                    .body("misCifras.segundosVivo", equalTo(jugador.equals(victima) ? 60 : 720))
                    .body("misCifras.misiones", equalTo(misiones));
        }
    }

    @Test
    void criterio3ElCierreBorraDatosDeJuegoYConservaElResumenYLasCuentas() {
        Persona master = registrar();
        List<Persona> jugadores = List.of(registrar(), registrar(), registrar());
        Persona jugador = jugadores.getFirst();
        UUID partida = preparar(master, jugadores, "IA");
        UUID otra = preparar(master, jugadores, "BIBLIOTECA");
        aprobarMision(master, partida);
        arrancar(master, partida);
        arrancar(master, otra);
        Response otraCarta = carta(jugador, otra);
        codigo(jugador, partida);
        codigo(jugador, otra);

        assertEquals(3, contar("jugador_partida", partida));
        assertEquals(1, contar("codigo_emitido", partida));
        assertTrue(contar("mision", partida) > 0);
        assertTrue(contar("evento", partida) > 0);
        reloj.fijar(inicio.plus(Duration.ofMinutes(12)));
        cerrar(master, partida);

        for (String tabla : List.of("jugador_partida", "codigo_emitido", "mision", "evento")) {
            assertEquals(0, contar(tabla, partida), tabla);
        }
        assertEquals(1, contar("resumen_partida", partida));
        assertEquals(jugadores.size(), contar("wrapped_jugador", partida));
        peticion(jugador).get(PARTIDA + "/wrapped", partida).then().statusCode(200)
                .body("resultado.tipo", equalTo("EMPATE"))
                .body("misCifras.misiones", notNullValue());
        for (String ruta : List.of(CARTA, CODIGO)) {
            peticion(jugador).get(ruta, partida).then().statusCode(409)
                    .body("codigo", equalTo("PARTIDA_NO_EN_JUEGO"));
        }
        for (Persona participante : jugadores) {
            given().port(puerto).contentType(ContentType.JSON)
                    .body(Map.of("email", correo(participante.alias()), "contrasena", CLAVE_PRUEBA))
                    .post("/api/v1/sesiones").then().statusCode(200)
                    .body("cuenta.alias", equalTo(participante.alias()));
        }

        // Las mismas cuentas mantienen la carta y el registro de códigos de la otra partida
        carta(jugador, otra).then()
                .body("aliasObjetivo", equalTo(otraCarta.<String>path("aliasObjetivo")))
                .body("mision", equalTo(otraCarta.<String>path("mision")));
        assertEquals(1, contar("codigo_emitido", otra));
        assertEquals(0, contar("resumen_partida", otra));
    }

    private UUID preparar(Persona master, List<Persona> jugadores, String tipoMisiones) {
        Instant prevista = inicio.plus(Duration.ofDays(1));
        Response partida = peticion(master).body(Map.of("nombre", "Aceptación PBI 14",
                "inicioEn", prevista.toString(), "finEn", prevista.plus(Duration.ofDays(1))
                        .toString(), "tipoMisiones", tipoMisiones, "plazoDisputaHoras", 6,
                "entradasTardias", false, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        for (Persona jugador : jugadores) {
            peticion(jugador).body(Map.of("codigo", partida.<String>path("codigoInvitacion"),
                    "aceptaNormas", true)).post("/api/v1/inscripciones").then().statusCode(201);
        }
        return UUID.fromString(partida.path("id"));
    }

    private void aprobarMision(Persona master, UUID partida) {
        String propuesta = peticion(master).body(Map.of("contexto", "Campus"))
                .post(MISIONES_IA + "/tandas", partida).then().statusCode(201)
                .extract().path("misiones[0].id");
        peticion(master).body(Map.of("estado", "APROBADA"))
                .patch(MISIONES_IA + "/{mision}", partida, propuesta).then().statusCode(200);
    }

    private void arrancar(Persona master, UUID partida) {
        peticion(master).post(PARTIDA + "/arranque", partida).then().statusCode(200)
                .body("estado", equalTo("EN_JUEGO"));
    }

    private void cerrar(Persona master, UUID partida) {
        peticion(master).post(PARTIDA + "/cierre", partida).then().statusCode(200)
                .body("estado", equalTo("CERRADA"));
    }

    private Response carta(Persona jugador, UUID partida) {
        return peticion(jugador).get(CARTA, partida).then().statusCode(200).extract().response();
    }

    private String codigo(Persona jugador, UUID partida) {
        return peticion(jugador).get(CODIGO, partida).then().statusCode(200)
                .extract().path("codigo");
    }

    private int contar(String tabla, UUID partida) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where partida_id = ?",
                Integer.class, partida);
    }

    private RequestSpecification peticion(Persona persona) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON);
    }

    private Persona registrar() {
        String alias = "aw_" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        String token = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", correo(alias), "contrasena", CLAVE_PRUEBA))
                .post("/api/v1/cuentas").then().statusCode(201).extract().path("tokenAcceso");
        return new Persona(alias, token);
    }

    private String correo(String alias) {
        return alias + "@example.com";
    }

    private record Persona(String alias, String token) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ConfiguracionReloj {
        @Bean
        @Primary
        RelojPruebas relojPruebas() {
            return new RelojPruebas(new AtomicReference<>(Instant.now()), ZoneOffset.UTC);
        }
    }

    private static final class RelojPruebas extends Clock {
        private final AtomicReference<Instant> ahora;
        private final ZoneId zona;

        RelojPruebas(AtomicReference<Instant> ahora, ZoneId zona) {
            this.ahora = ahora;
            this.zona = zona;
        }

        void fijar(Instant instante) {
            ahora.set(instante);
        }

        @Override
        public ZoneId getZone() {
            return zona;
        }

        @Override
        public Clock withZone(ZoneId nuevaZona) {
            return new RelojPruebas(ahora, nuevaZona);
        }

        @Override
        public Instant instant() {
            return ahora.get();
        }
    }
}
