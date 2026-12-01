package es.unizar.ghostmark.backend.aviso;

import java.util.Map;

public record MensajeAviso(String token, String titulo, String texto, Map<String, String> datos) {
}
