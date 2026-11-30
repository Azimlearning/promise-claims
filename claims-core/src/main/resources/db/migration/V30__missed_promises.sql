-- D-24: a promise that was already overdue when it fell away is MISSED. CANCELLED is only for one not yet due.
-- promise_only_closes still allows only OPEN to change, so a MISSED promise can never be rewritten.
alter table promise drop constraint promise_outcome_check;
alter table promise add constraint promise_outcome_check
    check (outcome in ('OPEN', 'KEPT', 'KEPT_LATE', 'MISSED', 'CANCELLED'));
