package es.unizar.ghostmark.backend.reporte;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReporteRepository {

    private static final String VISTA = """
            select r.id, r.tipo, ca.alias as alias_autor, cr.alias as alias_reportado,
                   m.texto as mision,
                   case when m.id is null then null
                        when m.partida_id is null then 'BIBLIOTECA' else 'IA' end as origen_mision,
                   r.texto, r.creado_en, r.visto_en is not null as visto
            from reporte r
            join inscripcion autor on autor.id = r.autor_id
            left join cuenta ca on ca.id = autor.cuenta_id
            left join inscripcion reportado on reportado.id = r.reportado_id
            left join cuenta cr on cr.id = reportado.cuenta_id
            left join mision m on m.id = r.mision_id
            """;

    private final JdbcTemplate jdbc;

    public ReporteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<UUID> misionActual(UUID partidaId, UUID inscripcionId) {
        return jdbc.queryForList("""
                select mision_id from jugador_partida
                where partida_id = ? and inscripcion_id = ? and estado = 'VIVO'
                  and mision_id is not null and objetivo_id is not null
                """, UUID.class, partidaId, inscripcionId).stream().findFirst();
    }

    Optional<Boolean> esMaster(UUID partidaId, UUID inscripcionId) {
        return jdbc.queryForList("""
                select coalesce(i.cuenta_id = p.master_id, false)
                from inscripcion i join partida p on p.id = i.partida_id
                where i.partida_id = ? and i.id = ?
                """, Boolean.class, partidaId, inscripcionId).stream().findFirst();
    }

    Reporte guardar(UUID partidaId, UUID autorId, String tipo, UUID reportadoId, UUID misionId,
            String texto, OffsetDateTime ahora) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into reporte
                    (id, partida_id, autor_id, tipo, reportado_id, mision_id, texto, creado_en)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, partidaId, autorId, tipo, reportadoId, misionId, texto, ahora);
        return jdbc.queryForObject(VISTA + "where r.id = ?", ReporteRepository::vista, id);
    }

    List<Reporte> listar(UUID partidaId) {
        return jdbc.query(VISTA + "where r.partida_id = ? order by r.creado_en desc, r.id desc",
                ReporteRepository::vista, partidaId);
    }

    void marcarVistos(UUID partidaId, OffsetDateTime ahora) {
        jdbc.update("update reporte set visto_en = ? where partida_id = ? and visto_en is null",
                ahora, partidaId);
    }

    public int contarSinVer(UUID partidaId) {
        return jdbc.queryForObject(
                "select count(*) from reporte where partida_id = ? and visto_en is null",
                Integer.class, partidaId);
    }

    private static Reporte vista(ResultSet fila, int numero) throws SQLException {
        return new Reporte(fila.getObject("id", UUID.class), fila.getString("tipo"),
                fila.getString("alias_autor"), fila.getString("alias_reportado"),
                fila.getString("mision"), fila.getString("origen_mision"), fila.getString("texto"),
                fila.getObject("creado_en", OffsetDateTime.class).toInstant(),
                fila.getBoolean("visto"));
    }
}
