package es.unizar.ghostmark.backend.aviso;

import java.util.ArrayList;
import java.util.List;

public class EnviadorSimulado implements EnviadorAvisos {

    private final List<MensajeAviso> enviados = new ArrayList<>();

    @Override
    public synchronized void enviar(List<MensajeAviso> mensajes) {
        enviados.addAll(mensajes);
    }

    public synchronized List<MensajeAviso> enviados() {
        return List.copyOf(enviados);
    }
}
