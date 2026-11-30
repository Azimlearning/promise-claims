# P4 Panel Questions

> Written by the `panel-examiner` agent against `p3-integration` at `1d82f55`, 2026-12-01. **The answers must be the developer's own.** The "strong answer" points say what a panel will listen for, not what to recite.

Types: **E** explain this line · **W** why not X · **F** what happens when Y fails · **A** what AI got wrong and how it was caught.

| # | Type | Question | A strong answer covers | Where |
|---|---|---|---|---|
| 1 | E | Why do the hooks run before the audit and outbox rows are recorded? What breaks if swapped? | The event carries promises written by the ledger; `MANDATORY` keeps all in one transaction; swapped, every event is one change behind in Insights | `ClaimCommands.java:55-59`, `ClaimChangeRecorder.java:29,42` |
| 2 | E | Why check the version twice? What does PostgreSQL do with two updates at version 1? | First check gives a clear message; the conditional update is the guard; the loser re-checks after the lock, matches 0 rows, rolls back fully | `ClaimRepository.java:42-53`, `ClaimCommandsTest.java:39-65` |
| 3 | F | The relay dies after Kafka accepts row 3 of 50. And with two instances? | At-least-once resend; consumers tolerate it by version; two relays can reorder one claim's versions, fine only because consumers ignore order; timeouts | `OutboxRelay.java:43-65`, `application.yml:12-18`, D-08 |
| 4 | W/A | Why full-state events instead of the handled-event table the AI first proposed? | Duplicates harmless, misses repaired; costs size and a shared contract; **your own reason** | D-07, journal 13 |
| 5 | F | Database outage versus a shipped SQL typo in Insights? | Outage waits (D-20); a SQL bug blocks the partition forever, visible only in lag or logs; how the test proves it | `insights/.../KafkaConfig.java:38-56`, `DatabaseFailureTest.java` |
| 6 | W | Why do assignment and Insights handle bad messages differently? | A suggestion is advice and the claim stays in the open queue; Insights figures would be wrong; justify or align | `AssignmentKafkaConfig.java`, `insights/.../KafkaConfig.java` |
| 7 | E | Is closing at 23:59:59.400 late? Why is overdue never stored? | Yes, by the code; is that intended; overdue depends on when you ask; database allows a promise to close once | `PromiseLedger.java:19-23`, `WorkingDays.java:25`, V10 |
| 8 | W | Why is "documents complete" read from promise rows? | Admit the coupling and the javadoc contradiction; trace the rounds; name the explicit-state alternative | `OfficerActions.java:96-99`, `PromiseLedger.java:66-101` |
| 9 | F | A Malaysian claim in January 2028? A market with no rule? | Holidays only seeded for 2026-27, so due dates too early; a missing rule makes reporting fail with 500 | `PromiseRules.java`, V10 |
| 10 | W | Authority limits have no currency. Is that mixing currencies? | Staff are one market, so implicitly yes-safe; but policy currency is not forced to match the market; fixes | `V2__shared_kernel.sql:2-5`, `MoneyActions.java` |
| 11 | F | Two same-key reports at once where the first fails; editing after a lost response? | Second waits, then becomes the first use; edited text gives 422 and the UI offers a new key; newline-joined hash weakness | `ReportClaimService.java:43-64`, `report-claim.ts` |
| 12 | W | A decline leaves no audit row or event. Is that allowed? | The claim does not change; the suggestion row is the record; versions still checked; declines are not on the timeline | `AssignmentService.java:67-86` |
| 13 | A | Which lane C proposal contradicted the PRD, and why change the PRD? | D-20; PRD 2.1 amended; **your own reason**; D-21 relies on D-16 keeping the log | DECISIONS D-20 to D-23 |
| 14 | A | STATUS says P3 has not started. How did the docs drift and how would you catch it? | Admit it; rules broken; a doc check before merging to `main` | STATUS, CHANGELOG, D-17 |
| 15 | A/E | "One command has one timestamp": is that true? Why did no test catch it? | No, the clock is read several times; tests use a fixed clock; read the time once and pass it in | `ClaimCommands.java:32-35`, `TestClock.java` |

## Places that would be safer simplified

1. `ClaimCommands.java:32-35`: one `Instant` per command, passed in.
2. `AssignmentService.java:54-65`: three version checks and a lock inside the change function.
3. `ApprovalDecisions.java:34,44-46`: a guard that may be unreachable.
4. `PromiseLedger.java:42-44, 92-101`: write an action-to-effects table or one method per action.
5. `PromiseLedger.java:137-140`: a boolean parameter that changes a query's meaning.
6. `OfficerActions.java:96-99`: business rule inferred from promise rows.
7. `insights/.../KafkaConfig.java:47-49`: one classifier instead of a list plus a back-off function; parking every null-pointer error can hide bugs.
8. `ClaimReads.java:68-71`: three extra queries per listed claim.
9. `Claim.java:15-49`: nine positional arguments with three amounts side by side.
10. `DatabaseFailureTest.java:26-31`: depends on pool size 5, a 1 s timeout and a 10 s sleep.
