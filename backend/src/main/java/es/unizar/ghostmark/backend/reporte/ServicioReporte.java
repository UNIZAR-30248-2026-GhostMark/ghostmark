package es.unizar.ghostmark.backend.reporte;

import es.unizar.ghostmark.backend.cuenta.CuentaRepository;
import es.unizar.ghostmark.backend.inscripcion.InscripcionRepository;
import es.unizar.ghostmark.backend.juego.ErrorJuego;
import es.unizar.ghostmark.backend.partida.NoEsMasterException;
import es.unizar.ghostmark.backend.partida.Partida;
import es.unizar.ghostmark.backend.partida.PartidaNoEncontradaException;
import es.unizar.ghostmark.backend.partida.PartidaRepository;
import es.unizar.ghostmark.backend.sesion.DatosNoValidosException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioReporte {

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final InscripcionRepository inscripciones;
    private final ReporteRepository reportes;
    private final ApplicationEventPublisher publicador;
    private final Clock reloj;

    public ServicioReporte(CuentaRepository cuentas, PartidaRepository partidas,
            InscripcionRepository inscripciones, ReporteRepository reportes,
            ApplicationEventPublisher publicador, Clock reloj) {
        this.cuentas = cuentas;
        this.partidas = partidas;
        this.inscripciones = inscripciones;
        this.reportes = reportes;
        this.publicador = publicador;
        this.reloj = reloj;
    }

    @Transactional
    public Reporte reportar(UUID cuentaId, UUID partidaId, NuevoReporte peticion) {
        Partida partida = bloquearPartida(cuentaId, partidaId);
        UUID autor = inscripciones.idDe(partidaId, cuentaId)
                .orElseThrow(PartidaNoEncontradaException::new);
        if (!"EN_JUEGO".equals(partida.getEstado())) {
            throw conflicto("PARTIDA_NO_EN_JUEGO", "La partida no está en juego");
        }

        final String texto = textoValido(peticion.texto());
        String tipo = peticion.tipo();
        UUID reportado = null;
        UUID mision = null;
        if ("MISION".equals(tipo)) {
            mision = reportes.misionActual(partidaId, autor)
                    .orElseThrow(() -> conflicto("SIN_MISION",
                            "No tienes una misión que reportar"));
        } else if ("JUGADOR".equals(tipo)) {
            reportado = jugadorReportado(partidaId, autor, peticion.inscripcionId());
        } else {
            throw new DatosNoValidosException(Map.of("tipo", "Debe ser MISION o JUGADOR"));
        }
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        Reporte reporte = reportes.guardar(partidaId, autor, tipo, reportado, mision, texto,
                ahora);
        publicador.publishEvent(new ReporteRecibido(partidaId, reporte.id(), ahora.toInstant()));
        return reporte;
    }

    @Transactional
    public List<Reporte> listar(UUID cuentaId, UUID partidaId) {
        comprobarMaster(cuentaId, partidaId);
        return reportes.listar(partidaId);
    }

    @Transactional
    public void marcarVistos(UUID cuentaId, UUID partidaId) {
        comprobarMaster(cuentaId, partidaId);
        reportes.marcarVistos(partidaId, OffsetDateTime.now(reloj));
    }

    private Partida bloquearPartida(UUID cuentaId, UUID partidaId) {
        if (cuentas.bloquearPorId(cuentaId).isEmpty()) {
            throw new ErrorJuego(HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                    "La cuenta no está disponible");
        }
        return partidas.bloquearPorId(partidaId).orElseThrow(PartidaNoEncontradaException::new);
    }

    private void comprobarMaster(UUID cuentaId, UUID partidaId) {
        Partida partida = bloquearPartida(cuentaId, partidaId);
        if (cuentaId.equals(partida.getMasterId())) {
            return;
        }
        if (!inscripciones.existe(partidaId, cuentaId)) {
            throw new PartidaNoEncontradaException();
        }
        throw new NoEsMasterException();
    }

    private UUID jugadorReportado(UUID partidaId, UUID autor, UUID reportado) {
        if (reportado == null || autor.equals(reportado)) {
            throw reportadoNoValido();
        }
        boolean esMaster = reportes.esMaster(partidaId, reportado)
                .orElseThrow(ServicioReporte::reportadoNoValido);
        if (esMaster) {
            throw conflicto("ES_MASTER", "No puedes reportar al máster");
        }
        return reportado;
    }

    private static DatosNoValidosException reportadoNoValido() {
        return new DatosNoValidosException(
                Map.of("inscripcionId", "Debe ser otro jugador de la partida"));
    }

    private static String textoValido(String entrada) {
        String texto = entrada == null ? "" : entrada.strip();
        if (texto.isEmpty() || texto.codePointCount(0, texto.length()) > 280) {
            throw new DatosNoValidosException(
                    Map.of("texto", "Debe tener entre 1 y 280 caracteres"));
        }
        return texto;
    }

    private static ErrorJuego conflicto(String codigo, String mensaje) {
        return new ErrorJuego(HttpStatus.CONFLICT, codigo, mensaje);
    }
}
