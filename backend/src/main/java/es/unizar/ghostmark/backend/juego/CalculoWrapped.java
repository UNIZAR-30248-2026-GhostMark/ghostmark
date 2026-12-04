package es.unizar.ghostmark.backend.juego;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

class CalculoWrapped {

    record Evento(UUID id, String tipo, JsonNode datos, Instant ocurrido) {
    }

    record Muerte(UUID cazador, UUID victima, Instant ocurrido, long segundos) {
    }

    private final Set<UUID> anuladas = new HashSet<>();
    private final Map<UUID, UUID> objetivo = new HashMap<>();
    private final Map<UUID, Instant> objetivoDesde = new HashMap<>();
    private final Map<UUID, UUID> mision = new HashMap<>();
    private final Map<UUID, Instant> misionDesde = new HashMap<>();
    private final Map<UUID, Integer> veces = new LinkedHashMap<>();
    private final Map<UUID, Long> segundosMision = new HashMap<>();
    private final Map<UUID, List<UUID>> misionesDe = new HashMap<>();
    private final Set<UUID> cumplidas = new HashSet<>();
    private final List<Muerte> muertes = new ArrayList<>();
    private final Map<UUID, Integer> eliminaciones = new HashMap<>();
    private final Map<UUID, Instant> entrada = new HashMap<>();
    private Instant inicio;
    private Instant cierre;
    private String resultado;
    private String motivo;
    private final List<UUID> ganadores = new ArrayList<>();
    private int anulaciones;
    private int abandonos;
    private int expulsiones;
    private int repartidas;

    CalculoWrapped(List<Evento> eventos) {
        for (Evento evento : eventos) {
            if ("ELIMINACION_ANULADA".equals(evento.tipo())) {
                for (JsonNode anulada : evento.datos().path("anuladas")) {
                    anuladas.add(UUID.fromString(anulada.stringValue()));
                    anulaciones++;
                }
            }
        }
        for (Evento evento : eventos) {
            aplicar(evento);
        }
        for (UUID jugador : new ArrayList<>(mision.keySet())) {
            asignarMision(jugador, null, cierre);
        }
    }

    private void aplicar(Evento evento) {
        JsonNode datos = evento.datos();
        Instant ahora = evento.ocurrido();
        switch (evento.tipo()) {
            case "PARTIDA_ARRANCADA" -> inicio = ahora;
            case "CICLO_FORMADO" -> ciclo(datos.path("orden"), ahora);
            case "MISIONES_REPARTIDAS" -> {
                for (JsonNode reparto : datos.path("asignaciones")) {
                    asignarMision(id(reparto, "inscripcionId"), id(reparto, "misionId"),
                            ahora);
                }
            }
            case "JUGADOR_ELIMINADO" -> eliminacion(evento.id(), datos, ahora);
            case "ELIMINACION_ANULADA" -> {
                ciclo(datos.path("orden"), ahora);
                for (JsonNode nueva : datos.path("misiones")) {
                    asignarMision(id(nueva, "inscripcionId"), id(nueva, "misionId"), ahora);
                }
            }
            case "JUGADOR_ENTRA_TARDE" -> entradaTardia(datos, ahora);
            case "JUGADOR_ABANDONA", "JUGADOR_EXPULSADO" -> salida(evento.tipo(), datos, ahora);
            case "PARTIDA_CERRADA" -> {
                cierre = ahora;
                resultado = datos.path("resultado").stringValue();
                motivo = datos.path("motivo").stringValue();
                for (JsonNode ganador : datos.path("ganadores")) {
                    ganadores.add(UUID.fromString(ganador.stringValue()));
                }
            }
            default -> {
            }
        }
    }

    private void eliminacion(UUID eventoId, JsonNode datos, Instant ahora) {
        UUID cazador = id(datos, "cazadorId");
        UUID victima = id(datos, "victimaId");
        if (!anuladas.contains(eventoId)) {
            Instant desde = victima.equals(objetivo.get(cazador)) ? objetivoDesde.get(cazador)
                    : inicio;
            muertes.add(new Muerte(cazador, victima, ahora,
                    Math.max(0, Duration.between(desde, ahora).toSeconds())));
            eliminaciones.merge(cazador, 1, Integer::sum);
            UUID cumplida = id(datos, "misionId");
            if (cumplida != null) {
                cumplidas.add(cumplida);
            }
        }
        asignarMision(victima, null, ahora);
        asignarObjetivo(victima, null, ahora);
        asignarObjetivo(cazador, id(datos, "objetivoHeredadoId"), ahora);
        asignarMision(cazador, id(datos, "misionHeredadaId"), ahora);
    }

