package es.unizar.ghostmark.backend.aviso;

import java.util.List;

public interface EnviadorAvisos {

    void enviar(List<MensajeAviso> mensajes);
}
