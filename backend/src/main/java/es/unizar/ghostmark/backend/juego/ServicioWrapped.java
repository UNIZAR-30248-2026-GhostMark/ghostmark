package es.unizar.ghostmark.backend.juego;

import es.unizar.ghostmark.backend.inscripcion.InscripcionRepository;
import es.unizar.ghostmark.backend.partida.Partida;
import es.unizar.ghostmark.backend.partida.PartidaNoEncontradaException;
import es.unizar.ghostmark.backend.partida.PartidaRepository;
import es.unizar.ghostmark.backend.partida.ServicioPartida;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ServicioWrapped {

    private static final int PODIO = 3;

    private final JdbcTemplate jdbc;
    private final PartidaRepository partidas;
    private final InscripcionRepository inscripciones;
    private final ServicioPartida servicioPartida;
    private final ServicioResumen resumen;

    public ServicioWrapped(JdbcTemplate jdbc, PartidaRepository partidas,
            InscripcionRepository inscripciones, ServicioPartida servicioPartida,
            ServicioResumen resumen) {
        this.jdbc = jdbc;
        this.partidas = partidas;
        this.inscripciones = inscripciones;
        this.servicioPartida = servicioPartida;
        this.resumen = resumen;
    }

    @Transactional
    public Map<String, Object> obtener(UUID cuentaId, UUID partidaId) {
        Partida partida = partidas.bloquearPorId(partidaId)
                .orElseThrow(PartidaNoEncontradaException::new);
        final Optional<UUID> inscripcion = inscripciones.idDeCuentaEnPartida(partidaId, cuentaId);
        if (!cuentaId.equals(partida.getMasterId()) && inscripcion.isEmpty()) {
            throw new PartidaNoEncontradaException();
        }
        if (!"CERRADA".equals(partida.getEstado())) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "PARTIDA_NO_CERRADA",
                    "La partida aún no está cerrada");
        }
        resumen.resumir(partidaId);
        if (!resumen.resumido(partidaId)) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "PARTIDA_NO_CERRADA",
                    "La partida aún no está cerrada");
        }
        final Map<String, Object> fila = jdbc.queryForMap("select cifras::text as cifras,"
                + " historias::text as historias, clasificacion::text as clasificacion"
                + " from resumen_partida where partida_id = ?", partidaId);
        final JsonNode cifras = leer(fila.get("cifras"));
        final JsonNode historias = leer(fila.get("historias"));
        OffsetDateTime cerrada = jdbc.queryForObject("select cerrada_en from resumen_partida"
                + " where partida_id = ?", OffsetDateTime.class, partidaId);
        Map<String, Object> vista = new LinkedHashMap<>();
        vista.put("nombre", partida.getNombre());
        vista.put("inicioEn", cerrada.toInstant()
                .minusSeconds(cifras.path("duracionSegundos").longValue()).toString());
        vista.put("cerradaEn", cerrada.toInstant().toString());
        vista.put("resultado", servicioPartida.resultado(partida));
        vista.put("masRapida", masRapida(historias.path("masRapida")));
        vista.put("misionMasDificil", misionMasDificil(historias.path("misionMasDificil")));
        vista.put("datoCurioso", datoCurioso(historias.path("datoCurioso")));
        vista.put("podio", podio(leer(fila.get("clasificacion"))));
        vista.put("numJugadores", cifras.path("numJugadores").intValue());
        vista.put("misCifras", inscripcion.map(this::misCifras).orElse(null));
        return vista;
    }

    private Map<String, Object> masRapida(JsonNode nodo) {
        if (!nodo.isObject()) {
            return null;
        }
        Map<String, Object> vista = new LinkedHashMap<>();
        vista.put("aliasCazador", alias(CalculoWrapped.id(nodo, "cazadorId")));
        vista.put("aliasVictima", alias(CalculoWrapped.id(nodo, "victimaId")));
        vista.put("segundos", nodo.path("segundos").longValue());
        return vista;
    }

    private static Map<String, Object> misionMasDificil(JsonNode nodo) {
        if (!nodo.isObject()) {
            return null;
        }
        Map<String, Object> vista = new LinkedHashMap<>();
        vista.put("texto", nodo.path("texto").stringValue());
        vista.put("veces", nodo.path("veces").intValue());
        return vista;
    }

    private static Map<String, Object> datoCurioso(JsonNode nodo) {
        if (!nodo.isObject()) {
            return null;
        }
        Map<String, Object> vista = new LinkedHashMap<>();
        vista.put("desde", nodo.path("desde").stringValue());
        vista.put("hasta", nodo.path("hasta").stringValue());
        vista.put("porcentaje", nodo.path("porcentaje").intValue());
        return vista;
    }

    private List<Map<String, Object>> podio(JsonNode clasificacion) {
        List<Map<String, Object>> podio = new ArrayList<>();
        for (int i = 0; i < clasificacion.size() && i < PODIO; i++) {
            JsonNode puesto = clasificacion.path(i);
            Map<String, Object> vista = new LinkedHashMap<>();
            vista.put("puesto", puesto.path("puesto").intValue());
            vista.put("alias", alias(CalculoWrapped.id(puesto, "inscripcionId")));
            vista.put("eliminaciones", puesto.path("eliminaciones").intValue());
            podio.add(vista);
        }
        return podio;
    }

    private Map<String, Object> misCifras(UUID inscripcionId) {
        List<Map<String, Object>> filas = jdbc.queryForList("select puesto, eliminaciones,"
                + " estado_final, segundos_vivo, misiones::text as misiones"
                + " from wrapped_jugador where inscripcion_id = ?", inscripcionId);
        if (filas.isEmpty()) {
            return null;
        }
        Map<String, Object> fila = filas.get(0);
        List<String> misiones = new ArrayList<>();
        for (JsonNode texto : leer(fila.get("misiones"))) {
            misiones.add(texto.stringValue());
        }
        Map<String, Object> vista = new LinkedHashMap<>();
        vista.put("puesto", ((Number) fila.get("puesto")).intValue());
        vista.put("eliminaciones", ((Number) fila.get("eliminaciones")).intValue());
        vista.put("estadoFinal", fila.get("estado_final"));
        vista.put("segundosVivo", ((Number) fila.get("segundos_vivo")).longValue());
        vista.put("misiones", misiones);
        return vista;
    }

    private String alias(UUID inscripcionId) {
        if (inscripcionId == null) {
            return null;
        }
        // Con la cuenta borrada el alias es nulo, y findFirst no admite nulos.
        List<String> alias = jdbc.queryForList("select c.alias from inscripcion i"
                + " left join cuenta c on c.id = i.cuenta_id where i.id = ?", String.class,
                inscripcionId);
        return alias.isEmpty() ? null : alias.get(0);
    }

    private static JsonNode leer(Object texto) {
        return JsonMapper.shared().readTree((String) texto);
    }
}
