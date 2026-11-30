-- A decision an officer could not take alone.
create table approval (
    id              uuid primary key,
    claim_id        uuid           not null references claim (id),
    subject         varchar(20)    not null check (subject in ('RESERVE', 'SETTLEMENT')),
    amount          numeric(17, 2) not null check (amount >= 0),
    reason          varchar(1000)  not null,
    requested_by    uuid           not null references app_user (id),
    requested_at    timestamptz    not null,
    status          varchar(10)    not null check (status in ('PENDING', 'APPROVED', 'REFUSED', 'CANCELLED')),
    decided_by      uuid           references app_user (id),
    decided_at      timestamptz,
    decision_reason varchar(1000),
    check ((status = 'PENDING') = (decided_at is null)),
    check (status not in ('APPROVED', 'REFUSED') or (decided_by is not null and decided_by <> requested_by)),
    check (status <> 'REFUSED' or decision_reason is not null)
);
create unique index approval_one_pending_idx on approval (claim_id, subject) where status = 'PENDING';