    // Quien entra tarde recibe el objetivo y la misión que tenía su cazador, y el cazador pasa a
    // perseguirlo a él (16.1). Su tiempo vivo cuenta desde que entró (R12-98).
    private void entradaTardia(JsonNode datos, Instant ahora) {
        UUID nuevo = id(datos, "inscripcionId");
        entrada.put(nuevo, ahora);
        asignarObjetivo(nuevo, id(datos, "objetivoId"), ahora);
        asignarMision(nuevo, id(datos, "misionId"), ahora);
        asignarObjetivo(id(datos, "cazadorId"), nuevo, ahora);
    }

    private void salida(String tipo, JsonNode datos, Instant ahora) {
        if ("JUGADOR_EXPULSADO".equals(tipo)) {
            expulsiones++;
        } else {
            abandonos++;
        }
        UUID saliente = id(datos, "inscripcionId");
        asignarMision(saliente, null, ahora);
        asignarObjetivo(saliente, null, ahora);
        UUID heredero = id(datos, "herederoId");
        if (heredero != null) {
            asignarObjetivo(heredero, id(datos, "objetivoHeredadoId"), ahora);
            asignarMision(heredero, id(datos, "misionHeredadaId"), ahora);
        }
    }

    private void ciclo(JsonNode orden, Instant ahora) {
        for (int i = 0; i < orden.size(); i++) {
            asignarObjetivo(UUID.fromString(orden.path(i).stringValue()),
                    UUID.fromString(orden.path((i + 1) % orden.size()).stringValue()), ahora);
        }
    }

    private void asignarObjetivo(UUID jugador, UUID nuevo, Instant ahora) {
        if (nuevo == null) {
            objetivo.remove(jugador);
            objetivoDesde.remove(jugador);
        } else if (!nuevo.equals(objetivo.get(jugador))) {
            objetivo.put(jugador, nuevo);
            objetivoDesde.put(jugador, ahora);
        }
    }

    private void asignarMision(UUID jugador, UUID nueva, Instant ahora) {
        UUID anterior = mision.remove(jugador);
        Instant desde = misionDesde.remove(jugador);
        if (anterior != null && desde != null && ahora != null) {
            segundosMision.merge(anterior, Duration.between(desde, ahora).toSeconds(), Long::sum);
        }
        if (nueva != null) {
            mision.put(jugador, nueva);
            misionDesde.put(jugador, ahora);
            veces.merge(nueva, 1, Integer::sum);
            repartidas++;
            misionesDe.computeIfAbsent(jugador, clave -> new ArrayList<>()).add(nueva);
        }
    }

    static UUID id(JsonNode datos, String campo) {
        JsonNode valor = datos.path(campo);
        return valor.isString() ? UUID.fromString(valor.stringValue()) : null;
    }

    Muerte masRapida() {
        Muerte mejor = null;
        for (Muerte muerte : muertes) {
            if (mejor == null || muerte.segundos() < mejor.segundos()) {
                mejor = muerte;
            }
        }
        return mejor;
    }

    UUID misionMasDificil() {
        UUID mejor = null;
        for (Map.Entry<UUID, Integer> entrada : veces.entrySet()) {
            UUID candidata = entrada.getKey();
            if (cumplidas.contains(candidata)) {
                continue;
            }
            if (mejor == null || entrada.getValue() > veces.get(mejor)
                    || (entrada.getValue().equals(veces.get(mejor))
                    && segundosMision.getOrDefault(candidata, 0L)
                    > segundosMision.getOrDefault(mejor, 0L))) {
                mejor = candidata;
            }
        }
        return mejor;
    }

    List<Muerte> muertes() {
        return muertes;
    }

    boolean murio(UUID jugador) {
        return muertes.stream().anyMatch(muerte -> muerte.victima().equals(jugador));
    }

    int vecesDe(UUID misionId) {
        return veces.getOrDefault(misionId, 0);
    }

    int eliminacionesDe(UUID jugador) {
        return eliminaciones.getOrDefault(jugador, 0);
    }

    List<UUID> misionesDe(UUID jugador) {
        return misionesDe.getOrDefault(jugador, List.of());
    }

    Instant inicio() {
        return inicio;
    }

    Instant entradaDe(UUID jugador) {
        return entrada.getOrDefault(jugador, inicio);
    }

    Instant cierre() {
        return cierre;
    }

    String resultado() {
        return resultado;
    }

    String motivo() {
        return motivo;
    }

    List<UUID> ganadores() {
        return ganadores;
    }

    Map<String, Object> cifras(int numJugadores) {
        Map<String, Object> cifras = new LinkedHashMap<>();
        cifras.put("numJugadores", numJugadores);
        cifras.put("duracionSegundos", Duration.between(inicio, cierre).toSeconds());
        cifras.put("eliminaciones", muertes.size());
        cifras.put("anulaciones", anulaciones);
        cifras.put("abandonos", abandonos);
        cifras.put("expulsiones", expulsiones);
        cifras.put("misionesRepartidas", repartidas);
        cifras.put("misionesCumplidas", cumplidas.size());
        return cifras;
    }
}
