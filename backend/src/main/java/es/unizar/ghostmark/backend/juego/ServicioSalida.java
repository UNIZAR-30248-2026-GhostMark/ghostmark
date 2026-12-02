package es.unizar.ghostmark.backend.juego;

import es.unizar.ghostmark.backend.cuenta.CuentaRepository;
import es.unizar.ghostmark.backend.disputa.DisputaRepository;
import es.unizar.ghostmark.backend.disputa.ServicioArbitraje;
import es.unizar.ghostmark.backend.disputa.ServicioDisputa;
import es.unizar.ghostmark.backend.evento.ServicioEvento;
import es.unizar.ghostmark.backend.inscripcion.InscripcionRepository;
import es.unizar.ghostmark.backend.partida.Partida;
import es.unizar.ghostmark.backend.partida.PartidaNoEncontradaException;
import es.unizar.ghostmark.backend.partida.PartidaRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ServicioSalida {

    static final String ABANDONO = "ABANDONO";
    static final String EXPULSION = "EXPULSION";
    static final String CUENTA_BORRADA = "CUENTA_BORRADA";
    private static final Set<String> FUERA = Set.of("ABANDONADO", "EXPULSADO");

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final InscripcionRepository inscripciones;
    private final JugadorPartidaRepository jugadores;
    private final DisputaRepository disputas;
    private final ServicioDisputa servicioDisputa;
    private final ServicioArbitraje arbitraje;
    private final ServicioAnulacion anulacion;
    private final ServicioEvento eventos;
    private final Clock reloj;

    public ServicioSalida(CuentaRepository cuentas, PartidaRepository partidas,
            InscripcionRepository inscripciones, JugadorPartidaRepository jugadores,
            DisputaRepository disputas, ServicioDisputa servicioDisputa,
            ServicioArbitraje arbitraje, ServicioAnulacion anulacion, ServicioEvento eventos,
            Clock reloj) {
        this.cuentas = cuentas;
        this.partidas = partidas;
        this.inscripciones = inscripciones;
        this.jugadores = jugadores;
        this.disputas = disputas;
        this.servicioDisputa = servicioDisputa;
        this.arbitraje = arbitraje;
        this.anulacion = anulacion;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional
    public void abandonar(UUID cuentaId, UUID partidaId) {
        comprobarCuenta(cuentaId);
        Partida partida = partidas.bloquearPorId(partidaId)
                .orElseThrow(PartidaNoEncontradaException::new);
        UUID inscripcionId = inscripciones.idDeCuentaEnPartida(partidaId, cuentaId)
                .orElseThrow(PartidaNoEncontradaException::new);
        Instant ahora = Instant.now(reloj);
        comprobarEnJuego(partida, ahora);
        comprobarQuePuedeSalir(partidaId, inscripcionId);
        salir(partidaId, inscripcionId, ABANDONO, ahora);
    }

    @Transactional
    public void expulsar(UUID cuentaId, UUID partidaId, NuevaExpulsion peticion) {
        comprobarCuenta(cuentaId);
        Partida partida = partidas.bloquearPorId(partidaId)
                .orElseThrow(PartidaNoEncontradaException::new);
        if (!cuentaId.equals(partida.getMasterId())) {
            if (inscripciones.existe(partidaId, cuentaId)) {
                throw new ErrorJuego(HttpStatus.FORBIDDEN, "NO_ES_MASTER",
                        "Solo el máster puede expulsar");
            }
            throw new PartidaNoEncontradaException();
        }
        final UUID expulsado = inscripcion(peticion);
        Instant ahora = Instant.now(reloj);
        comprobarEnJuego(partida, ahora);
        if (jugadores.obtener(partidaId, expulsado).isEmpty()) {
            throw new PartidaNoEncontradaException();
        }
        if (inscripciones.idDeCuentaEnPartida(partidaId, cuentaId)
                .map(expulsado::equals).orElse(false)) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "ES_MASTER",
                    "El máster no puede expulsarse a sí mismo");
        }
        comprobarQuePuedeSalir(partidaId, expulsado);
        salir(partidaId, expulsado, EXPULSION, ahora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void salirPorCuentaBorrada(UUID partidaId, UUID inscripcionId, Instant ahora) {
        JugadorPartidaRepository.EstadoJugador jugador = jugadores.obtener(partidaId,
                inscripcionId).orElse(null);
        if (jugador == null || FUERA.contains(jugador.estado())
                || ("VIVO".equals(jugador.estado()) && jugadores.contarVivos(partidaId) == 1)) {
            return;
        }
        salir(partidaId, inscripcionId, CUENTA_BORRADA, ahora);
    }

    private void salir(UUID partidaId, UUID inscripcionId, String motivo, Instant ahora) {
        for (DisputaRepository.Fila abierta : disputas.abiertasDe(partidaId, inscripcionId)) {
            cerrarDisputa(partidaId, inscripcionId, abierta.id(), ahora);
        }
        JugadorPartidaRepository.EstadoJugador jugador = jugadores.bloquear(partidaId,
                inscripcionId).orElseThrow(() -> new IllegalStateException("Sin jugador"));
        UUID heredero = null;
        UUID objetivo = null;
        UUID mision = null;
        if ("VIVO".equals(jugador.estado())) {
            heredero = jugadores.cazadorDe(partidaId, inscripcionId)
                    .orElseThrow(() -> new IllegalStateException("Sin cazador"));
            if (!heredero.equals(jugador.objetivoId())) {
                objetivo = jugador.objetivoId();
                mision = jugador.misionId();
            }
            jugadores.heredarSinSumar(partidaId, heredero, objetivo, mision);
        }
        jugadores.sacar(partidaId, inscripcionId,
                EXPULSION.equals(motivo) ? "EXPULSADO" : "ABANDONADO", ahora);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("inscripcionId", inscripcionId.toString());
        if (!EXPULSION.equals(motivo)) {
            datos.put("motivo", ABANDONO.equals(motivo) ? "PROPIO" : CUENTA_BORRADA);
        }
        datos.put("herederoId", texto(heredero));
        datos.put("objetivoHeredadoId", texto(objetivo));
        datos.put("misionHeredadaId", texto(mision));
        eventos.guardar(partidaId,
                EXPULSION.equals(motivo) ? "JUGADOR_EXPULSADO" : "JUGADOR_ABANDONA",
                JsonMapper.shared().writeValueAsString(datos), ahora);
        servicioDisputa.cerrarNegativasSinObjeto(partidaId, ahora);
    }

    private void cerrarDisputa(UUID partidaId, UUID inscripcionId, UUID disputaId,
            Instant ahora) {
        DisputaRepository.Fila disputa = disputas.obtener(partidaId, disputaId, true)
                .orElseThrow();
        if (!"ABIERTA".equals(disputa.estado())) {
            return;
        }
        boolean cazador = inscripcionId.equals(disputa.cazadorId());
        boolean victima = inscripcionId.equals(disputa.victimaId());
        if (!cazador && !victima) {
            arbitraje.reasignarPorSalida(partidaId, disputaId, inscripcionId, ahora);
        } else if ("NEGATIVA".equals(disputa.tipo())) {
            servicioDisputa.cerrarSinObjeto(partidaId, List.of(disputaId), ahora);
        } else if (cazador) {
            arbitraje.resolverPorSalida(partidaId, disputaId, "VICTIMA", ahora);
            anulacion.anular(partidaId, disputa.eventoEliminacionId(), ahora);
        } else {
            arbitraje.resolverPorSalida(partidaId, disputaId, "CAZADOR", ahora);
        }
    }

    private void comprobarQuePuedeSalir(UUID partidaId, UUID inscripcionId) {
        JugadorPartidaRepository.EstadoJugador jugador = jugadores.bloquear(partidaId,
                inscripcionId).orElseThrow(PartidaNoEncontradaException::new);
        if (FUERA.contains(jugador.estado())) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "JUGADOR_FUERA",
                    "El jugador ya no está en la partida");
        }
        if ("VIVO".equals(jugador.estado()) && jugadores.contarVivos(partidaId) == 1) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "ULTIMO_VIVO",
                    "Es el único vivo: la partida se cierra sola al acabar el plazo de disputa");
        }
    }

    private static void comprobarEnJuego(Partida partida, Instant ahora) {
        if (!"EN_JUEGO".equals(partida.getEstado()) || !ahora.isBefore(partida.getFinEn())) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "PARTIDA_NO_EN_JUEGO",
                    "La partida no está en juego");
        }
    }

    private void comprobarCuenta(UUID cuentaId) {
        if (cuentas.bloquearPorId(cuentaId).isEmpty()) {
            throw new ErrorJuego(HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                    "La cuenta no está disponible");
        }
    }

    private static UUID inscripcion(NuevaExpulsion peticion) {
        String id = peticion == null ? null : peticion.inscripcionId();
        if (id != null && id.matches("[0-9a-fA-F-]{36}")) {
            try {
                return UUID.fromString(id);
            } catch (IllegalArgumentException error) {
                throw datosNoValidos();
            }
        }
        throw datosNoValidos();
    }

    private static ErrorJuego datosNoValidos() {
        return new ErrorJuego(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS",
                "Algún campo no cumple sus reglas", Map.of("errores", List.of(Map.of(
                        "campo", "inscripcionId", "mensaje", "Debe ser un id de inscripción"))));
    }

    private static String texto(UUID id) {
        return id == null ? null : id.toString();
    }
}
