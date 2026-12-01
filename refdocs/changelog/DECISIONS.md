# Architectural Decisions: Promise

> Format: **Decision** → **Why** → **Trade-offs / rejected**. The one-line list is in `refdocs/promise-PRD.md` section 7, with the same ids.
> **Drafted by AI from the design session.** "Developer's words" are quoted exactly. "Not recorded here" means the developer gives that reason on request, and nobody may invent one.

---

### D-01: Java / Spring Boot
**Decision:** Java 25, Spring Boot 4.2. **Why:** the broker needs a JVM anyway, and Spring Kafka includes retries and dead-letter handling. **Rejected:** C#/.NET, which would need two toolchains here.
**Developer's words:** "i could do java but also i want whats best for the system"

### D-02: Two services
**Decision:** claims-core and insights. **Why:** claims need strict consistency, reporting does not, and a reporting failure must not stop intake. **Trade-off:** one more app to run, and figures can lag. **Rejected:** a monolith (harder to justify Kafka inside one app); four microservices (more setup and failure cases than the time allows).
**Developer's words:** "debating between 1 and 3 but microservises and more best practices yes? i want the best practice one"; chose two services after the research.

### D-03: Promise Ledger is the headline
**Decision:** model deadlines as records shown to claimants, officers and managers. **Why:** poor explanations and chasing for updates are recurring complaints in the cited studies, and regulators define deadlines with different start events. **Trade-off:** more domain logic. **Not claimed:** that deadline tracking is new; a public project already advertises SLA breach monitoring.
**Developer's words:** not recorded here

### D-04: Lifecycle includes approval and acceptance
**Decision:** PENDING_APPROVAL, OFFERED and ACCEPTED are explicit. **Why:** the payment deadline starts at acceptance. **Corrects:** the AI's first model, which had no claimant acceptance.
**Developer's words:** not recorded here

### D-05: Two clocks
**Decision:** the stage clock restarts when requested documents arrive; the total clock never stops. **Why:** it follows our reading of the BNM wording while exposing repeated requests. **Rejected:** pause and resume; a clock that never stops; manager approval for each further restart.
**Developer's words:** "i think 1 but compare with what top campanies does"; confirmed after the comparison.

### D-06: Dated rules, version fixed at opening
**Decision:** a promise keeps the rule version it opened with. **Why:** a rule change must not turn a kept promise into a broken one. **Trade-off:** old versions must be kept.
**Developer's words:** not recorded here (accepted as part of design part 2)

### D-07: Full-state events on one topic
**Decision:** `claims.events.v1`, key = claimId; apply only newer versions; totals calculated from rows. **Why:** duplicates are harmless and a later event repairs a missed one. **Trade-off:** larger messages and a shared, versioned format. **Overrides:** the AI's first proposal of a handled-event table. **Rejected:** change-only events; ID-only events.
**Developer's words:** not recorded here

### D-08: Transactional outbox
**Decision:** claim, audit and outbox rows commit together. **Why:** writing to the database and Kafka separately can lose events. **Trade-off:** delivery is at least once, so consumers must tolerate repeats.
**Developer's words:** not recorded here

### D-09: Weighted assignment, no ML
**Decision:** rule filter, then weighted workload, with reasons; the officer accepts. **Why:** there is no outcome data to learn from. Outcomes are logged for later. **Rejected:** ML, fewest open claims, round robin, manager approval of every suggestion.
**Developer's words:** "auto assign with reasoning and approval is kinda okay like 1 + 2"; "interms of data or machine learning which one is the best? i assume 1"

### D-10: Authority limit plus a different manager
**Decision:** applies to settlements and reserves. **Why:** a documented vendor workflow does the same for both. **Rejected:** any officer; manager always.
**Developer's words:** "1 is okay or maybe 3 depending how the system works in real world"

### D-11: Reserve and exposure
**Decision:** default reserve at report, officer adjusts with a reason; exposure becomes the accepted amount at acceptance. **Rejected:** using the claimed amount; switching when the offer is made.
**Developer's words:** not recorded here

### D-12: PostgreSQL
**Decision:** PostgreSQL 17, one schema and one database user per service. **Why:** concurrency claims must be tested on the real engine. **Rejected:** H2; both by profile.
**Developer's words:** not recorded here

### D-13: Multi-agent process
**Decision:** parallel builders first, then attack-heavy review. **Trade-off:** more code to read, so anything unexplainable is removed.
**Developer's words:** "many agents and skills i prefer cause that would show my ai usage skill"; "phases starting with max parrallel builders and change to , attack-heavy at the end"

### D-14: Name
**Decision:** Promise.
**Developer's words:** "just do Promise , i think can justify why"

### D-15: Production grade, demo deferred
**Decision:** the PRD section 2.1 bar is binding; demo work waits.
**Developer's words:** "yes a want prodcution grade and best practices"; "work on demo part after the system or app it self is finish, i have other plans"

