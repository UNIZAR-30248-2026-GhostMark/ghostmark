-- Tarea 14.1 (#375): Wrapped y resumen que se conservan al cerrar la partida (PBI 14)
-- Al cerrar se calculan con los eventos y después se borra todo lo individual y secreto de la partida.
create table resumen_partida (
    partida_id uuid primary key references partida(id) on delete cascade,
    resultado varchar(20) not null check (resultado in ('SUPERVIVIENTE', 'GANADOR', 'EMPATE')),
    motivo varchar(30) not null check (motivo in ('ULTIMO_SUPERVIVIENTE', 'FECHA_FIN', 'MASTER')),
    ganadores jsonb not null,
    cerrada_en timestamptz not null,
    cifras jsonb not null,
    historias jsonb not null,
    clasificacion jsonb not null
);

create table wrapped_jugador (
    inscripcion_id uuid primary key references inscripcion(id) on delete cascade,
    partida_id uuid not null references partida(id) on delete cascade,
    puesto smallint not null check (puesto > 0),
    eliminaciones smallint not null default 0 check (eliminaciones >= 0),
    estado_final varchar(20) not null check (estado_final in ('VIVO', 'ELIMINADO', 'ABANDONADO', 'EXPULSADO')),
    segundos_vivo integer not null check (segundos_vivo >= 0),
    misiones jsonb not null
);

create index on wrapped_jugador (partida_id);

-- Reportes de misiones de la biblioteca que se conservan al cerrar, sin autor ni partida (R12-84).
create table reporte_biblioteca (
    id uuid primary key,
    mision_id uuid not null references mision(id),
    texto varchar(280) not null,
    creado_en timestamptz not null
);

create index on reporte_biblioteca (mision_id);
