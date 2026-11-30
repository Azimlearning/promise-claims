-- D-25: a row Kafka keeps refusing is tried a set number of times, then parked with its last error,
-- so it cannot hold up the rows behind it. A parked row stays for someone to look at; it is never deleted.
alter table outbox add column attempts   integer not null default 0 check (attempts >= 0);
alter table outbox add column last_error varchar(1000);
alter table outbox add column parked_at  timestamptz;
drop index outbox_unpublished_idx;
create index outbox_unpublished_idx on outbox (id) where published_at is null and parked_at is null;
