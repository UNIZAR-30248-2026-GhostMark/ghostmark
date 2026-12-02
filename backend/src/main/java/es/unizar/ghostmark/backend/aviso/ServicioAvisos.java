package es.unizar.ghostmark.backend.aviso;

import es.unizar.ghostmark.backend.evento.EventoGuardado;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ServicioAvisos {

    private static final Logger LOG = LoggerFactory.getLogger(ServicioAvisos.class);
    private static final String DENTRO = " and coalesce(jp.estado, '') not in"
            + " ('ABANDONADO', 'EXPULSADO')";

    private final JdbcTemplate jdbc;
    private final DispositivoRepository dispositivos;
    private final EnviadorAvisos enviador;

    public ServicioAvisos(JdbcTemplate jdbc, DispositivoRepository dispositivos,
            EnviadorAvisos enviador) {
        this.jdbc = jdbc;
        this.dispositivos = dispositivos;
        this.enviador = enviador;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alGuardar(EventoGuardado evento) {
        try {
            avisarDe(evento);
        } catch (RuntimeException error) {
            LOG.warn("No se han podido preparar los avisos de {}: {}", evento.tipo(),
                    error.getMessage());
        }
    }

    public void reporteRecibido(UUID partidaId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            avisarReporte(partidaId);
                        }
                    });
        } else {
            avisarReporte(partidaId);
        }
    }

    private void avisarReporte(UUID partidaId) {
        avisar(master(partidaId), partidaId, null, "REPORTE_RECIBIDO", "Reporte recibido",
                "Han enviado un reporte en " + nombre(partidaId) + ".");
    }

    private void avisarDe(EventoGuardado evento) {
        final UUID partida = evento.partidaId();
        final JsonNode datos = JsonMapper.shared().readTree(evento.datos());
        switch (evento.tipo()) {
            case "PARTIDA_ARRANCADA" -> avisar(todos(partida), partida, null,
                    "PARTIDA_ARRANCADA", "La partida ha empezado",
                    nombre(partida) + " ya está en juego. Mira tu objetivo y tu misión.");
            case "PARTIDA_CANCELADA" -> avisar(todos(partida), partida, null,
                    "PARTIDA_CANCELADA", "Partida cancelada", nombre(partida)
                            + motivoCancelacion(datos.path("motivo").stringValue()));
            case "DISPUTA_ABIERTA" -> abierta(partida, datos);
            case "DISPUTA_ARBITRO_SORTEADO" -> sorteado(partida, datos);
            case "DISPUTA_RESUELTA" -> resuelta(partida, datos);
            case "ELIMINACION_ANULADA" -> anulada(partida, datos);
            case "MISIONES_GENERADAS" -> {
                if (!datos.path("misionIds").isEmpty()) {
                    avisar(master(partida), partida, null, "MISIONES_IA_PENDIENTES",
                            "Misiones pendientes de aprobar", "Las misiones de la IA de "
                                    + nombre(partida) + " esperan tu revisión.");
                }
            }
            case "JUGADOR_EXPULSADO" -> avisar(cuentas(List.of(id(datos, "inscripcionId")),
                    ""), partida, null, "JUGADOR_EXPULSADO", "Te han expulsado",
                    "El máster te ha expulsado de " + nombre(partida) + ".");
            case "PARTIDA_CERRADA" -> avisar(todos(partida), partida, null, "PARTIDA_CERRADA",
                    "Partida terminada", nombre(partida)
                            + " ha terminado. Ya puedes ver el resultado y tu Wrapped.");
            default -> {
            }
        }
    }

    private static String motivoCancelacion(String motivo) {
        if ("POCOS_JUGADORES".equals(motivo)) {
            return " se ha cancelado por falta de jugadores.";
        }
        if ("MASTER_SIN_CUENTA".equals(motivo)) {
            return " se ha cancelado porque el máster ha borrado su cuenta.";
        }
        return " se ha cancelado.";
    }

    private void sorteado(UUID partida, JsonNode datos) {
        UUID disputa = id(datos, "disputaId");
        UUID arbitro = id(datos, "arbitroId");
        if (arbitro == null) {
            avisar(master(partida), partida, disputa, "DISPUTA_PENDIENTE_MASTER",
                    "Disputa pendiente de resolver", "Nadie más puede arbitrar una disputa en "
                            + nombre(partida) + ": te toca a ti.");
        } else {
            avisar(dentro(List.of(arbitro)), partida, disputa, "DISPUTA_ARBITRO_SORTEADO",
                    "Te toca arbitrar una disputa",
                    "Te toca arbitrar una disputa en " + nombre(partida) + ".");
        }
    }

    private void abierta(UUID partida, JsonNode datos) {
        UUID disputa = id(datos, "disputaId");
        if ("ELIMINACION".equals(datos.path("tipo").stringValue())) {
            avisar(dentro(List.of(id(datos, "cazadorId"))), partida, disputa,
                    "DISPUTA_BLOQUEA_CAZADOR", "Estás bloqueado por una disputa",
                    "Han disputado una de tus eliminaciones en "
                            + nombre(partida) + ". No puedes eliminar hasta que se resuelva.");
        }
        avisar(master(partida), partida, disputa, "DISPUTA_PENDIENTE_MASTER",
                "Disputa pendiente de resolver",
                "Hay una disputa nueva en " + nombre(partida) + ".");
    }

    private void resuelta(UUID partida, JsonNode datos) {
        UUID disputa = id(datos, "disputaId");
        Map<String, Object> fila = jdbc.queryForMap("select tipo, cazador_id, victima_id"
                + " from disputa where id = ?", disputa);
        UUID cazador = (UUID) fila.get("cazador_id");
        boolean puede = "ELIMINACION".equals(fila.get("tipo"))
                && jdbc.queryForObject("select count(*) from disputa where partida_id = ?"
                        + " and cazador_id = ? and tipo = 'ELIMINACION' and estado = 'ABIERTA'",
                Integer.class, partida, cazador) == 0;
        String nombre = nombre(partida);
        if ("RESUELTA".equals(datos.path("estado").stringValue())) {
            avisar(dentro(List.of((UUID) fila.get("victima_id"))), partida, disputa,
                    "DISPUTA_RESUELTA", "Disputa resuelta",
                    "Se ha resuelto una disputa en " + nombre + ".");
            avisar(dentro(List.of(cazador)), partida, disputa, "DISPUTA_RESUELTA",
                    "Disputa resuelta", "Se ha resuelto una disputa en " + nombre + "."
                            + (puede ? " Ya puedes volver a eliminar." : ""));
        } else if (puede) {
            avisar(dentro(List.of(cazador)), partida, disputa, "CAZADOR_PUEDE_ELIMINAR",
                    "Ya puedes eliminar", "Ya no tienes disputas abiertas en " + nombre + ".");
        }
    }

    private void anulada(UUID partida, JsonNode datos) {
        List<UUID> orden = ids(datos.path("orden"));
        Set<UUID> cambiados = new LinkedHashSet<>();
        for (UUID revivido : ids(datos.path("revividos"))) {
            cambiados.add(revivido);
            int posicion = orden.indexOf(revivido);
            if (posicion >= 0) {
                cambiados.add(orden.get((posicion + orden.size() - 1) % orden.size()));
            }
        }
        for (JsonNode nueva : datos.path("misiones")) {
            cambiados.add(id(nueva, "inscripcionId"));
        }
        avisar(cuentas(cambiados, " and jp.estado = 'VIVO'"), partida, null,
                "OBJETIVO_O_MISION_CAMBIADA", "Tu objetivo o tu misión han cambiado",
                "Mira tu carta en " + nombre(partida) + ".");
    }

    void avisar(Collection<UUID> cuentas, UUID partida, UUID disputa, String tipo,
            String titulo, String texto) {
        List<String> tokens = dispositivos.tokensDe(new LinkedHashSet<>(cuentas));
        if (tokens.isEmpty()) {
            return;
        }
        Map<String, String> datos = new LinkedHashMap<>();
        datos.put("tipo", tipo);
        datos.put("partidaId", partida.toString());
        if (disputa != null) {
            datos.put("disputaId", disputa.toString());
        }
        List<MensajeAviso> mensajes = new ArrayList<>();
        for (String token : tokens) {
            mensajes.add(new MensajeAviso(token, titulo, texto, Map.copyOf(datos)));
        }
        enviador.enviar(mensajes);
    }

    String nombre(UUID partida) {
        return jdbc.queryForObject("select nombre from partida where id = ?", String.class,
                partida);
    }

    List<UUID> master(UUID partida) {
        return jdbc.queryForList("select master_id from partida where id = ?"
                + " and master_id is not null", UUID.class, partida);
    }

    List<UUID> dentro(Collection<UUID> inscripciones) {
        return cuentas(inscripciones, DENTRO);
    }

    private List<UUID> todos(UUID partida) {
        List<UUID> cuentas = new ArrayList<>(jdbc.queryForList("select cuenta_id"
                + " from inscripcion where partida_id = ? and cuenta_id is not null",
                UUID.class, partida));
        cuentas.addAll(master(partida));
        return cuentas;
    }

    private List<UUID> cuentas(Collection<UUID> inscripciones, String condicion) {
        List<UUID> ids = inscripciones.stream().filter(id -> id != null).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.queryForList("select i.cuenta_id from inscripcion i"
                        + " left join jugador_partida jp on jp.inscripcion_id = i.id"
                        + " where i.id = any(?) and i.cuenta_id is not null" + condicion,
                UUID.class, (Object) ids.toArray(UUID[]::new));
    }

    private static List<UUID> ids(JsonNode lista) {
        List<UUID> ids = new ArrayList<>();
        for (JsonNode valor : lista) {
            ids.add(UUID.fromString(valor.stringValue()));
        }
        return ids;
    }

    private static UUID id(JsonNode datos, String campo) {
        JsonNode valor = datos.path(campo);
        return valor.isString() ? UUID.fromString(valor.stringValue()) : null;
    }
}
