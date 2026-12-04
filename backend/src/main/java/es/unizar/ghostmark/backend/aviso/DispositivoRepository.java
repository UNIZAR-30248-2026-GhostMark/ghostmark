package es.unizar.ghostmark.backend.aviso;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class DispositivoRepository {

    private final JdbcTemplate jdbc;

    public DispositivoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void registrar(UUID cuentaId, String token, Instant ahora) {
        jdbc.update("insert into dispositivo_aviso (id, cuenta_id, token, registrado_en)"
                        + " values (?, ?, ?, ?) on conflict (token) do update"
                        + " set cuenta_id = excluded.cuenta_id,"
                        + " registrado_en = excluded.registrado_en",
                UUID.randomUUID(), cuentaId, token,
                OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC));
    }

    public void borrar(UUID cuentaId, String token) {
        jdbc.update("delete from dispositivo_aviso where cuenta_id = ? and token = ?",
                cuentaId, token);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void borrarToken(String token) {
        jdbc.update("delete from dispositivo_aviso where token = ?", token);
    }

    public List<String> tokensDe(Collection<UUID> cuentas) {
        if (cuentas.isEmpty()) {
            return List.of();
        }
        return jdbc.queryForList("select token from dispositivo_aviso"
                        + " where cuenta_id = any(?) order by token", String.class,
                (Object) cuentas.toArray(UUID[]::new));
    }
}
