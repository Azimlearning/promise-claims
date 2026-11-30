-- How long each promise may take. A new version is a new row; old rows stay, because promises point at them.
create table promise_rule (
    id             varchar(60)  not null,
    version        integer      not null check (version >= 1),
    market         varchar(2)   not null references market (code),
    line           varchar(20)  not null check (line in ('MOTOR', 'PROPERTY')),
    type           varchar(30)  not null check (type in ('ACKNOWLEDGE', 'CHASE_INFO', 'ASSIGN_ASSESSOR', 'ASSESS',
                       'STATUS_UPDATE', 'DECIDE', 'PAY', 'PROVIDE_INFO')),
    working_days   integer      not null check (working_days >= 1),
    effective_from date         not null,
    source         varchar(200) not null,
    primary key (id, version),
    unique (market, line, type, version)
);
create trigger promise_rule_append_only before update or delete on promise_rule
    for each row execute function forbid_change();

-- Demonstration rules, not legal advice. PRD section 4.1.
insert into promise_rule (id, version, market, line, type, working_days, effective_from, source)
select market || '-' || line || '-' || type, 1, market, line, type, working_days, date '2024-07-01', source
from (values
    ('MY', 'MOTOR',    'ACKNOWLEDGE',     3, 'BNM policy document 10.3 (demonstration)'),
    ('MY', 'PROPERTY', 'ACKNOWLEDGE',     7, 'BNM policy document 10.3 (demonstration)'),
    ('MY', 'MOTOR',    'CHASE_INFO',      7, 'BNM policy document 10.9 (demonstration)'),
    ('MY', 'PROPERTY', 'CHASE_INFO',      7, 'BNM policy document 10.9 (demonstration)'),
    ('MY', 'MOTOR',    'ASSIGN_ASSESSOR', 5, 'BNM policy document 10.11 (demonstration)'),
    ('MY', 'PROPERTY', 'ASSIGN_ASSESSOR', 5, 'BNM policy document 10.11 (demonstration)'),
    ('MY', 'MOTOR',    'ASSESS',         10, 'BNM policy document 10.13 (demonstration)'),
    ('MY', 'PROPERTY', 'ASSESS',         14, 'BNM policy document 10.13 (demonstration)'),
    ('MY', 'MOTOR',    'STATUS_UPDATE',  21, 'BNM policy document 10.20 (demonstration)'),
    ('MY', 'PROPERTY', 'STATUS_UPDATE',  21, 'BNM policy document 10.20 (demonstration)'),
    ('MY', 'MOTOR',    'DECIDE',          5, 'BNM policy document 10.22 (demonstration)'),
    ('MY', 'PROPERTY', 'DECIDE',          7, 'BNM policy document 10.22 (demonstration)'),
    ('MY', 'MOTOR',    'PAY',             7, 'BNM policy document 10.29 (demonstration)'),
    ('MY', 'PROPERTY', 'PAY',            14, 'BNM policy document 10.29 (demonstration)'),
    ('MY', 'MOTOR',    'PROVIDE_INFO',   14, 'Demonstration value'),
    ('MY', 'PROPERTY', 'PROVIDE_INFO',   14, 'Demonstration value'),
    ('SG', 'MOTOR',    'ACKNOWLEDGE',     3, 'GIA code (demonstration)'),
    ('SG', 'PROPERTY', 'ACKNOWLEDGE',     3, 'GIA code (demonstration)'),
    ('SG', 'MOTOR',    'CHASE_INFO',     30, 'GIA code (demonstration)'),
    ('SG', 'PROPERTY', 'CHASE_INFO',     30, 'GIA code (demonstration)'),
    ('SG', 'MOTOR',    'DECIDE',          7, 'GIA code (demonstration)'),
    ('SG', 'PROPERTY', 'DECIDE',          7, 'GIA code (demonstration)'),
    ('SG', 'MOTOR',    'PAY',            10, 'GIA code (demonstration)'),
    ('SG', 'PROPERTY', 'PAY',            10, 'GIA code (demonstration)'),
    ('SG', 'MOTOR',    'ASSIGN_ASSESSOR', 5, 'Demonstration value'),
    ('SG', 'PROPERTY', 'ASSIGN_ASSESSOR', 5, 'Demonstration value'),
    ('SG', 'MOTOR',    'ASSESS',         10, 'Demonstration value'),
    ('SG', 'PROPERTY', 'ASSESS',         14, 'Demonstration value'),
    ('SG', 'MOTOR',    'STATUS_UPDATE',  21, 'Demonstration value'),
    ('SG', 'PROPERTY', 'STATUS_UPDATE',  21, 'Demonstration value'),
    ('SG', 'MOTOR',    'PROVIDE_INFO',   14, 'Demonstration value'),
    ('SG', 'PROPERTY', 'PROVIDE_INFO',   14, 'Demonstration value')
) as seed (market, line, type, working_days, source);

