# Promise: Product Requirements Document (PRD)

> Promise is a claims platform for motor and property insurance. It shows claimants, claims staff and managers **who owes what, to whom, by when, and under which rule**.

- **Owner:** the candidate (sole developer, AI-assisted)
- **Users:** claimants, claims officers, claims managers
- **Status:** P0 to P6 done on 2026-12-01; demo (P7) deferred
- **Last updated:** 2026-12-01
- **Source of record:** [promise-sources.md](promise-sources.md)
- **Founding context:** a confidential take-home brief (kept out of git), the design session of 2026-11-30 recorded in [AI_JOURNAL.md](../AI_JOURNAL.md), and the research in the sources doc

---

## 1. Context & Hard Constraints

| Constraint | Value | Consequence |
|---|---|---|
| Time | 2-3h target, 5h hard cap (brief). The developer tracks the clock | Backend first, with a fixed cut order (section 6) |
| Stack | Angular; C#/.NET or Java/Spring Boot; REST + Kafka ("preferred", brief) | Java 25, Spring Boot 4.2, Kafka 4.4, Angular 22 |
| Hosting | No public hosting of the app (brief) | Local only. CI may build and test; nothing is deployed |
| Confidentiality | No company proprietary information, material or branding (brief) | Neutral name; the brief is never committed |
| Evidence | Meaningful git history, locally startable app, AI working journal (brief) | Small commits; the journal is a deliverable |
| Accountability | The developer signs off every line (brief) | Code that cannot be explained is simplified or removed |
| Hardware | 16 GB RAM laptop, about 5 GB disk free after tool installation, no Docker (observed) | Native Kafka and PostgreSQL; heavy builds run one at a time |
| Quality | "production grade and best practices"; "assume full function" (developer) | Section 2.1 is binding |

---

## 2. Product Principles

1. **Promises are explicit.** Every deadline names its rule, start event, due date and outcome.
2. **Both sides see the same truth.** The claimant and the officer read the same promise records.
3. **History is never rewritten.** Reserves, audit rows and promise outcomes are append-only.
4. **Intake never depends on reporting.** Claims work when Insights is down.
5. **People decide, the system explains.** Suggestions show reasons, and overrides need one.

### 2.1 Production-grade bar

| Area | Requirement |
|---|---|
| Correctness | Illegal transitions rejected in the domain model; money as exact decimal plus currency; database constraints back up code rules |
| Concurrency | Optimistic locking on claims; two accepts produce one success and one 409 |
| Reliability | Claim change, audit row and outbox row commit together; bounded retries, then a dead-letter topic; a database outage is waited out instead (D-20) |
| Security | Signed tokens for seeded users, hashed passwords, server-side role, ownership and market checks, validated input, least-privilege database users |
| API | OpenAPI contract, RFC 9457 errors, idempotency key on claim reporting, pagination |
| Operability | Health and readiness endpoints, structured logs with a correlation ID across REST and Kafka, metrics, graceful shutdown, Flyway migrations |
| Testing | Domain unit tests, integration tests on real PostgreSQL and Kafka, authorisation tests, race test, sabotage test |
| Accessibility | Keyboard reachable, labelled forms, status never shown by colour alone |

---

## 3. Architecture

```
Angular web -- REST --> Claims Core --(same transaction)--> claim + audit + outbox
     |                      ^                                     | relay
     |                      | group: assignment-suggester         v
     |                      +--------------- Kafka: claims.events.v1 (key = claimId)
     |                                                            | group: insights
     +------ REST --> Insights <----------------------------------+
```

### 3.1 Components

| Component | Owns | Does not do |
|---|---|---|
| **claims-core** | Lifecycle, promises, reserves, approvals, assignment, audit, outbox, sign-in | Aggregate reporting |
| **insights** | Workload, exposure, promises at risk, restarts. Rebuildable | Change a claim |
| **web** | One Angular app for claimants, officers and managers | Hold business rules |
| **contracts** | OpenAPI files, event JSON schema, state table | Hold code |

**REST** is used where the caller needs an answer now. **Kafka** is used to tell others what has already happened.

### 3.2 Data & state

