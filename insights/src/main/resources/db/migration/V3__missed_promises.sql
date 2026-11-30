-- A promise that fell away after its due time is closed as MISSED (D-24). It is kept here, marked, so managers can
-- count it. Every other row is an open promise. Rows stored before this change are all open, so the default is right.
alter table promise_view add column missed boolean not null default false;
