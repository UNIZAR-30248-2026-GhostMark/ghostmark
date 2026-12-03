package es.unizar.ghostmark.backend.amigo;

import es.unizar.ghostmark.backend.juego.ErrorJuego;
import es.unizar.ghostmark.backend.partida.PartidaNoEncontradaException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioAmigos {

    private static final Pattern ALIAS = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final int MAXIMO_INVITACIONES = 100;

    private final JdbcTemplate jdbc;

    public ServicioAmigos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listar(UUID cuentaId) {
        return jdbc.query("select c.alias from amistad a join cuenta c on c.id = a.amigo_id"
                        + " where a.cuenta_id = ? order by lower(c.alias)",
                (fila, numero) -> Map.<String, Object>of("alias", fila.getString("alias")),
                cuentaId);
    }

    @Transactional
    public Map<String, Object> anadir(UUID cuentaId, NuevoAmigo peticion, Instant ahora) {
        String alias = peticion == null ? null : peticion.alias();
        if (!valido(alias)) {
            throw datosNoValidos("Debe ser un alias");
        }
        Map<String, Object> amigo = jdbc.queryForList("select id, alias from cuenta"
                + " where lower(alias) = lower(?)", alias).stream().findFirst()
                .orElseThrow(() -> new ErrorJuego(HttpStatus.NOT_FOUND, "NO_ENCONTRADA",
                        "No hay ninguna cuenta con ese alias"));
        UUID amigoId = (UUID) amigo.get("id");
        if (amigoId.equals(cuentaId)) {
            throw datosNoValidos("No puedes añadirte a ti mismo");
        }
        int nuevas = jdbc.update("insert into amistad (cuenta_id, amigo_id, creada_en)"
                        + " values (?, ?, ?) on conflict do nothing", cuentaId, amigoId,
                OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC));
        if (nuevas == 0) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "YA_ES_AMIGO", "Ya está en tu lista");
        }
        return Map.of("alias", amigo.get("alias"));
    }

    public void quitar(UUID cuentaId, String alias) {
        jdbc.update("delete from amistad a using cuenta c where c.id = a.amigo_id"
                + " and a.cuenta_id = ? and lower(c.alias) = lower(?)", cuentaId, alias);
    }

    @Transactional
    public void invitar(UUID cuentaId, UUID partidaId, NuevasInvitaciones peticion,
            Instant ahora) {
        Map<String, Object> partida = jdbc.queryForList("select master_id, estado, inicio_en"
                + " from partida where id = ? for update", partidaId).stream().findFirst()
                .orElseThrow(PartidaNoEncontradaException::new);
        if (!cuentaId.equals(partida.get("master_id"))) {
            boolean inscrito = Boolean.TRUE.equals(jdbc.queryForObject("select exists("
                    + "select 1 from inscripcion where partida_id = ? and cuenta_id = ?)",
                    Boolean.class, partidaId, cuentaId));
            if (!inscrito) {
                throw new PartidaNoEncontradaException();
            }
            throw new ErrorJuego(HttpStatus.FORBIDDEN, "NO_ES_MASTER",
                    "Solo el máster invita a la partida");
        }
        final List<String> aliases = aliases(peticion);
        Instant inicio = ((Timestamp) partida.get("inicio_en")).toInstant();
        if (!"EN_INSCRIPCION".equals(partida.get("estado")) || !ahora.isBefore(inicio)) {
            throw new ErrorJuego(HttpStatus.CONFLICT, "PARTIDA_NO_ABIERTA",
                    "Solo se invita a una partida en inscripción");
        }
        List<UUID> amigos = jdbc.queryForList("select a.amigo_id from amistad a"
                        + " join cuenta c on c.id = a.amigo_id where a.cuenta_id = ?"
                        + " and lower(c.alias) = any(?)", UUID.class, cuentaId,
                (Object) aliases.toArray(String[]::new));
        if (amigos.size() != aliases.size()) {
            throw new ErrorJuego(HttpStatus.BAD_REQUEST, "NO_ES_AMIGO",
                    "Solo puedes invitar a tus amigos");
        }
        OffsetDateTime fecha = OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC);
        for (UUID amigo : amigos) {
            jdbc.update("insert into invitacion (id, partida_id, invitada_id, invitante_id,"
                            + " creada_en) select ?, ?, ?, ?, ? where not exists (select 1"
                            + " from inscripcion where partida_id = ? and cuenta_id = ?)"
                            + " on conflict (partida_id, invitada_id) do nothing",
                    UUID.randomUUID(), partidaId, amigo, cuentaId, fecha, partidaId, amigo);
        }
    }

    public List<Map<String, Object>> bandeja(UUID cuentaId, Instant ahora) {
        return jdbc.query("select i.id, p.nombre, c.alias, p.codigo_invitacion, p.inicio_en,"
                        + " p.fin_en, (select count(*) from inscripcion x"
                        + " where x.partida_id = p.id) as inscritos, i.creada_en"
                        + " from invitacion i join partida p on p.id = i.partida_id"
                        + " left join cuenta c on c.id = i.invitante_id"
                        + " where i.invitada_id = ? and p.estado = 'EN_INSCRIPCION'"
                        + " and p.inicio_en > ? order by i.creada_en desc, i.id",
                (fila, numero) -> {
                    Map<String, Object> vista = new LinkedHashMap<>();
                    vista.put("id", fila.getObject("id", UUID.class).toString());
                    vista.put("nombre", fila.getString("nombre"));
                    vista.put("aliasInvitante", fila.getString("alias"));
                    vista.put("codigoInvitacion", fila.getString("codigo_invitacion"));
                    vista.put("inicioEn", instante(fila.getObject("inicio_en",
                            OffsetDateTime.class)));
                    vista.put("finEn", instante(fila.getObject("fin_en", OffsetDateTime.class)));
                    vista.put("numInscritos", fila.getInt("inscritos"));
                    vista.put("creadaEn", instante(fila.getObject("creada_en",
                            OffsetDateTime.class)));
                    return vista;
                }, cuentaId, OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC));
    }

    private static List<String> aliases(NuevasInvitaciones peticion) {
        List<String> aliases = peticion == null ? null : peticion.aliases();
        if (aliases == null || aliases.isEmpty() || aliases.size() > MAXIMO_INVITACIONES) {
            throw datosNoValidos("Hay que invitar de 1 a 100 alias");
        }
        Set<String> distintos = new HashSet<>();
        for (String alias : aliases) {
            if (!valido(alias) || !distintos.add(alias.toLowerCase(Locale.ROOT))) {
                throw datosNoValidos("Cada alias tiene que ser válido y aparecer una vez");
            }
        }
        return List.copyOf(distintos);
    }

    private static boolean valido(String alias) {
        return alias != null && ALIAS.matcher(alias).matches();
    }

    private static ErrorJuego datosNoValidos(String mensaje) {
        return new ErrorJuego(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", mensaje);
    }

    private static String instante(OffsetDateTime fecha) {
        return fecha.toInstant().toString();
    }
}
