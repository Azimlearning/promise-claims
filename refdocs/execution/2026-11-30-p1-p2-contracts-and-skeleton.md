# Execution: P1 + P2 Contracts and Skeleton

> Plan: `refdocs/plans/2026-11-30-p1-p2-contracts-and-skeleton.md`.

## Tasks

1. **Contracts** in `contracts/`. **Verify:** YAML and JSON parse.
2. **Local services** `scripts/dev.ps1`. **Verify:** `up` starts PostgreSQL and Kafka; each service user reaches only its own schema.
3. **Build skeleton** (Maven parent, two modules). **Verify:** `mvnw -q -DskipTests package`.
4. **claims-core slice.** **Verify:** `mvnw -pl claims-core verify`.
5. **insights slice.** **Verify:** `mvnw -pl insights verify`.
6. **Live check** `scripts/smoke.ps1` with both jars running. **Verify:** exposure equals the default reserve.

## Wrap-up

- [x] STATUS, changelog, ADRs, journal and this doc updated with real results

## What differed

- Built in the main session, not by a builder agent: one thin slice did not need a hand-off.
- Tests use the local services directly instead of Testcontainers, because there is no Docker here.
- The contract linter was not run (the download was blocked); parsing and reference checks were used.
- A sabotage check was added early because every test passed first time.
- `mvnw` was not exercised; the portable Maven 3.10.2 was used.
