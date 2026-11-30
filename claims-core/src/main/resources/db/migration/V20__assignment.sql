-- One row per suggestion, kept after it ends, so every outcome stays on record.
create table assignment_suggestion (
    id           uuid primary key,
    claim_id     uuid          not null references claim (id),
    officer_id   uuid          not null references app_user (id),
    score        integer       not null check (score >= 0),
    reasons      text[]        not null,
    outcome      varchar(10)   not null check (outcome in ('SUGGESTED', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'OVERRIDDEN')),
    suggested_at timestamptz   not null,
    expires_at   timestamptz   not null check (expires_at > suggested_at),
    closed_at    timestamptz,
    -- Who ended it. Empty when time ended it.
    actor_id     uuid          references app_user (id),
    reason       varchar(1000),
    check ((outcome = 'SUGGESTED') = (closed_at is null)),
    check (outcome not in ('DECLINED', 'OVERRIDDEN') or reason is not null),
    check (outcome in ('SUGGESTED', 'EXPIRED') or actor_id is not null)
);

-- A claim has at most one suggestion waiting for an answer, whatever the code does.
create unique index assignment_one_live_idx on assignment_suggestion (claim_id) where outcome = 'SUGGESTED';
create index assignment_expiry_idx on assignment_suggestion (expires_at) where outcome = 'SUGGESTED';
create index assignment_claim_idx on assignment_suggestion (claim_id);

-- Workload is counted per officer.
create index assignment_claims_by_officer_idx on claim (officer_id) where officer_id is not null;
