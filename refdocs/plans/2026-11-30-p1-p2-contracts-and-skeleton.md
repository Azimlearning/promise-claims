# Plan: P1 + P2 Contracts and Skeleton

> Phases P1 and P2 of `refdocs/promise-PRD.md` section 6, run together at the developer's request ("make it 2 p at a time"). Execution doc: `refdocs/execution/2026-11-30-p1-p2-contracts-and-skeleton.md`.

## Why this exists

Four builders will work at once in P3. They need one agreed contract, and proof that a claim travels from REST to the database, through Kafka, to Insights.

## What's already covered

Toolchain (P0). Design decisions D-01 to D-16.

## Scope

**In:** OpenAPI for both services, event example, state table; sign-in with signed tokens; report a claim; default reserve; audit and outbox in the same transaction; relay; Insights view and exposure; error format; correlation ID; tests; local start and stop scripts.

**Out (P3):** every other command, promise rules, assignment, approvals, Angular. **Out (P6):** Compose and CI.

## Approach

Plain SQL with `JdbcClient`, so every query can be read and explained. A hand-written outbox. Tests run on real PostgreSQL and Kafka with a fresh schema and topic each run.

## Risks & unknowns

| Risk | Confidence | Mitigation |
|---|---|---|
| Spring Boot 4 APIs differ from memory | High likelihood | Generated reference project and current docs |
| Contract approval moves after P2 | Accepted by pairing phases | P2 builds one thin slice, so contract edits stay cheap |
| Disk and RAM | Known | One build at a time |

## Definition of done

- A claim reported over HTTP appears in Insights exposure, with both apps running as separate processes
- Repeating the request with the same key creates one claim
- Killing the relay's access to Kafka loses nothing
- Duplicate and old events do not change Insights; a malformed event reaches the dead-letter topic
- A user cannot report on another person's policy
- Developer approves the contracts
