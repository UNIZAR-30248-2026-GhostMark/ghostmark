create table amistad (
    cuenta_id uuid not null references cuenta(id) on delete cascade,
    amigo_id uuid not null references cuenta(id) on delete cascade,
    creada_en timestamptz not null,
    primary key (cuenta_id, amigo_id),
    check (cuenta_id <> amigo_id)
);

create index on amistad (amigo_id);

create table invitacion (
    id uuid primary key,
    partida_id uuid not null references partida(id) on delete cascade,
    invitada_id uuid not null references cuenta(id) on delete cascade,
    invitante_id uuid references cuenta(id) on delete set null,
    creada_en timestamptz not null,
    unique (partida_id, invitada_id)
);

create index on invitacion (invitada_id);
create index on invitacion (invitante_id);
