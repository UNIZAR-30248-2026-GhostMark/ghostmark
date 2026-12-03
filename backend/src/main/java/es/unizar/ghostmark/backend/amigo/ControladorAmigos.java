package es.unizar.ghostmark.backend.amigo;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ControladorAmigos {

    private final ServicioAmigos amigos;
    private final Clock reloj;

    public ControladorAmigos(ServicioAmigos amigos, Clock reloj) {
        this.amigos = amigos;
        this.reloj = reloj;
    }

    @GetMapping("/cuentas/yo/amigos")
    public List<Map<String, Object>> listar(Authentication autenticacion) {
        return amigos.listar(cuenta(autenticacion));
    }

    @PostMapping("/cuentas/yo/amigos")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> anadir(Authentication autenticacion,
            @RequestBody NuevoAmigo cuerpo) {
        return amigos.anadir(cuenta(autenticacion), cuerpo, Instant.now(reloj));
    }

    @DeleteMapping("/cuentas/yo/amigos/{alias}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitar(Authentication autenticacion, @PathVariable String alias) {
        amigos.quitar(cuenta(autenticacion), alias);
    }

    @GetMapping("/cuentas/yo/invitaciones")
    public List<Map<String, Object>> bandeja(Authentication autenticacion) {
        return amigos.bandeja(cuenta(autenticacion), Instant.now(reloj));
    }

    @PostMapping("/partidas/{partidaId}/invitaciones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void invitar(Authentication autenticacion, @PathVariable UUID partidaId,
            @RequestBody NuevasInvitaciones cuerpo) {
        amigos.invitar(cuenta(autenticacion), partidaId, cuerpo, Instant.now(reloj));
    }

    private static UUID cuenta(Authentication autenticacion) {
        return UUID.fromString(autenticacion.getName());
    }
}
