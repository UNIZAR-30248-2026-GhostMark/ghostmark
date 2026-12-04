package es.unizar.ghostmark.backend.aviso;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class EnviadorExpo implements EnviadorAvisos {

    static final URI API_EXPO = URI.create("https://exp.host/--/api/v2/push/send");
    static final int LOTE = 100;

    private static final Logger LOG = LoggerFactory.getLogger(EnviadorExpo.class);
    private static final Duration LIMITE = Duration.ofSeconds(10);

    private final URI destino;
    private final String clave;
    private final Consumer<String> caducado;
    private final HttpClient cliente;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor(tarea -> {
        Thread hiloExpo = new Thread(tarea, "avisos-expo");
        hiloExpo.setDaemon(true);
        return hiloExpo;
    });

    public EnviadorExpo(URI destino, String clave, Consumer<String> caducado) {
        this.destino = destino;
        this.clave = clave;
        this.caducado = caducado;
        this.cliente = HttpClient.newBuilder().connectTimeout(LIMITE).build();
    }

    @Override
    public void enviar(List<MensajeAviso> mensajes) {
        if (!mensajes.isEmpty()) {
            final List<MensajeAviso> copia = List.copyOf(mensajes);
            hilo.execute(() -> enviarAhora(copia));
        }
    }

    void enviarAhora(List<MensajeAviso> mensajes) {
        for (int desde = 0; desde < mensajes.size(); desde += LOTE) {
            List<MensajeAviso> lote = mensajes.subList(desde,
                    Math.min(desde + LOTE, mensajes.size()));
            try {
                enviarLote(lote);
            } catch (IOException | RuntimeException error) {
                LOG.warn("No se han podido enviar {} avisos: {}", lote.size(),
                        error.getMessage());
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void enviarLote(List<MensajeAviso> lote) throws IOException, InterruptedException {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(destino)
                .timeout(LIMITE)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo(lote)));
        if (clave != null && !clave.isBlank()) {
            peticion.header("Authorization", "Bearer " + clave);
        }
        HttpResponse<String> respuesta = cliente.send(peticion.build(),
                HttpResponse.BodyHandlers.ofString());
        if (respuesta.statusCode() != 200) {
            LOG.warn("Expo responde {} a {} avisos", respuesta.statusCode(), lote.size());
            return;
        }
        JsonNode tickets = JsonMapper.shared().readTree(respuesta.body()).path("data");
        for (int i = 0; i < tickets.size() && i < lote.size(); i++) {
            JsonNode ticket = tickets.path(i);
            if ("error".equals(ticket.path("status").stringValue())) {
                String error = ticket.path("details").path("error").stringValue();
                if ("DeviceNotRegistered".equals(error)) {
                    caducado.accept(lote.get(i).token());
                } else {
                    LOG.warn("Expo rechaza un aviso: {}", error);
                }
            }
        }
    }

    private static String cuerpo(List<MensajeAviso> lote) {
        List<Map<String, Object>> mensajes = new ArrayList<>();
        for (MensajeAviso mensaje : lote) {
            Map<String, Object> uno = new LinkedHashMap<>();
            uno.put("to", mensaje.token());
            uno.put("title", mensaje.titulo());
            uno.put("body", mensaje.texto());
            uno.put("data", mensaje.datos());
            uno.put("sound", "default");
            uno.put("priority", "high");
            mensajes.add(uno);
        }
        return JsonMapper.shared().writeValueAsString(mensajes);
    }
}
