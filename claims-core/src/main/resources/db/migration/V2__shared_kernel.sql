-- What an officer or manager may handle.
create table staff_profile (
    user_id         uuid primary key references app_user (id),
    authority_limit numeric(17, 2) not null check (authority_limit >= 0)
);

create table staff_line (
    user_id uuid        not null references app_user (id),
    line    varchar(20) not null check (line in ('MOTOR', 'PROPERTY')),
    primary key (user_id, line)
);

alter table claim add column offered_amount numeric(17, 2) check (offered_amount > 0);
alter table claim add column accepted_amount numeric(17, 2) check (accepted_amount > 0);
alter table claim add column last_restart_reason varchar(1000);
alter table claim add constraint accepted_has_amount
    check (status not in ('ACCEPTED', 'SETTLED') or accepted_amount is not null);
alter table claim add constraint offered_has_amount
    check (status not in ('OFFERED', 'PENDING_APPROVAL') or offered_amount is not null);

create table promise (
    id           uuid primary key,
    claim_id     uuid        not null references claim (id),
    type         varchar(30) not null check (type in ('ACKNOWLEDGE', 'CHASE_INFO', 'ASSIGN_ASSESSOR', 'ASSESS',
                     'STATUS_UPDATE', 'DECIDE', 'PAY', 'PROVIDE_INFO')),
    owed_by      varchar(10) not null check (owed_by in ('INSURER', 'CLAIMANT')),
    opened_at    timestamptz not null,
    due_at       timestamptz not null check (due_at >= opened_at),
    closed_at    timestamptz,
    outcome      varchar(10) not null check (outcome in ('OPEN', 'KEPT', 'KEPT_LATE', 'CANCELLED')),
    rule_id      varchar(60) not null,
    rule_version integer     not null,
    rule_source  varchar(200) not null,
    check ((outcome = 'OPEN') = (closed_at is null))
);
-- A claim has at most one open promise of each type.
create unique index promise_one_open_idx on promise (claim_id, type) where outcome = 'OPEN';
create index promise_open_due_idx on promise (due_at) where outcome = 'OPEN';
