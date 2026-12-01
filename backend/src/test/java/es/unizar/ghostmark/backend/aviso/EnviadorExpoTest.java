package es.unizar.ghostmark.backend.aviso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EnviadorExpoTest {

    private HttpServer servidor;
    private URI destino;
    private final List<JsonNode> cuerpos = new CopyOnWriteArrayList<>();
    private final List<String> claves = new CopyOnWriteArrayList<>();
    private final List<String> caducados = new CopyOnWriteArrayList<>();
    private volatile int estado = 200;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/push", intercambio -> {
            String leido = new String(intercambio.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            JsonNode cuerpo = JsonMapper.shared().readTree(leido);
            cuerpos.add(cuerpo);
            claves.add(intercambio.getRequestHeaders().getFirst("Authorization"));
            List<Map<String, Object>> tickets = new ArrayList<>();
            for (JsonNode mensaje : cuerpo) {
                tickets.add(mensaje.path("to").stringValue().contains("caducado")
                        ? Map.of("status", "error", "message", "no registrado",
                                "details", Map.of("error", "DeviceNotRegistered"))
                        : mensaje.path("to").stringValue().contains("lleno")
                        ? Map.of("status", "error", "message", "demasiado grande",
                                "details", Map.of("error", "MessageTooBig"))
                        : Map.of("status", "ok", "id", "ticket"));
            }
            byte[] respuesta = JsonMapper.shared().writeValueAsString(Map.of("data", tickets))
                    .getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
        destino = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/push");
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    void enviaEnLotesDeCienConLaClaveYBorraLosMovilesQueYaNoExisten() {
        EnviadorExpo enviador = new EnviadorExpo(destino, "clave-expo", caducados::add);
        List<MensajeAviso> mensajes = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            mensajes.add(mensaje("ExponentPushToken[" + i + "]"));
        }
        mensajes.set(120, mensaje("ExponentPushToken[caducado]"));
        mensajes.set(7, mensaje("ExponentPushToken[lleno]"));

        enviador.enviarAhora(mensajes);

        assertEquals(List.of(100, 50), cuerpos.stream().map(JsonNode::size).toList());
        assertEquals(List.of("Bearer clave-expo", "Bearer clave-expo"), claves);
        assertEquals(List.of("ExponentPushToken[caducado]"), caducados);
        JsonNode primero = cuerpos.getFirst().path(0);
        assertEquals("Título", primero.path("title").stringValue());
        assertEquals("Texto", primero.path("body").stringValue());
        assertEquals("PARTIDA_ARRANCADA", primero.path("data").path("tipo").stringValue());
    }

    @Test
    void sinClaveNoMandaCabeceraYUnErrorDeExpoNoRompeNada() {
        EnviadorExpo enviador = new EnviadorExpo(destino, "", caducados::add);
        estado = 500;

        enviador.enviarAhora(List.of(mensaje("ExponentPushToken[caducado]")));

        assertEquals(1, cuerpos.size());
        assertNull(claves.getFirst());
        assertTrue(caducados.isEmpty());
    }

    @Test
    void sinConexionSoloQuedaEnElLog() {
        servidor.stop(0);
        EnviadorExpo enviador = new EnviadorExpo(destino, null, caducados::add);

        enviador.enviarAhora(List.of(mensaje("ExponentPushToken[uno]")));

        assertTrue(caducados.isEmpty());
    }

    @Test
    void elEnvioNormalVaEnSegundoPlano() throws InterruptedException {
        EnviadorExpo enviador = new EnviadorExpo(destino, null, caducados::add);

        enviador.enviar(List.of());
        enviador.enviar(List.of(mensaje("ExponentPushToken[caducado]")));

        for (int espera = 0; espera < 100 && caducados.isEmpty(); espera++) {
            Thread.sleep(50);
        }
        assertEquals(List.of("ExponentPushToken[caducado]"), caducados);
        assertEquals(1, cuerpos.size());
    }

    private static MensajeAviso mensaje(String token) {
        return new MensajeAviso(token, "Título", "Texto", Map.of("tipo", "PARTIDA_ARRANCADA"));
    }
}
