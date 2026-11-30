# Execution: P0 Toolchain

> Plan: `refdocs/plans/2026-11-30-p0-toolchain.md`. Results are recorded in `refdocs/STATUS.md`.

## Tasks

1. **Install portable tools** into `%USERPROFILE%/tools/promise` with checksum checks. **Verify:** the installer prints `ALL_DONE`.
2. **Java and Maven.** **Verify:** a Java file compiles and runs; `mvn -version` reports Java 25.
3. **Node.** **Verify:** `node --version` reports v24.22.3.
4. **PostgreSQL** on port 5433. **Verify:** `select version()` returns PostgreSQL 17.
5. **Kafka** single node, KRaft. **Verify:** produce and consume one keyed message.
6. **Restart Kafka.** **Verify:** the same message is read again.
7. **Stop everything** and delete archives. **Verify:** no listeners on the ports; free disk recorded.

## Wrap-up

- [x] STATUS ledger, changelog and this doc updated with real results

## What differed

- Kafka was started by its Java class, not the Windows scripts; the scripts were not tested.
- Added after task 6: a topic-deletion test, which failed, then a guarded configuration, which passed (D-16).
- Kafka download moved to Apache's CDN because the first mirror was slow.
