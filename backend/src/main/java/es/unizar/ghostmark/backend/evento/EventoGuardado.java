package es.unizar.ghostmark.backend.evento;

import java.time.Instant;
import java.util.UUID;

public record EventoGuardado(UUID partidaId, String tipo, String datos, Instant ocurrido) {
}
