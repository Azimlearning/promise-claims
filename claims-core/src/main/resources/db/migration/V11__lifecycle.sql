-- One thing the officer asked the claimant for. It is answered once and the answer stays.
create table info_item (
    id           uuid primary key,
    claim_id     uuid          not null references claim (id),
    position     integer       not null,
    label        varchar(200)  not null,
    why_needed   varchar(500)  not null,
    requested_by uuid          not null references app_user (id),
    requested_at timestamptz   not null,
    answer       varchar(2000),
    answered_at  timestamptz,
    check ((answer is null) = (answered_at is null))
);
create index info_item_claim_idx on info_item (claim_id);

-- stage is the number of stage-clock restarts when it was made. New information starts a new stage,
-- so an assessment from an earlier stage no longer supports an offer.
create table assessment (
    id          uuid primary key,
    claim_id    uuid           not null references claim (id),
    stage       integer        not null check (stage >= 0),
    amount      numeric(17, 2) not null check (amount >= 0),
    reason      varchar(1000)  not null,
    actor_id    uuid           not null references app_user (id),
    created_at  timestamptz    not null
);
create index assessment_claim_idx on assessment (claim_id, stage);
create trigger assessment_append_only before update or delete on assessment
    for each row execute function forbid_change();

-- Every offer an officer proposed. claim.offered_amount holds only the current one.
create table offer_entry (
    id         uuid primary key,
    claim_id   uuid           not null references claim (id),
    amount     numeric(17, 2) not null check (amount > 0),
    reason     varchar(1000)  not null,
    actor_id   uuid           not null references app_user (id),
    created_at timestamptz    not null
);
create trigger offer_append_only before update or delete on offer_entry
    for each row execute function forbid_change();
