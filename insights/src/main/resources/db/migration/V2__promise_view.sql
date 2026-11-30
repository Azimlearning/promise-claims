-- The open promises of each claim. Replaced as a whole when a newer event for the claim is applied.
-- Overdue is not stored: it depends on when you ask.
create table promise_view (
    promise_id uuid primary key,
    claim_id   uuid        not null references claim_view (claim_id) on delete cascade,
    type       varchar(30) not null,
    owed_by    varchar(10) not null,
    due_at     timestamptz not null
);
create index promise_view_claim_idx on promise_view (claim_id);

-- Claims stored before this table existed have no promises here, and the version check would skip their events.
-- Start again: the consumer group in application.yml has a new name, so the whole topic is read once more.
delete from claim_view;
