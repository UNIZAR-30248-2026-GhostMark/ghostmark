package es.unizar.ghostmark.backend.juego;

import es.unizar.ghostmark.backend.partida.PartidaRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TareaCierre {

    private static final Logger LOG = LoggerFactory.getLogger(TareaCierre.class);

    private final PartidaRepository partidas;
    private final ServicioCierre cierre;
    private final Clock reloj;

    public TareaCierre(PartidaRepository partidas, ServicioCierre cierre, Clock reloj) {
        this.partidas = partidas;
        this.cierre = cierre;
        this.reloj = reloj;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void revisarAhora() {
        revisar(Instant.now(reloj));
    }

    public void revisar(Instant ahora) {
        for (UUID partidaId : partidas.pendientesDeCerrar(ahora)) {
            intentar(partidaId, () -> cierre.aplicarCierre(partidaId, ahora));
        }
        for (UUID partidaId : partidas.cerradasSinResumen()) {
            intentar(partidaId, () -> cierre.resumirCerrada(partidaId));
        }
    }

    /** Si una partida falla, las demás siguen; la que falla se reintenta al minuto siguiente. */
    private static void intentar(UUID partidaId, Runnable operacion) {
        try {
            operacion.run();
        } catch (RuntimeException error) {
            LOG.error("No se ha podido cerrar o resumir la partida {}", partidaId, error);
        }
    }
}
