# Lane C: insights reports

**Owns:** `insights/` only, migrations V2 onward.

1. **Open promises** stored from the event. Replacing them happens in the same transaction as `applyIfNewer`, and only if the event is newer, even when two events for one claim are processed at once. Missing or null `promises`, or an item without id, type or due date, makes the message unusable (dead-letter topic). Unknown extra fields are ignored.
2. **Workload** (manager, own market): per officer, open claims, overdue open insurer promises, stage restarts; unassigned work has a null officer. Overdue comes from an injected `Clock` at request time, never stored. Closed claims do not count.
3. **Promises at risk** (`withinDays` 0 to 60, else 400): open insurer promises overdue or due within that many days, earliest first, open claims only.
4. **Exposure** stays. `asOf` in every report is the newest event applied for that market, null when none.
5. A test compares field names with `contracts/openapi-insights.yaml`.
6. A test proves Insights can be rebuilt: empty its tables, re-read the topic with a new group, get identical reports, with several claims and versions.

**Tests must cover:** both contract examples; exactly at the due time; `withinDays` 0; other market; officer and claimant refused; a database failure retried rather than lost (simple, explainable method); a poison message not blocking the next.
