# Promise: Claude Context

> Read this at the start of every session, then run through `.claude/memory/preflight.md`.
> Promise is a motor and property claims platform that shows who owes what, to whom, by when, and under which rule. The PRD is the source of truth; this is the short operating brief.

---

## Order of authority (when docs conflict, surface it)

0. `refdocs/STATUS.md`: where we are right now
1. `refdocs/promise-PRD.md`: what and why
2. `refdocs/changelog/DECISIONS.md`: settled calls
3. `refdocs/plans/*.md`: what to build and why
4. `refdocs/execution/*.md`: how and in what order
5. `refdocs/guides/`: environment and checklist
6. `refdocs/promise-sources.md`: research

If two docs disagree, stop and ask.

---

## Mandatory rules

1. **Changelog** after every session that changed code, a decision or a plan: `refdocs/changelog/CHANGELOG.md`.
2. **Plan before you build:** a plan and an execution doc with the same filename must exist.
3. **Log decisions as ADRs** with ids matching the PRD. Mark guesses `ASSUMED:`.
4. **Keep docs current.** If work diverges, edit the execution doc.
5. **The journal is honest.** Log every meaningful ask, result and ruling in `AI_JOURNAL.md`. Never write or improve the developer's reason; leave a dash. Never invent an override. Keep AI mistakes in.
6. **No finding without proof.** A review finding needs a failing test or exact steps. File it in `refdocs/rulings/inbox.md` and wait for the developer's ruling before fixing it.
7. **Contracts are frozen after P1.** A contract change stops work and goes to the developer.
8. **The developer signs off every line.** Prefer code they can explain. If they cannot explain it, simplify or remove it.
9. **Verify library APIs** against current documentation (Context7 or the source), not memory.
10. **Commits are small and meaningful.** Commit or push only when the developer asks.

---

## Hard constraints

- **Never commit or quote the confidential brief.** No company name, branding or proprietary material anywhere in the repo.
- **No public hosting of the app.** Local only; CI builds and tests, and never deploys.
- **5-hour hard cap.** Backend first. Follow the PRD cut order. The developer tracks the clock.
- **Heavy builds take turns** (Maven, Angular): the machine has 16 GB RAM and little free disk.
- **Claim change, audit row and outbox row commit in one transaction.**
- **Insights never writes to claims, and claims-core never depends on Insights.**
- **Money is an exact decimal with a currency.** Never add different currencies.
- **All time comes from an injected clock**, so deadlines can be tested.
- **Authorisation is enforced on the server:** role, ownership and market.
- **Never delete a Kafka topic on the development machine** (D-16): it stops the broker for good. Tests use unique topic names.
- **Demo and walkthrough work waits** until the app is finished.

---

## Stack

Java 25, Spring Boot 4.2, Spring Kafka, Flyway, PostgreSQL 17, Kafka 4.4, Angular 22 on Node 24.22, Maven 3.10. Portable tools live in `%USERPROFILE%\tools\promise`.

## Surfaces

| Surface | Directory | Run command | Shares source? |
|---|---|---|---|
| Claims Core | `claims-core/` | `java -jar` (see smoke script) | No. Talks through `contracts/` |
| Insights | `insights/` | `java -jar` (see smoke script) | No. Reads Kafka only |
| Web | `web/` | `npx ng serve` (see `scripts/start.ps1`) | No. API types written by hand from the OpenAPI files |
| Contracts | `contracts/` | n/a | The only shared agreement |

## Running it

Whole app: `pwsh scripts/start.ps1` (and `... stop`). Tests: `pwsh scripts/dev.ps1 up`, then `bash scripts/turn.sh mvn -pl <module> -am test` with `dev.env` loaded and `JAVA_HOME` set; web: `npx ng test --watch=false`. Live check: `pwsh scripts/smoke.ps1`.

---

## Agent process

| Phase | Agents | Gate |
|---|---|---|
| P1 Freeze | Main session | Developer approves contracts |
| P2 Skeleton | 1 `builder` | One end-to-end test green |
| P3 Build | 4 `builder` agents in worktrees: lifecycle + promises; outbox + assignment; insights; web | Developer approves each merge; lifecycle first |
| P4 Attack | `domain-reviewer`, `concurrency-reviewer`, `security-reviewer`, `test-saboteur`, `panel-examiner` | Developer rules on every finding |
| P5 Refute | 1 `builder`, then a fresh reviewer | Reviewer fails to break the fix |
| P6 Prove | `test-runner`, `doc-keeper` | Clean clone works |

**Never build the second of anything until the first is green end to end.**

---

## When blocked

- **Open question:** check PRD section 8; otherwise record `ASSUMED:`, continue, and raise it at the next checkpoint.
- **Doc conflict:** stop, quote both passages and ask.
- **Ambiguous spec:** choose the option that is simpler to explain and test. Log it.

*Last updated: 2026-11-30.*
