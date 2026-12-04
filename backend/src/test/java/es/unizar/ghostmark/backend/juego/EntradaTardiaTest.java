package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EntradaTardiaTest {

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void sinPermisoDelMasterNadieEntraEnUnaPartidaEmpezada() {
        Mesa mesa = preparar(3, false);
        publica(mesa).then().statusCode(200).body("admiteEntrada", equalTo(true));
        arrancar(mesa);

        publica(mesa).then().statusCode(200).body("estado", equalTo("EN_JUEGO"))
                .body("admiteEntrada", equalTo(false));
        Persona tarde = registrar();
        unirse(tarde, mesa).then().statusCode(409).body("codigo", equalTo("PARTIDA_NO_ABIERTA"));
        assertEquals(3, contar("select count(*) from inscripcion where partida_id = ?", mesa));
        assertEquals(0, eventos(mesa, "JUGADOR_ENTRA_TARDE"));
    }

    @Test
    void conPermisoEntraEnUnSitioAlAzarDelCicloConUnaMisionDeLaBiblioteca() {
        Mesa mesa = preparar(4, true);
        arrancar(mesa);
        jdbc.update("update partida set tipo_misiones = 'IA' where id = ?", mesa.id());
        publica(mesa).then().statusCode(200).body("admiteEntrada", equalTo(true));

        for (int vez = 0; vez < 3; vez++) {
            Map<UUID, UUID> antes = objetivos(mesa);
            Persona tarde = registrar();
            Response respuesta = unirse(tarde, mesa).then().statusCode(201)
                    .body("partidaId", equalTo(mesa.id().toString())).extract().response();
            UUID nuevo = UUID.fromString(respuesta.path("id"));

            Map<UUID, UUID> despues = objetivos(mesa);
            assertEquals(antes.size() + 1, despues.size());
            List<UUID> cazadores = despues.entrySet().stream()
                    .filter(par -> nuevo.equals(par.getValue())).map(Map.Entry::getKey).toList();
            assertEquals(1, cazadores.size());
            UUID cazador = cazadores.getFirst();
            assertEquals(antes.get(cazador), despues.get(nuevo));
            for (UUID otro : antes.keySet()) {
                if (!otro.equals(cazador)) {
                    assertEquals(antes.get(otro), despues.get(otro));
                }
            }
            comprobarCicloUnico(despues);

            Map<String, Object> fila = jdbc.queryForMap("select jp.estado, jp.eliminaciones,"
                    + " m.partida_id as de_partida, m.activa from jugador_partida jp"
                    + " join mision m on m.id = jp.mision_id where jp.inscripcion_id = ?", nuevo);
            assertEquals("VIVO", fila.get("estado"));
            assertEquals(0, ((Number) fila.get("eliminaciones")).intValue());
            assertEquals(null, fila.get("de_partida"));
            assertEquals(true, fila.get("activa"));
            assertEquals(1, contar("select count(*) from evento where partida_id = ?"
                    + " and tipo = 'JUGADOR_ENTRA_TARDE' and datos->>'inscripcionId' = '"
                    + nuevo + "' and datos->>'cazadorId' = '" + cazador + "'", mesa));

            given().port(puerto).auth().oauth2(tarde.token())
                    .get("/api/v1/partidas/{id}/yo/carta", mesa.id()).then().statusCode(200)
                    .body("estado", equalTo("VIVO"))
                    .body("aliasObjetivo", equalTo(alias(despues.get(nuevo))));
        }
        List<UUID> misiones = jdbc.queryForList("select mision_id from jugador_partida"
                + " where partida_id = ?", UUID.class, mesa.id());
        assertEquals(misiones.size(), new HashSet<>(misiones).size());
        unirse(mesa.jugadores().getFirst(), mesa).then().statusCode(409)
                .body("codigo", equalTo("YA_INSCRITO"));
    }

    @Test
    void noSeEntraConLaPartidaTerminadaNiConUnSoloVivo() {
        Mesa mesa = preparar(3, true);
        arrancar(mesa);
        jdbc.update("update partida set fin_en = now() - interval '1 minute',"
                + " inicio_en = now() - interval '2 days' where id = ?", mesa.id());
        publica(mesa).then().statusCode(200).body("admiteEntrada", equalTo(false));
        unirse(registrar(), mesa).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_ABIERTA"));

        Mesa otra = preparar(3, true);
        arrancar(otra);
        UUID superviviente = objetivos(otra).keySet().iterator().next();
        jdbc.update("update jugador_partida set estado = 'ELIMINADO', objetivo_id = null,"
                + " mision_id = null, eliminado_en = now() where partida_id = ?"
                + " and inscripcion_id <> ?", otra.id(), superviviente);
        assertEquals(1, contar("select count(*) from jugador_partida where partida_id = ?"
                + " and estado = 'VIVO'", otra));
        unirse(registrar(), otra).then().statusCode(409)
                .body("codigo", equalTo("PARTIDA_NO_ABIERTA"));
        assertEquals(0, eventos(otra, "JUGADOR_ENTRA_TARDE"));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 10})
    void conTresCuatroYDiezJugadoresElCicloSigueSiendoUnoSolo(int numJugadores) {
        Mesa mesa = preparar(numJugadores, true);
        arrancar(mesa);
        Map<UUID, UUID> antes = objetivos(mesa);

        UUID nuevo = UUID.fromString(unirse(registrar(), mesa).then().statusCode(201)
                .extract().path("id"));

        Map<UUID, UUID> despues = objetivos(mesa);
        assertEquals(numJugadores + 1, despues.size());
        comprobarCicloUnico(despues);
        UUID cazador = cazadorDe(despues, nuevo);
        assertEquals(antes.get(cazador), despues.get(nuevo));
    }

    @Test
    void enElDueloFinalElRecienLlegadoCierraUnCicloDeTres() {
        Mesa mesa = preparar(3, true);
        arrancar(mesa);
        Map<UUID, UUID> objetivos = objetivos(mesa);
        UUID caido = objetivos.keySet().iterator().next();
        UUID suCazador = cazadorDe(objetivos, caido);
        jdbc.update("update jugador_partida set objetivo_id = ? where inscripcion_id = ?",
                objetivos.get(caido), suCazador);
        jdbc.update("update jugador_partida set estado = 'ELIMINADO', objetivo_id = null,"
                + " mision_id = null, eliminado_en = now() where inscripcion_id = ?", caido);
        Map<UUID, UUID> duelo = objetivos(mesa);
        assertEquals(2, duelo.size());
        comprobarCicloUnico(duelo);

        UUID nuevo = UUID.fromString(unirse(registrar(), mesa).then().statusCode(201)
                .extract().path("id"));

        Map<UUID, UUID> despues = objetivos(mesa);
        assertEquals(3, despues.size());
        comprobarCicloUnico(despues);
        assertEquals(duelo.get(cazadorDe(despues, nuevo)), despues.get(nuevo));
    }

    @Test
    void quienAbandonoOFueExpulsadoNoVuelveAEntrarConElCodigo() {
        Mesa mesa = preparar(4, true);
        arrancar(mesa);
        Persona seVa = mesa.jugadores().get(0);
        Persona expulsado = mesa.jugadores().get(1);
        given().port(puerto).auth().oauth2(seVa.token())
                .post("/api/v1/partidas/{id}/abandono", mesa.id()).then().statusCode(204);
        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", inscripcion(mesa, expulsado).toString()))
                .post("/api/v1/partidas/{id}/expulsiones", mesa.id()).then().statusCode(204);

        for (Persona fuera : List.of(seVa, expulsado)) {
            unirse(fuera, mesa).then().statusCode(409).body("codigo", equalTo("YA_INSCRITO"));
        }
        assertEquals(2, contar("select count(*) from jugador_partida where partida_id = ?"
                + " and estado in ('ABANDONADO', 'EXPULSADO')", mesa));
        assertEquals(0, eventos(mesa, "JUGADOR_ENTRA_TARDE"));
    }

    @Test
    void quienTieneUnaDisputaPorNegativaAbiertaNoPasaAPerseguirAlRecienLlegado() {
        Mesa mesa = preparar(3, true);
        arrancar(mesa);
        Persona libre = mesa.jugadores().get(2);
        List<String> disputas = new ArrayList<>();
        for (Persona jugador : mesa.jugadores().subList(0, 2)) {
            disputas.add(abrirNegativa(jugador, mesa));
        }

        for (int vez = 0; vez < 3; vez++) {
            UUID nuevo = UUID.fromString(unirse(registrar(), mesa).then().statusCode(201)
                    .extract().path("id"));
            Map<UUID, UUID> despues = objetivos(mesa);
            comprobarCicloUnico(despues);
            UUID cazador = cazadorDe(despues, nuevo);
            assertEquals(false, disputas.stream().anyMatch(id -> cazador.equals(jdbc
                    .queryForObject("select cazador_id from disputa where id = ?::uuid",
                            UUID.class, id))));
        }
        for (String id : disputas) {
            assertEquals("ABIERTA", estadoDisputa(id));
        }
        assertEquals(true, objetivos(mesa).containsKey(inscripcion(mesa, libre)));
        given().port(puerto).auth().oauth2(mesa.master().token())
                .contentType(ContentType.JSON).body(Map.of("razon", "CAZADOR"))
                .post("/api/v1/partidas/{id}/disputas/{disputa}/decision", mesa.id(),
                        disputas.getFirst())
                .then().statusCode(200).body("estado", equalTo("RESUELTA"));
    }

    @Test
    void siTodosTienenUnaDisputaPorNegativaLaDelCazadorElegidoSeCierraSinObjeto() {
        Mesa mesa = preparar(3, true);
        arrancar(mesa);
        Map<UUID, String> disputas = new HashMap<>();
        for (Persona jugador : mesa.jugadores()) {
            disputas.put(inscripcion(mesa, jugador), abrirNegativa(jugador, mesa));
        }

        UUID nuevo = UUID.fromString(unirse(registrar(), mesa).then().statusCode(201)
                .extract().path("id"));

        UUID cazador = cazadorDe(objetivos(mesa), nuevo);
        for (Map.Entry<UUID, String> disputa : disputas.entrySet()) {
            assertEquals(disputa.getKey().equals(cazador) ? "SIN_OBJETO" : "ABIERTA",
                    estadoDisputa(disputa.getValue()));
        }
        assertEquals(1, contar("select count(*) from evento where partida_id = ?"
                + " and tipo = 'DISPUTA_RESUELTA' and datos->>'disputaId' = '"
                + disputas.get(cazador) + "' and datos->>'estado' = 'SIN_OBJETO'", mesa));
    }

    private UUID cazadorDe(Map<UUID, UUID> objetivos, UUID objetivo) {
        List<UUID> cazadores = objetivos.entrySet().stream()
                .filter(par -> objetivo.equals(par.getValue())).map(Map.Entry::getKey).toList();
        assertEquals(1, cazadores.size());
        return cazadores.getFirst();
    }

    private UUID inscripcion(Mesa mesa, Persona persona) {
        return jdbc.queryForObject("select id from inscripcion where partida_id = ?"
                + " and cuenta_id = ?", UUID.class, mesa.id(), persona.id());
    }

    private String abrirNegativa(Persona cazador, Mesa mesa) {
        return given().port(puerto).auth().oauth2(cazador.token()).contentType(ContentType.JSON)
                .body(Map.of("tipo", "NEGATIVA", "texto", "No me enseña el código."))
                .post("/api/v1/partidas/{id}/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
    }

    private String estadoDisputa(String id) {
        return jdbc.queryForObject("select estado from disputa where id = ?::uuid",
                String.class, id);
    }

    private void comprobarCicloUnico(Map<UUID, UUID> objetivos) {
        assertEquals(objetivos.keySet(), new HashSet<>(objetivos.values()));
        Set<UUID> visitados = new HashSet<>();
        UUID actual = objetivos.keySet().iterator().next();
        while (visitados.add(actual)) {
            actual = objetivos.get(actual);
        }
        assertEquals(objetivos.keySet(), visitados);
    }

    private Map<UUID, UUID> objetivos(Mesa mesa) {
        Map<UUID, UUID> objetivos = new HashMap<>();
        for (Map<String, Object> fila : jdbc.queryForList("select inscripcion_id, objetivo_id"
                + " from jugador_partida where partida_id = ? and estado = 'VIVO'"
                + " and objetivo_id is not null", mesa.id())) {
            objetivos.put((UUID) fila.get("inscripcion_id"), (UUID) fila.get("objetivo_id"));
        }
        return objetivos;
    }

    private String alias(UUID inscripcionId) {
        return jdbc.queryForObject("select c.alias from inscripcion i"
                + " join cuenta c on c.id = i.cuenta_id where i.id = ?", String.class,
                inscripcionId);
    }

    private int contar(String consulta, Mesa mesa) {
        return jdbc.queryForObject(consulta, Integer.class, mesa.id());
    }

    private int eventos(Mesa mesa, String tipo) {
        return jdbc.queryForObject("select count(*) from evento where partida_id = ?"
                + " and tipo = ?", Integer.class, mesa.id(), tipo);
    }

    private Response publica(Mesa mesa) {
        return given().port(puerto).auth().oauth2(mesa.master().token())
                .get("/api/v1/partidas/codigo/{codigo}", mesa.codigo());
    }

    private Response unirse(Persona persona, Mesa mesa) {
        return given().port(puerto).auth().oauth2(persona.token()).contentType(ContentType.JSON)
                .body(Map.of("codigo", mesa.codigo(), "aceptaNormas", true))
                .post("/api/v1/inscripciones");
    }

    private void arrancar(Mesa mesa) {
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post("/api/v1/partidas/{id}/arranque", mesa.id()).then().statusCode(200);
    }

    private Mesa preparar(int numJugadores, boolean tardias) {
        Persona master = registrar();
        Instant inicio = Instant.now().plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Entrada tardía",
                        "inicioEn", inicio.toString(), "finEn", inicio.plus(Duration.ofDays(7))
                                .toString(), "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", tardias, "masterJuega", false))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        Mesa mesa = new Mesa(UUID.fromString(creada.path("id")), creada.path("codigoInvitacion"),
                master, new ArrayList<>());
        while (mesa.jugadores().size() < numJugadores) {
            Persona jugador = registrar();
            unirse(jugador, mesa).then().statusCode(201);
            mesa.jugadores().add(jugador);
        }
        return mesa;
    }

    private Persona registrar() {
        String alias = "et_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Response respuesta = given().port(puerto).contentType(ContentType.JSON)
                .body(Map.of("alias", alias, "email", alias + "@example.com",
                        "contrasena", "fantasma2026"))
                .post("/api/v1/cuentas").then().statusCode(201).extract().response();
        return new Persona(UUID.fromString(respuesta.path("cuenta.id")),
                respuesta.path("tokenAcceso"));
    }

    private record Persona(UUID id, String token) {
    }

    private record Mesa(UUID id, String codigo, Persona master, List<Persona> jugadores) {
    }
}
