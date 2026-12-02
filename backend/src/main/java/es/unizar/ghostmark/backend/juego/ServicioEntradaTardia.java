package es.unizar.ghostmark.backend.juego;

import es.unizar.ghostmark.backend.disputa.DisputaRepository;
import es.unizar.ghostmark.backend.disputa.ServicioDisputa;
import es.unizar.ghostmark.backend.evento.ServicioEvento;
import es.unizar.ghostmark.backend.partida.Partida;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioEntradaTardia {

    private static final int MINIMO_VIVOS = 2;

    private final JdbcTemplate jdbc;
    private final JugadorPartidaRepository jugadores;
    private final CartaRepository cartas;
    private final ServicioEvento eventos;
    private final DisputaRepository disputas;
    private final ServicioDisputa servicioDisputa;
    private final SecureRandom aleatorio = new SecureRandom();

    public ServicioEntradaTardia(JdbcTemplate jdbc, JugadorPartidaRepository jugadores,
            CartaRepository cartas, ServicioEvento eventos, DisputaRepository disputas,
            ServicioDisputa servicioDisputa) {
        this.jdbc = jdbc;
        this.jugadores = jugadores;
        this.cartas = cartas;
        this.eventos = eventos;
        this.disputas = disputas;
        this.servicioDisputa = servicioDisputa;
    }

    public boolean admite(Partida partida, Instant ahora) {
        if ("EN_INSCRIPCION".equals(partida.getEstado())) {
            return ahora.isBefore(partida.getInicioEn());
        }
        return "EN_JUEGO".equals(partida.getEstado()) && partida.isEntradasTardias()
                && ahora.isBefore(partida.getFinEn())
                && jugadores.contarVivos(partida.getId()) >= MINIMO_VIVOS;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void entrar(UUID partidaId, UUID inscripcionId, Instant ahora) {
        List<UUID> vivos = jdbc.queryForList("select inscripcion_id from jugador_partida"
                + " where partida_id = ? and estado = 'VIVO' order by inscripcion_id for update",
                UUID.class, partidaId);
        // R12-97: quien tiene abierta una disputa por negativa sigue persiguiendo a su objetivo.
        List<UUID> sinNegativa = vivos.stream().filter(id -> !disputas.negativaAbierta(id))
                .toList();
        List<UUID> candidatos = sinNegativa.isEmpty() ? vivos : sinNegativa;
        UUID cazador = candidatos.get(aleatorio.nextInt(candidatos.size()));
        UUID objetivo = jdbc.queryForObject("select objetivo_id from jugador_partida"
                + " where partida_id = ? and inscripcion_id = ?", UUID.class, partidaId,
                cazador);
        UUID mision = mision(partidaId);
        jugadores.crearTardio(partidaId, inscripcionId, objetivo, mision);
        jdbc.update("update jugador_partida set objetivo_id = ?"
                + " where partida_id = ? and inscripcion_id = ?", inscripcionId, partidaId,
                cazador);
        eventos.guardar(partidaId, "JUGADOR_ENTRA_TARDE", "{\"inscripcionId\":\""
                + inscripcionId + "\",\"cazadorId\":\"" + cazador + "\",\"objetivoId\":\""
                + objetivo + "\",\"misionId\":\"" + mision + "\"}", ahora);
        if (sinNegativa.isEmpty()) {
            servicioDisputa.cerrarNegativasSinObjeto(partidaId, ahora);
        }
    }

    private UUID mision(UUID partidaId) {
        List<UUID> biblioteca = cartas.misionesActivas();
        if (biblioteca.isEmpty()) {
            throw new IllegalStateException("No hay misiones activas en la biblioteca");
        }
        List<UUID> ocupadas = jdbc.queryForList("select mision_id from jugador_partida"
                + " where partida_id = ? and estado = 'VIVO' and mision_id is not null",
                UUID.class, partidaId);
        List<UUID> libres = biblioteca.stream().filter(id -> !ocupadas.contains(id)).toList();
        List<UUID> candidatas = libres.isEmpty() ? biblioteca : libres;
        return candidatas.get(aleatorio.nextInt(candidatas.size()));
    }
}
