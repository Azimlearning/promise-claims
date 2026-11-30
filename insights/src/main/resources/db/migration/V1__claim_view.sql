-- The newest known state of each claim. Can be dropped and rebuilt from Kafka.
create table claim_view (
    claim_id       uuid primary key,
    claim_number   varchar(20)    not null,
    version        integer        not null,
    status         varchar(20)    not null,
    market         varchar(2)     not null,
    line           varchar(20)    not null,
    currency       char(3)        not null,
    officer_id     uuid,
    exposure       numeric(17, 2) not null check (exposure >= 0),
    stage_restarts integer        not null,
    occurred_at    timestamptz    not null
);
create index claim_view_market_idx on claim_view (market);