| From | To | Who | Notes |
|---|---|---|---|
| (new) | REPORTED | Claimant | Opens ACKNOWLEDGE; sets the default reserve |
| REPORTED | UNDER_REVIEW | Officer accepts assignment | Version-checked |
| UNDER_REVIEW | INFO_REQUESTED | Officer | Checklist; each item says why it is needed |
| INFO_REQUESTED | UNDER_REVIEW | Claimant completes the checklist | Stage clock restarts; total clock does not |
| UNDER_REVIEW | OFFERED | Officer, within limit | Offer cannot exceed the reserve |
| UNDER_REVIEW | PENDING_APPROVAL | Officer, above limit | A different manager decides |
| PENDING_APPROVAL | OFFERED or UNDER_REVIEW | Manager approves, or refuses with a reason | |
| OFFERED | ACCEPTED or UNDER_REVIEW | Claimant accepts or declines | Acceptance opens PAY and fixes exposure |
| ACCEPTED | SETTLED | Officer records simulated payment | Exposure becomes zero |
| UNDER_REVIEW | REJECTED | Officer, with a reason | |
| REPORTED, UNDER_REVIEW, INFO_REQUESTED, PENDING_APPROVAL, OFFERED | WITHDRAWN | Claimant | Before acceptance |

**Core data:** user, market, policy (seeded), claim (with version), info request + items, document metadata, assignment suggestion, reserve entry, assessment, offer, approval, promise, promise rule, working calendar, audit entry, outbox.

**Events:** one command produces one claim version and one event carrying the claim's full current state. Consumers apply an event only if its version is newer.

**Exposure:** current reserve until acceptance, then the accepted amount until paid, then zero. Rejected and withdrawn claims are zero. Shown per currency, never mixed.

---

## 4. Modules / Feature Areas

### 4.1 Promise Ledger (headline)

| Promise | Opens on | Closes on | Malaysia motor / non-motor | Singapore |
|---|---|---|---|---|
| ACKNOWLEDGE | Claim notified | Acknowledgement issued | 3 / 7 working days (10.3) | 3 business days |
| CHASE_INFO | Information requested | Information received or reminder sent | 7 / 7 (10.9) | 30 |
| ASSIGN_ASSESSOR | Documents complete | Assessor assigned | 5 / 5 (10.11) | not stated |
| ASSESS | Documents complete (restarts) | Assessment recorded | 10 / 14 (10.13) | not stated |
| STATUS_UPDATE | Claim notified, recurring | Update recorded | 21 / 21, then regularly (10.20) | varies by insurer |
| DECIDE | Final assessment | Offer or rejection | 5 / 7 (10.22) | 7 |
| PAY | Offer accepted + documents | Payment recorded | 7 / 14 (10.29) | 10 |

Bracketed numbers are paragraphs of the BNM policy document in the sources doc. "Not stated" means not stated in the passage read. **These are demonstration rules, not legal advice.** The claimant can also owe a promise (requested documents).

- **Two clocks:** the ASSESS stage clock restarts when requested documents arrive, with a reason the claimant can see. A total clock from notification never stops. Managers see restart counts.
- **Overdue** is calculated from the time, never stored.

### 4.2 Claim lifecycle and audit

State table in section 3.2. Every change writes an audit row with actor, time, old state, new state and reason.

### 4.3 Assignment

An officer must match market and line and hold enough authority. Then the lowest weighted workload wins, counting complex claims and at-risk promises as more work. The officer accepts or declines with a reason; unaccepted claims return to the open queue; a manager can override with a reason. All outcomes are logged.

### 4.4 Reserves, approval and exposure

See section 3.2 and D-10, D-11.

### 4.5 Workload and performance (Insights)

Open and overdue work per officer, promises at risk, restarts, and exposure by market and currency. Every response carries an "as of" time.

### 4.6 Screens

Claimant: report form and claim page. Officer: queue and claim workspace. Manager: approvals and overview.

---

## 5. Non-Goals

Real payments, real email or SMS, single sign-on, cloud deployment, fraud detection or machine learning, currency conversion, document storage beyond metadata, theft-specific and catastrophe rules.

---

## 6. Build Roadmap

| Phase | Scope | Exit criteria |
|---|---|---|
| P0 | Toolchain proven on this machine | Java compiles; PostgreSQL accepts a query; Kafka passes a message and survives a restart |
| P1 | Freeze: contracts, state table, event schema (30 min) | Developer approves |
| P2 | Skeleton: report, save, outbox, Kafka, Insights (30 min) | One integration test green end to end |
| P3 | Parallel build, 4 builders (110 min) | Each lane's tests pass and the developer approves each merge |
| P4 | Attack, 5 reviewers (50 min) | Every finding has a failing test or exact steps, and a ruling |
| P5 | Fix and refute (35 min) | Accepted findings fixed; a fresh reviewer fails to break the fixes |
| P6 | Prove (25 min) | Clean clone builds, tests and starts |
| P7 | Demo and walkthrough | **Deferred by the developer until the app is finished** |

