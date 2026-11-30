package es.unizar.ghostmark.backend.juego;

import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/partidas/{partidaId}")
public class ControladorSalida {

    private final ServicioSalida salida;

    public ControladorSalida(ServicioSalida salida) {
        this.salida = salida;
    }

    @PostMapping("/abandono")
    public ResponseEntity<Void> abandonar(Authentication autenticacion,
            @PathVariable UUID partidaId) {
        salida.abandonar(UUID.fromString(autenticacion.getName()), partidaId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/expulsiones")
    public ResponseEntity<Void> expulsar(Authentication autenticacion,
            @PathVariable UUID partidaId, @RequestBody NuevaExpulsion peticion) {
        salida.expulsar(UUID.fromString(autenticacion.getName()), partidaId, peticion);
        return ResponseEntity.noContent().build();
    }
}
