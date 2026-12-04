package es.unizar.ghostmark.backend.reporte;

import java.time.Instant;
import java.util.UUID;

public record Reporte(UUID id, String tipo, String aliasAutor, String aliasReportado,
        String mision, String origenMision, String texto, Instant creadoEn, boolean visto) {
}
