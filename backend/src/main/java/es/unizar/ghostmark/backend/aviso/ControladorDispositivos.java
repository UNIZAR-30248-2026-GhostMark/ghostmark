package es.unizar.ghostmark.backend.aviso;

import es.unizar.ghostmark.backend.juego.ErrorJuego;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cuentas/yo/dispositivos")
public class ControladorDispositivos {

    private static final Pattern TOKEN = Pattern.compile("^Expo(nent)?PushToken\\[.+\\]$");
    private static final int MAXIMO_TOKEN = 200;

    private final DispositivoRepository dispositivos;
    private final Clock reloj;

    public ControladorDispositivos(DispositivoRepository dispositivos, Clock reloj) {
        this.dispositivos = dispositivos;
        this.reloj = reloj;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(Authentication autenticacion, @RequestBody NuevoDispositivo cuerpo) {
        String token = cuerpo == null ? null : cuerpo.token();
        if (token == null || token.length() > MAXIMO_TOKEN || !TOKEN.matcher(token).matches()) {
            throw new ErrorJuego(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS",
                    "El token de avisos no tiene la forma de Expo");
        }
        dispositivos.registrar(UUID.fromString(autenticacion.getName()), token,
                Instant.now(reloj));
    }

    @DeleteMapping("/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(Authentication autenticacion, @PathVariable String token) {
        dispositivos.borrar(UUID.fromString(autenticacion.getName()), token);
    }
}
