package es.unizar.ghostmark.backend.juego;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ServicioResumen {

    private static final int HORAS_FRANJA = 2;

    private final JdbcTemplate jdbc;

    public ServicioResumen(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Jugador(UUID id, String estado, Instant eliminadoEn, Instant salidaEn) {
    }

    record Fila(UUID id, String estado, int eliminaciones, long segundosVivo, boolean fuera) {
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean resumido(UUID partidaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1"
                + " from resumen_partida where partida_id = ?)", Boolean.class, partidaId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void resumir(UUID partidaId) {
        if (resumido(partidaId)) {
            return;
        }
        CalculoWrapped calculo = new CalculoWrapped(jdbc.query("select id, tipo,"
                        + " datos::text as datos, ocurrido_en from evento where partida_id = ?"
                        + " order by secuencia",
                (fila, numero) -> new CalculoWrapped.Evento(fila.getObject("id", UUID.class),
                        fila.getString("tipo"),
                        JsonMapper.shared().readTree(fila.getString("datos")),
                        fila.getObject("ocurrido_en", OffsetDateTime.class).toInstant()),
                partidaId));
        if (calculo.inicio() == null || calculo.cierre() == null) {
            return;
        }
        List<Fila> filas = filas(partidaId, calculo);
        List<Map<String, Object>> clasificacion = clasificar(filas, calculo.ganadores());
        Map<UUID, Integer> puestos = new LinkedHashMap<>();
        for (Map<String, Object> puesto : clasificacion) {
            puestos.put(UUID.fromString((String) puesto.get("inscripcionId")),
                    (Integer) puesto.get("puesto"));
        }
        guardarResumen(partidaId, calculo, filas.size(), clasificacion);
        for (Fila fila : filas) {
            jdbc.update("insert into wrapped_jugador (inscripcion_id, partida_id, puesto,"
                            + " eliminaciones, estado_final, segundos_vivo, misiones)"
                            + " values (?, ?, ?, ?, ?, ?, ?::jsonb)",
                    fila.id(), partidaId, puestos.get(fila.id()), fila.eliminaciones(),
                    fila.estado(), (int) fila.segundosVivo(),
                    json(calculo.misionesDe(fila.id()).stream().map(this::texto).toList()));
        }
        jdbc.update("insert into reporte_biblioteca (id, mision_id, texto, creado_en)"
                + " select r.id, r.mision_id, r.texto, r.creado_en from reporte r"
                + " join mision m on m.id = r.mision_id where r.partida_id = ?"
                + " and r.tipo = 'MISION' and m.partida_id is null", partidaId);
        borrar(partidaId);
    }

    private List<Fila> filas(UUID partidaId, CalculoWrapped calculo) {
        List<Jugador> jugadores = jdbc.query("select inscripcion_id, estado, eliminado_en,"
                        + " salida_en from jugador_partida where partida_id = ?"
                        + " order by inscripcion_id",
                (fila, numero) -> new Jugador(fila.getObject("inscripcion_id", UUID.class),
                        fila.getString("estado"),
                        instante(fila.getObject("eliminado_en", OffsetDateTime.class)),
                        instante(fila.getObject("salida_en", OffsetDateTime.class))),
                partidaId);
        List<Fila> filas = new ArrayList<>();
        for (Jugador jugador : jugadores) {
            Instant fin = calculo.cierre();
            // A quien ya se fue le pueden haber anulado su eliminación (R12-95): no cuenta.
            if (jugador.eliminadoEn() != null && calculo.murio(jugador.id())) {
                fin = jugador.eliminadoEn();
            } else if (jugador.salidaEn() != null) {
                fin = jugador.salidaEn();
            }
            filas.add(new Fila(jugador.id(), jugador.estado(),
                    calculo.eliminacionesDe(jugador.id()),
                    Math.max(0, Duration.between(calculo.entradaDe(jugador.id()), fin).toSeconds()),
                    JugadorPartidaRepository.fuera(jugador.estado())));
        }
        return filas;
    }

    static List<Map<String, Object>> clasificar(List<Fila> filas, List<UUID> ganadores) {
        List<Map<String, Object>> clasificacion = new ArrayList<>();
        for (UUID ganador : ganadores) {
            filas.stream().filter(fila -> fila.id().equals(ganador)).findFirst()
                    .ifPresent(fila -> clasificacion.add(puesto(fila, 1)));
        }
        List<Fila> resto = new ArrayList<>(filas.stream()
                .filter(fila -> !ganadores.contains(fila.id())).toList());
        resto.sort(Comparator.comparing(Fila::fuera)
                .thenComparing(Comparator.comparingInt(Fila::eliminaciones).reversed())
                .thenComparing(Comparator.comparingLong(Fila::segundosVivo).reversed()));
        Fila anterior = null;
        int puesto = clasificacion.size();
        for (int i = 0; i < resto.size(); i++) {
            Fila fila = resto.get(i);
            if (anterior == null || anterior.fuera() != fila.fuera()
                    || anterior.eliminaciones() != fila.eliminaciones()
                    || anterior.segundosVivo() != fila.segundosVivo()) {
                puesto = ganadores.size() + i + 1;
            }
            clasificacion.add(puesto(fila, puesto));
            anterior = fila;
        }
        return clasificacion;
    }

    private static Map<String, Object> puesto(Fila fila, int puesto) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("inscripcionId", fila.id().toString());
        datos.put("puesto", puesto);
        datos.put("eliminaciones", fila.eliminaciones());
        return datos;
    }

    private void guardarResumen(UUID partidaId, CalculoWrapped calculo, int numJugadores,
            List<Map<String, Object>> clasificacion) {
        List<Map<String, Object>> ganadores = new ArrayList<>();
        for (UUID ganador : calculo.ganadores()) {
            ganadores.add(Map.of("inscripcionId", ganador.toString(),
                    "eliminaciones", calculo.eliminacionesDe(ganador)));
        }
        Map<String, Object> historias = new LinkedHashMap<>();
        CalculoWrapped.Muerte rapida = calculo.masRapida();
        historias.put("masRapida", rapida == null ? null : Map.of(
                "cazadorId", rapida.cazador().toString(),
                "victimaId", rapida.victima().toString(), "segundos", rapida.segundos()));
        UUID dificil = calculo.misionMasDificil();
        historias.put("misionMasDificil", dificil == null ? null : Map.of(
                "texto", texto(dificil), "veces", calculo.vecesDe(dificil)));
        historias.put("datoCurioso", datoCurioso(calculo.muertes()));
        jdbc.update("insert into resumen_partida (partida_id, resultado, motivo, ganadores,"
                        + " cerrada_en, cifras, historias, clasificacion)"
                        + " values (?, ?, ?, ?::jsonb, ?, ?::jsonb, ?::jsonb, ?::jsonb)",
                partidaId, calculo.resultado(), calculo.motivo(), json(ganadores),
                OffsetDateTime.ofInstant(calculo.cierre(), ZoneOffset.UTC),
                json(calculo.cifras(numJugadores)), json(historias), json(clasificacion));
    }

    static Map<String, Object> datoCurioso(List<CalculoWrapped.Muerte> muertes) {
        if (muertes.size() < 2) {
            return null;
        }
        int[] porFranja = new int[24 / HORAS_FRANJA];
        for (CalculoWrapped.Muerte muerte : muertes) {
            porFranja[muerte.ocurrido().atZone(HorarioLectivo.ZONA).getHour() / HORAS_FRANJA]++;
        }
        int mejor = 0;
        for (int i = 1; i < porFranja.length; i++) {
            if (porFranja[i] > porFranja[mejor]) {
                mejor = i;
            }
        }
        Map<String, Object> dato = new LinkedHashMap<>();
        dato.put("desde", hora(mejor * HORAS_FRANJA));
        dato.put("hasta", hora((mejor + 1) * HORAS_FRANJA % 24));
        dato.put("porcentaje", Math.round(porFranja[mejor] * 100f / muertes.size()));
        return dato;
    }

    private static String hora(int hora) {
        return String.format(Locale.ROOT, "%02d:00", hora);
    }

    private void borrar(UUID partidaId) {
        jdbc.update("delete from reporte where partida_id = ?", partidaId);
        jdbc.update("delete from disputa where partida_id = ?", partidaId);
        jdbc.update("delete from codigo_emitido where partida_id = ?", partidaId);
        jdbc.update("delete from jugador_partida where partida_id = ?", partidaId);
        jdbc.update("delete from evento where partida_id = ?", partidaId);
        jdbc.update("delete from zona_segura where partida_id = ?", partidaId);
        jdbc.update("delete from franja_horario_inscripcion where inscripcion_id in"
                + " (select id from inscripcion where partida_id = ?)", partidaId);
        jdbc.update("delete from mision where partida_id = ?", partidaId);
    }

    private String texto(UUID misionId) {
        return jdbc.queryForList("select texto from mision where id = ?", String.class,
                misionId).stream().findFirst().orElse(null);
    }

    private static String json(Object valor) {
        return JsonMapper.shared().writeValueAsString(valor);
    }

    private static Instant instante(OffsetDateTime valor) {
        return valor == null ? null : valor.toInstant();
    }
}
