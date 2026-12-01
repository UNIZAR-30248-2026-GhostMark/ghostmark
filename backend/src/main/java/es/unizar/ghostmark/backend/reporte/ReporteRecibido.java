package es.unizar.ghostmark.backend.reporte;

import java.time.Instant;
import java.util.UUID;

/**
 * Se publica al guardar un reporte, dentro de su transacción y con la fila de la partida
 * bloqueada. Lo escucha el aviso al máster de la 13a (R12-55).
 */
public record ReporteRecibido(UUID partidaId, UUID reporteId, Instant ahora) {
}
