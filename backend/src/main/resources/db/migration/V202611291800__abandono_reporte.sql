-- Tarea 12a.1 (#366): abandonar y expulsar (PBI 12a) y reportar (PBI 12b)
-- Un jugador que abandona o es expulsado queda ABANDONADO o EXPULSADO, con la hora de su salida.
alter table jugador_partida drop constraint jugador_partida_estado_check;
alter table jugador_partida add constraint jugador_partida_estado_check
    check (estado in ('VIVO', 'ELIMINADO', 'ABANDONADO', 'EXPULSADO'));
alter table jugador_partida add column salida_en timestamptz;
alter table jugador_partida add constraint jugador_partida_salida_check
    check ((estado in ('ABANDONADO', 'EXPULSADO')) = (salida_en is not null));

-- Quien abandona o es expulsado pierde su disputa sobre una eliminación (resuelta_por = SALIDA).
alter table disputa drop constraint disputa_resuelta_por_check;
alter table disputa add constraint disputa_resuelta_por_check
    check (resuelta_por in ('MASTER', 'SORTEADO', 'ZONA', 'SALIDA'));

-- Reportes de una misión o de un jugador; le llegan al máster. No son eventos: no cambian la partida.
create table reporte (
    id uuid primary key,
    partida_id uuid not null references partida(id) on delete cascade,
    autor_id uuid not null references inscripcion(id),
    tipo varchar(10) not null check (tipo in ('MISION', 'JUGADOR')),
    reportado_id uuid references inscripcion(id),
    mision_id uuid references mision(id),
    texto varchar(280) not null check (char_length(btrim(texto)) between 1 and 280),
    creado_en timestamptz not null,
    visto_en timestamptz,
    check ((tipo = 'JUGADOR') = (reportado_id is not null)),
    check ((tipo = 'MISION') = (mision_id is not null)),
    check (reportado_id is null or reportado_id <> autor_id)
);

create index on reporte (partida_id);
