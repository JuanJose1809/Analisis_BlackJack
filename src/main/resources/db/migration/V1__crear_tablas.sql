-- Pendiente de decidir, por eso no aparece aquí: seguro (P2), "Cobrar" (P3) y apuesta máxima (P4).

create table jugador (
    id             bigint generated always as identity primary key,
    apodo          varchar(40) not null,
    acepta_dinero  boolean     not null default false,
    creado_en      timestamptz not null default now()
);
create unique index jugador_apodo_unico on jugador (lower(apodo));

create table sesion (
    id             bigint generated always as identity primary key,
    modo           varchar(12)    not null check (modo in ('REAL', 'DEMO', 'OBSERVACION')),
    mazos          smallint       not null default 8 check (mazos > 0),
    apuesta_minima numeric(14, 2) not null check (apuesta_minima > 0),
    iniciada_en    timestamptz    not null default now(),
    terminada_en   timestamptz,
    check (terminada_en >= iniciada_en)
);

-- Un jugador dentro de una sesión. El saldo queda vacío si no aceptó registrar su dinero.
create table participante (
    id             bigint generated always as identity primary key,
    sesion_id      bigint not null references sesion (id) on delete cascade,
    jugador_id     bigint not null references jugador (id),
    saldo_inicial  numeric(14, 2) check (saldo_inicial >= 0),
    limite_perdida numeric(14, 2) check (limite_perdida > 0),
    unique (sesion_id, jugador_id)
);

-- Cada "Barajaron o cambiaron de zapato" cierra uno y abre otro.
create table zapato (
    id             bigint generated always as identity primary key,
    sesion_id      bigint   not null references sesion (id) on delete cascade,
    numero         smallint not null check (numero > 0),
    incompleto     boolean  not null default false,
    cartas_jugadas smallint check (cartas_jugadas >= 0),
    unique (sesion_id, numero)
);

-- Un reparto: el crupier y todas las manos que juegan contra él.
create table ronda (
    id           bigint generated always as identity primary key,
    zapato_id    bigint      not null references zapato (id) on delete cascade,
    numero       integer     not null check (numero > 0),
    iniciada_en  timestamptz not null default now(),
    terminada_en timestamptz,
    unique (zapato_id, numero)
);

-- Al dividir se crea otra mano que apunta a la original.
create table mano (
    id              bigint generated always as identity primary key,
    ronda_id        bigint not null references ronda (id) on delete cascade,
    participante_id bigint not null references participante (id) on delete cascade,
    dividida_de     bigint references mano (id) on delete cascade,
    apuesta         numeric(14, 2) check (apuesta > 0),
    resultado       numeric(14, 2)
);
create index mano_por_ronda on mano (ronda_id);
create index mano_por_participante on mano (participante_id);
-- Una mano se divide una sola vez. Que no se divida una mano ya dividida lo valida el paquete sesion.
create unique index mano_dividida_una_vez on mano (dividida_de);

-- Una mano puede tener varias decisiones. Los VE quedan vacíos hasta que el motor los calcule.
create table decision (
    id             bigint generated always as identity primary key,
    mano_id        bigint      not null references mano (id) on delete cascade,
    orden          smallint    not null check (orden > 0),
    jugada         varchar(10) not null check (jugada in ('PEDIR', 'PLANTARSE', 'DOBLAR', 'DIVIDIR')),
    jugada_optima  varchar(10) check (jugada_optima in ('PEDIR', 'PLANTARSE', 'DOBLAR', 'DIVIDIR')),
    ve_jugada      double precision,
    ve_optimo      double precision,
    unique (mano_id, orden)
);

-- Se guarda la carta exacta: J, Q y K cuentan como 10 en el motor, pero sirven para estimar mazos.
create table carta (
    id        bigint generated always as identity primary key,
    zapato_id bigint      not null references zapato (id) on delete cascade,
    ronda_id  bigint      not null references ronda (id) on delete cascade,
    mano_id   bigint      references mano (id) on delete cascade,
    orden     smallint    not null check (orden > 0),
    destino   varchar(8)  not null check (destino in ('CRUPIER', 'MANO', 'OTRO')),
    figura    varchar(2)  not null check (figura in ('A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K')),
    palo      varchar(9)  check (palo in ('TREBOL', 'DIAMANTE', 'CORAZON', 'PICA')),
    unique (zapato_id, orden),
    check ((destino = 'MANO') = (mano_id is not null))
);
create index carta_por_ronda on carta (ronda_id);
create index carta_por_mano on carta (mano_id);
