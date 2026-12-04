package es.unizar.ghostmark.backend.reporte;

import java.util.UUID;

public record NuevoReporte(String tipo, UUID inscripcionId, String texto) {
}
