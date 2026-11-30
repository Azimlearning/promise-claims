# Plan: P0 Toolchain

> Phase P0 of `refdocs/promise-PRD.md` section 6. Execution doc: `refdocs/execution/2026-11-30-p0-toolchain.md`.

## Why this exists

The design depends on Kafka and PostgreSQL running on a Windows machine with no Docker, little free RAM and little disk. If that fails, the design changes, so it is proven before any application code.

## What's already covered

Git, Node 24.11 (too old for the Angular 22 CLI), npm, Python and the GitHub CLI are present.

## Scope

**In:** portable JDK, Maven, Kafka, PostgreSQL and Node; checksum verification where published; one message through Kafka; one query on PostgreSQL; a broker restart.

**Out:** application code (P2), system PATH changes and Windows services (not needed), Docker (not available here; Compose may be tested in CI later).

## Approach

Install into one user folder and test each tool by running it. Keep Kafka on one node in KRaft mode with a small heap.

## Risks & unknowns

| Risk | Confidence | Mitigation |
|---|---|---|
| Kafka scripts fail on Windows | Unknown until run | Start the Java class directly; fall back to an earlier version |
| Kafka file locks on Windows during log deletion | Known risk from general knowledge, not tested | Do not rely on compaction; rebuild Insights by re-sending claim state |
| Disk fills | High likelihood | Delete archives after verification; check free space |
| PostgreSQL archive has no published checksum | Observed | Check the binary's signature and record its hash |

## Definition of done

- A Java 25 file compiles and runs
- Maven reports Java 25
- PostgreSQL answers a query on port 5433
- A Kafka message is produced and consumed, and survives a broker restart
- Node reports 24.22.3
