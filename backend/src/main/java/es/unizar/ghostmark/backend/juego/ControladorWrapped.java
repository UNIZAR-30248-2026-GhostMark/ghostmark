package es.unizar.ghostmark.backend.juego;

import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ControladorWrapped {

    private final ServicioWrapped wrapped;

    public ControladorWrapped(ServicioWrapped wrapped) {
        this.wrapped = wrapped;
    }

    @GetMapping("/api/v1/partidas/{partidaId}/wrapped")
    public Map<String, Object> obtener(Authentication autenticacion,
            @PathVariable UUID partidaId) {
        return wrapped.obtener(UUID.fromString(autenticacion.getName()), partidaId);
    }
}