**Cut order if time slips:** charts, property-specific screens, manager reassignment, four demo markets. **Never cut:** lifecycle tests, promises, outbox.

---

## 7. Decision Log

| # | Decision | Why |
|---|---|---|
| D-01 | Java / Spring Boot | Developer can do Java; one JVM toolchain also runs Kafka |
| D-02 | Two services: claims-core and insights | Different consistency and failure needs; gives Kafka a real boundary |
| D-03 | Promise Ledger is the headline | Claimants lack visibility; regulators define event-based deadlines |
| D-04 | Lifecycle includes approval and claimant acceptance | The payment deadline starts at acceptance |
| D-05 | Two clocks | A restarting deadline alone hides repeated document requests |
| D-06 | Market rules are dated; version fixed when a promise opens | Rule changes must not rewrite history |
| D-07 | One topic, key = claimId, full-state events, version check | Duplicates, old versions and missed events are handled simply |
| D-08 | Claim, audit and outbox in one transaction | Avoids a saved claim with a lost event |
| D-09 | Weighted scoring, officer accepts; no ML | No outcome data exists; reasons must be explainable |
| D-10 | Authority limit + a different manager, for reserves and settlements | Limits one person's power without blocking small claims |
| D-11 | Default reserve, officer adjusts; exposure fixed at acceptance | Exposure is never blank, and agreement fixes the amount |
| D-12 | PostgreSQL, one schema per service | Race tests run on real locking |
| D-13 | Multi-agent build, then attack, with developer rulings | Developer's choice, to show directed AI use |
| D-14 | Name: Promise | Developer's choice |
| D-15 | Production-grade bar; demo work deferred | Developer's instruction |
| D-16 | Local Kafka never deletes topics or expires logs | Deleting a topic stopped the broker for good on this Windows machine |
| D-17 | Hand-written outbox and plain SQL | Short enough to explain line by line; no framework table to defend |
| D-18 | Public source repository, app never hosted | Developer's instruction for submission |
| D-19 | Phases run in pairs | Developer's instruction |
| D-20 | Insights waits for the database without limit; bad messages are still parked | Parking every event during an outage would lose them |
| D-21 | Insights consumer group `insights-v2`; upgrade re-reads the topic once | Version 1 discarded promises |
| D-22 | An event with a promise missing who owes it is parked | Otherwise the promise vanishes from reports silently |
| D-23 | "Due within N days" means N x 24 hours | Simple warning window; shown as such on screen |
| D-24 | A missed deadline is recorded as MISSED, never cancelled away | The product exists to make missed promises visible (inbox 1) |
| D-25 | The outbox gives up on an event after bounded retries and parks it | One refused event must not stop all others (inbox 5) |
| D-26 | Login attempts are limited; demo users get separate passwords | Unauthenticated clients could slow everyone (inbox 2) |
| D-27 | Metrics are for staff only; assignment waits out database outages like Insights | Least privilege; one rule for both consumers (inbox 4, 6) |
| D-28 | Claimants see "Offer ready", not the internal approval or the manager's name | The brief keeps internal approvals from claimants (A1, inbox 3) |
| D-29 | Lane rules A2, A3, B1, B2 kept as built | Safe defaults; nothing is lost |
| D-30 | First-run intro and tour, per user in the browser, replayable | Developer asked for onboarding; no server change needed |

---

## 8. Open Questions

1. `ASSUMED:` the brief does not name the six markets. Malaysia and Singapore use sourced rules; four more carry rules labelled as demonstration data.
2. `ASSUMED:` documents are complete when every checklist item is answered, or when an officer confirms none are needed.
3. `ASSUMED:` a reserve change above the officer's limit waits for approval, and the old reserve stays effective until then.
4. `ASSUMED:` working calendars are per market; state-level weekend differences are not modelled.
5. `ASSUMED:` ports are core 8081, insights 8082, web 4200, PostgreSQL 5433, Kafka 9092.
6. `ASSUMED:` "note just demo scall asume full function" means full functionality, not just demo scale. The developer later asked for production grade.
7. Resolved by D-17.
8. Has the BNM policy been amended since the version read on 2026-11-30? Check before quoting figures.
9. Authority limits, default reserves and scoring weights are demonstration values, still to be chosen.

---

## 9. Glossary

| Term | Meaning |
|---|---|
| Reserve | Money set aside for what a claim may cost |
| Exposure | Outstanding liability on open claims |
| Promise | A recorded obligation with an owner, due date and rule |
| Stage clock / total clock | Time in the current step / time since notification |
| Outbox | A table of events saved with the change and published afterwards |
| Dead-letter topic | Where a message goes after its retries fail |
