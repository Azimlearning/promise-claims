create table market (
    code       varchar(2) primary key,
    name       varchar(60) not null,
    currency   char(3)     not null,
    time_zone  varchar(40) not null
);

create table app_user (
    id            uuid primary key,
    username      varchar(100) not null unique,
    display_name  varchar(100) not null,
    role          varchar(20)  not null check (role in ('CLAIMANT', 'OFFICER', 'MANAGER')),
    market        varchar(2)   references market (code),
    password_hash varchar(100) not null,
    -- staff always belong to one market
    check (role = 'CLAIMANT' or market is not null)
);

create table policy (
    id            uuid primary key,
    policy_number varchar(40)    not null unique,
    holder_id     uuid           not null references app_user (id),
    market        varchar(2)     not null references market (code),
    line          varchar(20)    not null check (line in ('MOTOR', 'PROPERTY')),
    cover_from    date           not null,
    cover_to      date           not null check (cover_to >= cover_from),
    limit_amount  numeric(17, 2) not null check (limit_amount > 0),
    currency      char(3)        not null
);

create table default_reserve (
    market   varchar(2)     not null references market (code),
    line     varchar(20)    not null check (line in ('MOTOR', 'PROPERTY')),
    amount   numeric(17, 2) not null check (amount > 0),
    primary key (market, line)
);

create sequence claim_number_seq;

create table claim (
    id               uuid primary key,
    claim_number     varchar(20)  not null unique,
    version          integer      not null check (version >= 1),
    status           varchar(20)  not null check (status in ('REPORTED', 'UNDER_REVIEW', 'INFO_REQUESTED',
                         'PENDING_APPROVAL', 'OFFERED', 'ACCEPTED', 'SETTLED', 'REJECTED', 'WITHDRAWN')),
    policy_id        uuid         not null references policy (id),
    claimant_id      uuid         not null references app_user (id),
    officer_id       uuid         references app_user (id),
    market           varchar(2)   not null references market (code),
    line             varchar(20)  not null check (line in ('MOTOR', 'PROPERTY')),
    currency         char(3)      not null,
    incident_date    date         not null,
    location         varchar(200) not null,
    description      varchar(4000) not null,
    reserve_amount   numeric(17, 2) not null check (reserve_amount >= 0),
    reported_at      timestamptz  not null,
    stage_started_at timestamptz  not null,
    stage_restarts   integer      not null default 0 check (stage_restarts >= 0)
);
create index claim_claimant_idx on claim (claimant_id);
create index claim_market_status_idx on claim (market, status);

-- Every reserve change, oldest to newest. claim.reserve_amount is the current value.
create table reserve_entry (
    id         uuid primary key,
    claim_id   uuid           not null references claim (id),
    amount     numeric(17, 2) not null check (amount >= 0),
    reason     varchar(1000)  not null,
    actor_id   uuid           references app_user (id),
    created_at timestamptz    not null
);

create table audit_entry (
    id            bigint generated always as identity primary key,
    claim_id      uuid          not null references claim (id),
    claim_version integer       not null,
    action        varchar(40)   not null,
    from_status   varchar(20),
    to_status     varchar(20)   not null,
    actor_id      uuid          references app_user (id),
    reason        varchar(1000),
    correlation_id varchar(64)  not null,
    created_at    timestamptz   not null,
    unique (claim_id, claim_version)
);

create table outbox (
    id           bigint generated always as identity primary key,
    event_id     uuid        not null unique,
    claim_id     uuid        not null references claim (id),
    claim_version integer    not null,
    payload      text        not null,
    created_at   timestamptz not null,
    published_at timestamptz,
    unique (claim_id, claim_version)
);
create index outbox_unpublished_idx on outbox (id) where published_at is null;

create table idempotency_key (
    user_id      uuid        not null references app_user (id),
    key          varchar(64) not null,
    request_hash char(64)    not null,
    claim_id     uuid        not null,
    created_at   timestamptz not null,
    primary key (user_id, key)
);

-- History may be added to, never changed.
create function forbid_change() returns trigger language plpgsql as $$
begin
    raise exception '% is append-only', tg_table_name;
end $$;
create trigger audit_append_only before update or delete on audit_entry for each row execute function forbid_change();
create trigger reserve_append_only before update or delete on reserve_entry for each row execute function forbid_change();

insert into market (code, name, currency, time_zone) values
    ('MY', 'Malaysia', 'MYR', 'Asia/Kuala_Lumpur'),
    ('SG', 'Singapore', 'SGD', 'Asia/Singapore');

-- Demonstration values.
insert into default_reserve (market, line, amount) values
    ('MY', 'MOTOR', 5000.00), ('MY', 'PROPERTY', 15000.00),
    ('SG', 'MOTOR', 3000.00), ('SG', 'PROPERTY', 8000.00);
