package es.unizar.ghostmark.backend.reporte;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/partidas/{partidaId}/reportes")
public class ControladorReporte {

    private final ServicioReporte servicio;

    public ControladorReporte(ServicioReporte servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Reporte reportar(Authentication autenticacion, @PathVariable UUID partidaId,
            @RequestBody NuevoReporte peticion) {
        return servicio.reportar(UUID.fromString(autenticacion.getName()), partidaId, peticion);
    }

    @GetMapping
    public List<Reporte> listar(Authentication autenticacion, @PathVariable UUID partidaId) {
        return servicio.listar(UUID.fromString(autenticacion.getName()), partidaId);
    }

    @PostMapping("/vistos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marcarVistos(Authentication autenticacion, @PathVariable UUID partidaId) {
        servicio.marcarVistos(UUID.fromString(autenticacion.getName()), partidaId);
    }
}
