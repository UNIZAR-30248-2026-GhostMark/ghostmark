package es.unizar.ghostmark.backend.juego;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import es.unizar.ghostmark.backend.TestcontainersConfiguration;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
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
import tools.jackson.databind.json.JsonMapper;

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

    @Test
    void conLaCuentaBorradaElWrappedDeLosDemasSigueYSuAliasEsNulo() {
        Mesa mesa = preparar(3, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        eliminar(mesa, cazador, victima);
        eliminar(mesa, cazador, objetivo(cazador));
        Instant cierre = inicio.plus(Duration.ofMinutes(12));
        fijar(cierre);
        tarea.revisar(cierre);
        wrapped(mesa, token(mesa, victima)).then().statusCode(200)
                .body("resultado.tipo", equalTo("SUPERVIVIENTE"))
                .body("resultado.motivo", equalTo("ULTIMO_SUPERVIVIENTE"))
                .body("resultado.eliminaciones", equalTo(2));

        borrarCuenta(token(mesa, cazador));
        borrarCuenta(mesa.master().token());

        wrapped(mesa, token(mesa, victima)).then().statusCode(200)
                .body("podio[0].alias", nullValue())
                .body("masRapida.aliasCazador", nullValue())
                .body("masRapida.aliasVictima", equalTo(persona(mesa, victima).alias()))
                .body("resultado.aliasGanadores[0]", nullValue());
    }

    @Test
    void unaPartidaQueNoSePuedeResumirNoFrenaALasDemas() {
        List<Mesa> mesas = new ArrayList<>(List.of(preparar(3, false), preparar(3, false)));
        mesas.sort(Comparator.comparing(mesa -> mesa.id().toString()));
        Mesa rota = mesas.getFirst();
        Mesa sana = mesas.getLast();
        try {
            darPorCerrada(rota, "MOTIVO_QUE_NO_EXISTE");
            darPorCerrada(sana, "MASTER");

            tarea.revisar(Instant.now());

            assertEquals(0, contar("resumen_partida", rota.id()));
            assertTrue(contar("evento", rota.id()) > 0);
            assertEquals(1, contar("resumen_partida", sana.id()));
        } finally {
            jdbc.update("delete from partida where id = ?", rota.id());
        }
    }

    @Test
    void unaPartidaQueNoSePuedeCerrarSigueEnJuegoYNoFrenaALasDemas() {
        List<Mesa> mesas = new ArrayList<>(List.of(preparar(3, false), preparar(3, false)));
        mesas.sort(Comparator.comparing(mesa -> mesa.id().toString()));
        Mesa rota = mesas.getFirst();
        Mesa sana = mesas.getLast();
        Instant fin = inicio.plus(Duration.ofDays(30));
        try {
            jdbc.update("update evento set datos = '{\"orden\":[\"no-es-un-id\"]}'::jsonb"
                    + " where partida_id = ? and tipo = 'CICLO_FORMADO'", rota.id());
            for (Mesa mesa : mesas) {
                jdbc.update("update partida set inicio_en = ?, fin_en = ? where id = ?",
                        fecha(fin.minus(Duration.ofDays(2))), fecha(fin), mesa.id());
            }
            fijar(fin);

            tarea.revisar(fin);

            assertEquals("EN_JUEGO", estadoPartida(rota));
            assertTrue(contar("evento", rota.id()) > 0);
            assertEquals("CERRADA", estadoPartida(sana));
        } finally {
            jdbc.update("delete from partida where id = ?", rota.id());
        }
    }

    @Test
    void lasMisionesDeIaSeGuardanComoTextoYSoloQuedanLosReportesDeLaBiblioteca() {
        Mesa mesa = preparar(3, false);
        UUID jugador = mesa.inscritos().getFirst();
        UUID otro = objetivo(jugador);
        UUID deIa = UUID.randomUUID();
        jdbc.update("insert into mision (id, texto, activa, partida_id, estado, tanda,"
                + " revisada_en, creada_en) values (?, ?, true, ?, 'APROBADA', 1, now(), now())",
                deIa, "Que te dibuje un fantasma", mesa.id());
        UUID deBiblioteca = mision(otro);
        jdbc.update("update evento set datos = replace(datos::text, ?, ?)::jsonb"
                + " where partida_id = ? and tipo = 'MISIONES_REPARTIDAS'",
                mision(jugador).toString(), deIa.toString(), mesa.id());
        jdbc.update("update jugador_partida set mision_id = ? where inscripcion_id = ?", deIa,
                jugador);
        UUID conservado = reportar(mesa, otro, "MISION", null, deBiblioteca);
        UUID deMisionIa = reportar(mesa, jugador, "MISION", null, deIa);
        UUID deJugador = reportar(mesa, jugador, "JUGADOR", otro, null);

        cerrar(mesa);

        assertEquals(0, contar("reporte", mesa.id()));
        assertEquals(0, contar("mision", mesa.id()));
        assertEquals(List.of(conservado), jdbc.queryForList("select id from reporte_biblioteca"
                + " where id in (?, ?, ?)", UUID.class, conservado, deMisionIa, deJugador));
        wrapped(mesa, token(mesa, jugador)).then().statusCode(200)
                .body("misCifras.misiones", equalTo(List.of("Que te dibuje un fantasma")));
    }

    @Test
    void unaEliminacionAnuladaNoCuentaYElRevividoLlegaAlCierre() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        fijar(inicio.plusSeconds(10));
        eliminar(mesa, cazador, victima);
        fijar(inicio.plusSeconds(20));
        anular(mesa, victima);
        fijar(inicio.plusSeconds(1000));
        cerrar(mesa);

        wrapped(mesa, token(mesa, cazador)).then().statusCode(200)
                .body("masRapida", nullValue())
                .body("misCifras.eliminaciones", equalTo(0))
                .body("misCifras.misiones.size()", equalTo(3));
        wrapped(mesa, token(mesa, victima)).then().statusCode(200)
                .body("misCifras.estadoFinal", equalTo("VIVO"))
                .body("misCifras.segundosVivo", equalTo(1000))
                .body("misCifras.misiones.size()", equalTo(2));
        assertEquals(Map.of("numJugadores", 4, "duracionSegundos", 1000, "eliminaciones", 0,
                "anulaciones", 1, "abandonos", 0, "expulsiones", 0, "misionesRepartidas", 7,
                "misionesCumplidas", 0), cifras(mesa));
    }

    @Test
    void aQuienSeFueYLeAnulanSuEliminacionLeCuentaHastaSuSalida() {
        Mesa mesa = preparar(5, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID primera = objetivo(cazador);
        fijar(inicio.plusSeconds(10));
        eliminar(mesa, cazador, primera);
        UUID segunda = objetivo(cazador);
        fijar(inicio.plusSeconds(20));
        eliminar(mesa, cazador, segunda);
        fijar(inicio.plusSeconds(50));
        abandonar(mesa, segunda);
        fijar(inicio.plusSeconds(60));
        anular(mesa, primera);
        fijar(inicio.plusSeconds(1000));
        cerrar(mesa);

        wrapped(mesa, token(mesa, segunda)).then().statusCode(200)
                .body("misCifras.estadoFinal", equalTo("ABANDONADO"))
                .body("misCifras.segundosVivo", equalTo(50));
    }

    @Test
    void aUnEliminadoQueAbandonaLeCuentaHastaSuEliminacion() {
        Mesa mesa = preparar(4, false);
        UUID cazador = mesa.inscritos().getFirst();
        UUID victima = objetivo(cazador);
        fijar(inicio.plusSeconds(30));
        eliminar(mesa, cazador, victima);
        fijar(inicio.plusSeconds(90));
        abandonar(mesa, victima);
        UUID expulsado = objetivo(cazador);
        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("inscripcionId", expulsado.toString()))
                .post(PARTIDA + "/expulsiones", mesa.id()).then().statusCode(204);
        fijar(inicio.plusSeconds(1000));
        cerrar(mesa);

        wrapped(mesa, token(mesa, victima)).then().statusCode(200)
                .body("misCifras.segundosVivo", equalTo(30));
        wrapped(mesa, token(mesa, expulsado)).then().statusCode(200)
                .body("misCifras.estadoFinal", equalTo("EXPULSADO"))
                .body("misCifras.segundosVivo", equalTo(90));
        given().port(puerto).auth().oauth2(token(mesa, expulsado))
                .get("/api/v1/cuentas/yo/partidas").then().statusCode(200)
                .body("find { it.id == '" + mesa.id() + "' }.miEstado", equalTo("EXPULSADO"));
        assertEquals(1, cifras(mesa).get("abandonos"));
        assertEquals(1, cifras(mesa).get("expulsiones"));
        assertEquals(1, cifras(mesa).get("misionesCumplidas"));
    }

    @Test
    void quienEntraTardeCuentaDesdeQueEntroYTieneSuMisionEnElWrapped() {
        Mesa mesa = preparar(4, false, List.of(), true);
        Instant entra = inicio.plusSeconds(1000);
        fijar(entra);
        Persona tarde = registrar();
        String codigo = jdbc.queryForObject("select codigo_invitacion from partida where id = ?",
                String.class, mesa.id());
        UUID nuevo = UUID.fromString(given().port(puerto).auth().oauth2(tarde.token())
                .contentType(ContentType.JSON)
                .body(Map.of("codigo", codigo, "aceptaNormas", true))
                .post("/api/v1/inscripciones").then().statusCode(201).extract().path("id"));
        String textoMision = textoMision(nuevo);
        UUID cazador = jdbc.queryForObject("select inscripcion_id from jugador_partida"
                + " where partida_id = ? and objetivo_id = ?", UUID.class, mesa.id(), nuevo);
        fijar(entra.plus(Duration.ofDays(1)));
        eliminar(mesa, cazador, nuevo);
        fijar(entra.plus(Duration.ofDays(2)));
        cerrar(mesa);

        // R12-98: la partida arrancó 1000 s antes de que entrara; cuenta solo el día que estuvo.
        wrapped(mesa, tarde.token()).then().statusCode(200)
                .body("misCifras.segundosVivo", equalTo(86_400))
                .body("misCifras.misiones", equalTo(List.of(textoMision)))
                .body("masRapida.segundos", equalTo(86_400));
    }

    @Test
    void laMasRapidaCuentaDesdeQueRecibioElObjetivoAunqueSeRehagaElCiclo() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        // Al rehacer el ciclo le vuelve a tocar el mismo objetivo: cuenta desde el principio.
        assertEquals(130, rapida(List.of(a, b, c), List.of(a, b, c), b));
        // Si le toca otro y lo elimina, desde el ciclo nuevo.
        assertEquals(30, rapida(List.of(a, b, c), List.of(a, c, b), c));
    }

    @Test
    void losPuestosEmpatadosSeRepitenYQuienSeFueVaDetras() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        UUID d = UUID.randomUUID();
        UUID e = UUID.randomUUID();
        List<Map<String, Object>> puestos = ServicioResumen.clasificar(List.of(
                new ServicioResumen.Fila(e, "ABANDONADO", 5, 900, true),
                new ServicioResumen.Fila(d, "ELIMINADO", 1, 40, false),
                new ServicioResumen.Fila(c, "ELIMINADO", 1, 50, false),
                new ServicioResumen.Fila(b, "ELIMINADO", 1, 50, false),
                new ServicioResumen.Fila(a, "VIVO", 2, 100, false)), List.of(a));
        assertEquals(List.of(1, 2, 2, 4, 5), puestos.stream().map(p -> p.get("puesto")).toList());
        assertEquals(d.toString(), puestos.get(3).get("inscripcionId"));
        assertEquals(e.toString(), puestos.get(4).get("inscripcionId"));
    }

    @Test
    void elDatoCuriosoEsLaPrimeraFranjaConMasEliminaciones() {
        assertNull(ServicioResumen.datoCurioso(List.of(muerte("2026-12-01T09:30:00Z"))));
        // En España es una hora más: 22:30 y 22:59 caen entre las 22:00 y las 00:00.
        assertEquals(Map.of("desde", "22:00", "hasta", "00:00", "porcentaje", 67),
                ServicioResumen.datoCurioso(List.of(muerte("2026-12-01T21:30:00Z"),
                        muerte("2026-12-01T21:59:00Z"), muerte("2026-12-01T09:30:00Z"))));
        assertEquals("10:00", ServicioResumen.datoCurioso(List.of(
                muerte("2026-12-01T21:30:00Z"), muerte("2026-12-01T09:30:00Z"))).get("desde"));
    }

    @Test
    void alCerrarSeBorranTambienLasZonasElHorarioCongeladoYLasDisputas() {
        List<Map<String, Object>> franjas = List.of(Map.of("dia", 1, "horaInicio", "09:00"));
        Mesa mesa = preparar(4, false, franjas);
        UUID cazador = mesa.inscritos().getFirst();
        String disputa = given().port(puerto).auth().oauth2(token(mesa, cazador))
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "NEGATIVA", "texto", "No me lo enseña."))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "VICTIMA"))
                .post(PARTIDA + "/disputas/" + disputa + "/decision", mesa.id())
                .then().statusCode(200);
        assertEquals(1, contar("disputa", mesa.id()));
        assertEquals(1, contar("zona_segura", mesa.id()));
        assertEquals(4, horarios(mesa));

        cerrar(mesa);

        assertEquals(0, contar("disputa", mesa.id()));
        assertEquals(0, contar("zona_segura", mesa.id()));
        assertEquals(0, horarios(mesa));
    }

    @Test
    void laMisionMasDificilEsLaMasRepartidaDeLasQueNadieCumplio() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        UUID cumplida = UUID.randomUUID();
        UUID heredada = UUID.randomUUID();
        UUID otra = UUID.randomUUID();
        // «cumplida» se reparte tres veces, pero se cumple; «heredada», dos, y nadie la cumple.
        CalculoWrapped calculo = new CalculoWrapped(List.of(
                evento("PARTIDA_ARRANCADA", Map.of(), 0),
                evento("CICLO_FORMADO", Map.of("orden", List.of(a, b, c)), 0),
                evento("MISIONES_REPARTIDAS", Map.of("asignaciones", List.of(
                        Map.of("inscripcionId", a, "misionId", cumplida),
                        Map.of("inscripcionId", b, "misionId", heredada),
                        Map.of("inscripcionId", c, "misionId", otra))), 0),
                evento("ELIMINACION_ANULADA", Map.of("anuladas", List.of(), "orden",
                        List.of(a, b, c), "misiones", List.of(
                        Map.of("inscripcionId", a, "misionId", cumplida),
                        Map.of("inscripcionId", c, "misionId", cumplida))), 50),
                evento("JUGADOR_ELIMINADO", Map.of("cazadorId", a, "victimaId", b, "misionId",
                        cumplida, "objetivoHeredadoId", c, "misionHeredadaId", heredada), 60)));
        assertEquals(3, calculo.vecesDe(cumplida));
        assertEquals(2, calculo.vecesDe(heredada));
        assertEquals(heredada, calculo.misionMasDificil());
    }

    private int horarios(Mesa mesa) {
        return jdbc.queryForObject("select count(*) from franja_horario_inscripcion f"
                + " join inscripcion i on i.id = f.inscripcion_id where i.partida_id = ?",
                Integer.class, mesa.id());
    }

    private static CalculoWrapped.Muerte muerte(String hora) {
        return new CalculoWrapped.Muerte(UUID.randomUUID(), UUID.randomUUID(),
                Instant.parse(hora), 0);
    }

    private long rapida(List<UUID> orden, List<UUID> ordenNuevo, UUID victima) {
        List<CalculoWrapped.Evento> eventos = List.of(
                evento("PARTIDA_ARRANCADA", Map.of(), 0),
                evento("CICLO_FORMADO", Map.of("orden", orden), 0),
                evento("ELIMINACION_ANULADA", Map.of("anuladas", List.of(), "misiones",
                        List.of(), "orden", ordenNuevo), 100),
                evento("JUGADOR_ELIMINADO", Map.of("cazadorId", orden.getFirst(), "victimaId",
                        victima), 130));
        return new CalculoWrapped(eventos).masRapida().segundos();
    }

    private CalculoWrapped.Evento evento(String tipo, Map<String, Object> datos, int segundos) {
        JsonMapper json = JsonMapper.shared();
        return new CalculoWrapped.Evento(UUID.randomUUID(), tipo,
                json.readTree(json.writeValueAsString(datos)), inicio.plusSeconds(segundos));
    }

    private void cerrar(Mesa mesa) {
        given().port(puerto).auth().oauth2(mesa.master().token())
                .post(PARTIDA + "/cierre", mesa.id()).then().statusCode(200);
    }

    private void abandonar(Mesa mesa, UUID jugador) {
        given().port(puerto).auth().oauth2(token(mesa, jugador))
                .post(PARTIDA + "/abandono", mesa.id()).then().statusCode(204);
    }

    private void anular(Mesa mesa, UUID victima) {
        String disputa = given().port(puerto).auth().oauth2(token(mesa, victima))
                .contentType(ContentType.JSON)
                .body(Map.of("tipo", "ELIMINACION", "texto", "No fue así."))
                .post(PARTIDA + "/disputas", mesa.id()).then().statusCode(201)
                .extract().path("id");
        given().port(puerto).auth().oauth2(mesa.master().token()).contentType(ContentType.JSON)
                .body(Map.of("razon", "VICTIMA"))
                .post(PARTIDA + "/disputas/" + disputa + "/decision", mesa.id())
                .then().statusCode(200);
    }

    private void borrarCuenta(String token) {
        given().port(puerto).auth().oauth2(token).delete("/api/v1/cuentas/yo")
                .then().statusCode(204);
    }

    private void darPorCerrada(Mesa mesa, String motivo) {
        jdbc.update("insert into evento (id, partida_id, secuencia, tipo, datos, ocurrido_en)"
                + " select ?, ?, max(secuencia) + 1, 'PARTIDA_CERRADA', ?::jsonb, now()"
                + " from evento where partida_id = ?", UUID.randomUUID(), mesa.id(),
                "{\"motivo\":\"" + motivo + "\",\"resultado\":\"EMPATE\",\"ganadores\":"
                        + mesa.inscritos().stream().map(id -> "\"" + id + "\"").toList()
                        + ",\"eliminaciones\":0}", mesa.id());
        jdbc.update("update partida set estado = 'CERRADA' where id = ?", mesa.id());
    }

    private UUID reportar(Mesa mesa, UUID autor, String tipo, UUID reportado, UUID mision) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into reporte (id, partida_id, autor_id, tipo, reportado_id,"
                + " mision_id, texto, creado_en) values (?, ?, ?, ?, ?, ?, 'Texto', now())", id,
                mesa.id(), autor, tipo, reportado, mision);
        return id;
    }

    private Map<String, Object> cifras(Mesa mesa) {
        String cifras = jdbc.queryForObject("select cifras::text from resumen_partida"
                + " where partida_id = ?", String.class, mesa.id());
        return JsonPath.from(cifras).getMap("");
    }

    private String estadoPartida(Mesa mesa) {
        return jdbc.queryForObject("select estado from partida where id = ?", String.class,
                mesa.id());
    }

    private UUID mision(UUID jugador) {
        return jdbc.queryForObject("select mision_id from jugador_partida"
                + " where inscripcion_id = ?", UUID.class, jugador);
    }

    private static OffsetDateTime fecha(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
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
        return preparar(numJugadores, masterJuega, List.of(), false);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega,
            List<Map<String, Object>> franjas) {
        return preparar(numJugadores, masterJuega, franjas, false);
    }

    private Mesa preparar(int numJugadores, boolean masterJuega,
            List<Map<String, Object>> franjas, boolean entradasTardias) {
        Persona master = registrar();
        Instant arranque = inicio.plus(Duration.ofDays(1));
        Response creada = given().port(puerto).auth().oauth2(master.token())
                .contentType(ContentType.JSON).body(Map.of("nombre", "Wrapped", "inicioEn",
                        arranque.toString(), "finEn", arranque.plus(Duration.ofDays(7)).toString(),
                        "tipoMisiones", "BIBLIOTECA", "plazoDisputaHoras", 6,
                        "entradasTardias", entradasTardias, "masterJuega", masterJuega))
                .post("/api/v1/partidas").then().statusCode(201).extract().response();
        UUID id = UUID.fromString(creada.path("id"));
        if (!franjas.isEmpty()) {
            List<Map<String, Object>> puntos = List.of(Map.of("lat", 41.6834, "lon", -0.8892),
                    Map.of("lat", 41.6834, "lon", -0.8884), Map.of("lat", 41.6840, "lon", -0.8884),
                    Map.of("lat", 41.6840, "lon", -0.8892));
            given().port(puerto).auth().oauth2(master.token()).contentType(ContentType.JSON)
                    .body(Map.of("zonas", List.of(Map.of("nombre", "Biblioteca", "puntos",
                            puntos)))).put(PARTIDA + "/zonas", id).then().statusCode(200);
        }
        List<Persona> jugadores = new ArrayList<>();
        while (jugadores.size() < numJugadores) {
            Persona jugador = registrar();
            if (!franjas.isEmpty()) {
                given().port(puerto).auth().oauth2(jugador.token()).contentType(ContentType.JSON)
                        .body(Map.of("franjas", franjas)).put("/api/v1/cuentas/yo/horario")
                        .then().statusCode(200);
            }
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
