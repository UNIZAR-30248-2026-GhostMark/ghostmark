create table dispositivo_aviso (
    id uuid primary key,
    cuenta_id uuid not null references cuenta(id) on delete cascade,
    token varchar(200) not null unique check (token ~ '^Expo(nent)?PushToken\[.+\]$'),
    registrado_en timestamptz not null
);

create index on dispositivo_aviso (cuenta_id);

alter table disputa add column plazo_avisado timestamptz;