-- Days that are not working days, besides Saturday and Sunday.
create table market_holiday (
    market varchar(2)  not null references market (code),
    day    date        not null,
    name   varchar(60) not null,
    primary key (market, day)
);

-- Demonstration values: not a complete gazetted list. Most religious holidays that move each year are missing.
insert into market_holiday (market, day, name) values
    ('MY', '2026-01-01', 'New Year'), ('MY', '2026-02-17', 'Lunar New Year'), ('MY', '2026-02-18', 'Lunar New Year'),
    ('MY', '2026-05-01', 'Labour Day'), ('MY', '2026-08-31', 'National Day'), ('MY', '2026-09-16', 'Malaysia Day'),
    ('MY', '2026-12-25', 'Christmas Day'),
    ('MY', '2027-01-01', 'New Year'), ('MY', '2027-02-06', 'Lunar New Year'), ('MY', '2027-02-07', 'Lunar New Year'),
    ('MY', '2027-02-08', 'Lunar New Year (in place of Sunday)'), ('MY', '2027-05-01', 'Labour Day'),
    ('MY', '2027-08-31', 'National Day'), ('MY', '2027-09-16', 'Malaysia Day'), ('MY', '2027-12-25', 'Christmas Day'),
    ('SG', '2026-01-01', 'New Year'), ('SG', '2026-02-17', 'Lunar New Year'), ('SG', '2026-02-18', 'Lunar New Year'),
    ('SG', '2026-04-03', 'Good Friday'), ('SG', '2026-05-01', 'Labour Day'), ('SG', '2026-08-09', 'National Day'),
    ('SG', '2026-08-10', 'National Day (in place of Sunday)'), ('SG', '2026-12-25', 'Christmas Day'),
    ('SG', '2027-01-01', 'New Year'), ('SG', '2027-02-06', 'Lunar New Year'), ('SG', '2027-02-07', 'Lunar New Year'),
    ('SG', '2027-02-08', 'Lunar New Year (in place of Sunday)'), ('SG', '2027-03-26', 'Good Friday'),
    ('SG', '2027-05-01', 'Labour Day'), ('SG', '2027-08-09', 'National Day'), ('SG', '2027-12-25', 'Christmas Day');

-- A promise may be closed once. Nothing else about it may change.
create function promise_only_closes() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' or old.outcome <> 'OPEN'
        or (new.id, new.claim_id, new.type, new.owed_by, new.opened_at, new.due_at,
            new.rule_id, new.rule_version, new.rule_source)
        is distinct from
           (old.id, old.claim_id, old.type, old.owed_by, old.opened_at, old.due_at,
            old.rule_id, old.rule_version, old.rule_source)
    then
        raise exception 'a promise may only be closed, never rewritten';
    end if;
    return new;
end $$;
create trigger promise_history before update or delete on promise for each row execute function promise_only_closes();
