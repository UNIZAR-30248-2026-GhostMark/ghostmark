package es.unizar.ghostmark.backend.aviso;

import es.unizar.ghostmark.backend.juego.HorarioLectivo;
import es.unizar.ghostmark.backend.juego.NoDisponible;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TareaAvisos {

    private static final Logger LOG = LoggerFactory.getLogger(TareaAvisos.class);
    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final int MINUTOS_TRAMO = 30;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Locale ESPANOL = Locale.forLanguageTag("es-ES");

    private final JdbcTemplate jdbc;
    private final ServicioAvisos avisos;
    private final HorarioLectivo horario;
    private final Clock reloj;

    public TareaAvisos(JdbcTemplate jdbc, ServicioAvisos avisos, HorarioLectivo horario,
            Clock reloj) {
        this.jdbc = jdbc;
        this.avisos = avisos;
        this.horario = horario;
        this.reloj = reloj;
    }

    @Scheduled(cron = "0 * * * * *")
    public void revisarAhora() {
        revisar(Instant.now(reloj));
    }

    public void revisar(Instant ahora) {
        try {
            plazos(ahora);
            if (ahora.atZone(ZONA).getMinute() % MINUTOS_TRAMO == 0) {
                disponibilidad(ahora);
            }
        } catch (RuntimeException error) {
            LOG.warn("No se han podido revisar los avisos programados: {}", error.getMessage());
        }
    }

    private void plazos(Instant ahora) {
        List<Map<String, Object>> disputas = jdbc.queryForList("select d.id, d.partida_id,"
                        + " d.arbitro_id from disputa d join partida p on p.id = d.partida_id"
                        + " where d.estado = 'ABIERTA' and p.estado = 'EN_JUEGO'"
                        + " and d.plazo_hasta > ? and d.plazo_hasta <= ?"
                        + " and d.plazo_avisado is distinct from d.plazo_hasta order by d.id",
                fecha(ahora), fecha(ahora.plus(1, ChronoUnit.HOURS)));
        for (Map<String, Object> disputa : disputas) {
            if (jdbc.update("update disputa set plazo_avisado = plazo_hasta where id = ?"
                    + " and plazo_avisado is distinct from plazo_hasta", disputa.get("id")) == 0) {
                continue;
            }
            UUID partida = (UUID) disputa.get("partida_id");
            UUID arbitro = (UUID) disputa.get("arbitro_id");
            avisos.avisar(arbitro == null ? avisos.master(partida)
                            : avisos.dentro(List.of(arbitro)), partida, (UUID) disputa.get("id"),
                    "PLAZO_DISPUTA_PROXIMO", "Una disputa está a punto de vencer",
                    "Queda 1 hora para resolver una disputa en " + avisos.nombre(partida) + ".");
        }
    }

    private void disponibilidad(Instant ahora) {
        List<Map<String, Object>> cazadores = jdbc.queryForList("select jp.partida_id,"
                        + " jp.inscripcion_id, jp.objetivo_id from jugador_partida jp"
                        + " join partida p on p.id = jp.partida_id"
                        + " where p.estado = 'EN_JUEGO' and p.fin_en > ? and jp.estado = 'VIVO'"
                        + " and jp.objetivo_id is not null order by jp.inscripcion_id",
                fecha(ahora));
        for (Map<String, Object> fila : cazadores) {
            final UUID partida = (UUID) fila.get("partida_id");
            final UUID cazador = (UUID) fila.get("inscripcion_id");
            final UUID objetivo = (UUID) fila.get("objetivo_id");
            Optional<NoDisponible> antes = horario.objetivoEnClase(objetivo,
                    ahora.minus(1, ChronoUnit.MINUTES));
            Optional<NoDisponible> despues = horario.objetivoEnClase(objetivo, ahora);
            if (antes.isPresent() == despues.isPresent()) {
                continue;
            }
            if (despues.isPresent()) {
                avisos.avisar(avisos.dentro(List.of(cazador)), partida, null,
                        "OBJETIVO_NO_DISPONIBLE", "Tu objetivo no está disponible",
                        "Vuelve a estar disponible " + cuando(ahora,
                                despues.get().disponibleEn()) + ".");
            } else {
                avisos.avisar(avisos.dentro(List.of(cazador)), partida, null,
                        "OBJETIVO_DISPONIBLE", "Tu objetivo ya está disponible",
                        "Ya puedes ir a por tu objetivo en " + avisos.nombre(partida) + ".");
            }
        }
    }

    static String cuando(Instant ahora, Instant disponible) {
        ZonedDateTime local = disponible.atZone(ZONA);
        String hora = "a las " + local.format(HORA);
        if (local.toLocalDate().equals(ahora.atZone(ZONA).toLocalDate())) {
            return hora;
        }
        return "el " + local.getDayOfWeek().getDisplayName(TextStyle.FULL, ESPANOL) + " " + hora;
    }

    private static OffsetDateTime fecha(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }
}