### D-16: Guarded local Kafka
**Decision:** `delete.topic.enable=false`, no time or size retention, no compaction of our topic. Reset by using a new data folder; rebuild Insights by re-sending claim state. **Why:** a default broker stopped with `AccessDeniedException` on topic deletion and could not restart (STATUS, P0). **Trade-off:** the log only grows, which suits local use only. Production Kafka would run on Linux with normal retention.
**Developer's words:** "i agree with the all 4" (ruling on the questions AI asked after testing; reason not recorded here)

### D-17: Hand-written outbox and plain SQL
**Decision:** about 80 lines of relay using `JdbcClient`; no ORM and no Spring Modulith. **Why:** every query and the publish order can be read and explained, and publication is tied to the claim version. **Rejected:** Spring Modulith 2.2's outbox mode, which tracks delivery per listener and needs more framework knowledge to defend.
**Developer's words:** "Keep, fix it" (ruled in P4, after finding 5)

### D-18: Public repository, no hosting
**Decision:** source at a public GitHub repository; the app runs locally only.
**Developer's words:** "the repo needs to be public for submission"; "the email said it needs to be public so just follow what he say bro, it just means no hosting"

### D-19: Phases run in pairs
**Decision:** P1+P2, then P3+P4, then P5+P6. The contract check moves to the end of its pair. **Trade-off:** a contract mistake is found after the skeleton is built, which is cheap to fix.
**Developer's words:** "make it 2 p at a time so next should be p1 and p2"

### D-20: Insights behaviour (lane C), covering D-20 to D-23
**Decisions:** D-20 wait for the database without limit, while messages the database refuses and malformed messages are parked at once; D-21 consumer group `insights-v2`, so an upgrade re-reads the topic once; D-22 park an event whose promise lacks `owedBy`; D-23 a day in `withinDays` is 24 hours. **Trade-off for D-20:** a permanent database fault stops that consumer until fixed. Proposed by the lane C builder, recommended by AI.
**Developer's words:** "accept all"; reasons not recorded here

### D-21: Consumer group `insights-v2`
See D-20.

### D-22: Promise without `owedBy` is parked
See D-20.

### D-23: A day in `withinDays` is 24 hours
See D-20.

### P4 rulings (delegated): D-24 to D-29
**How these were decided:** the developer delegated the choice: "u suggest best one, make sure has solid reasoning"; "u suggest best one, make sure has solid reasoning then just justify". The reasoning below is **the AI's**, adopted by the developer by delegation. The developer gives their own reasons on request.

### D-24: Missed deadlines stay recorded
**Decision:** a promise that is overdue when it is closed, cancelled or replaced gets the outcome MISSED, stays in the event, and is counted for managers. **Why (AI):** the Promise Ledger exists to make missed promises visible; erasing them reopens the loophole D-05 was made to expose. **Rejected:** KEPT_LATE (it was not kept).

### D-25: Bounded outbox retries
**Decision:** an event that fails to send a set number of times is parked and the relay moves on; events carry only open and recently closed promises so they cannot grow without limit. **Why (AI):** a silent stall of all reporting is worse than one parked event. **Keeps D-17.**
**Developer's words on D-17:** "Keep, fix it"

### D-26: Login limits
**Decision:** failed logins limited per username and per address; each demo user has its own generated password. **Why (AI):** password checks are deliberately slow, so unlimited attempts let anyone slow the service.

### D-27: Metrics and outages
**Decision:** `/actuator/metrics` for staff only; the assignment listener waits out database failures like Insights (D-20). **Why (AI):** least privilege; one behaviour for both consumers.

### D-28: What claimants see of approval
**Decision:** the claimant's timeline shows "Offer ready" with no approver name; approval steps stay internal. **Why (AI):** the brief keeps internal approvals from claimants. **Changes:** lane decision A1.

### D-29: Lane rules kept
**Decision:** A2 (new timeline entries hidden from claimants until allowed), A3 (fresh assessment after new information), B1 (expired suggestions go to the open queue), B2 (a decliner may still pick the claim later). **Why (AI):** safe defaults, and no claim is ever lost.

### D-30: First-run intro and tour
**Decision:** three slides, then a spotlight tour of real controls, per role. Remembered per user in the browser (a "seen" flag only, kept in memory if storage is blocked). "Show the intro again" is in the header for everyone. The page behind is inert meanwhile. No library. **Why (AI):** a first-time user gets no explanation of the screens; browser storage needs no backend change. **Trade-off:** a new browser shows it again, and it is more web code to explain.
**Developer's words:** "pls do /azimskill:onboarding on the app"

---

## Working assumptions (`ASSUMED:`)

See PRD section 8, items 1-6. Confirm or remove each one before building on it.
