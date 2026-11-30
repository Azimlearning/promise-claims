# Promise: Changelog

> Add an entry after every session that changed code, a decision or a plan. Newest first. Lines: Changed, Decided, Deviations, Verified, Known issues / next steps. "Verified" names what was run and its result.

## [Unreleased]

### 2026-11-30: P1 + P2 contracts and skeleton
- **Changed:** contracts; claims-core (sign-in, report, audit, outbox, relay); insights (event view, exposure); local service and smoke scripts; build lock.
- **Decided:** D-17 (awaiting ruling), D-18, D-19.
- **Deviations:** see the execution doc.
- **Verified:** 14 + 6 tests pass; live check passes; 17 of 17 sabotaged safeguards caught; database users isolated. Commands are in STATUS.
- **Known issues / next steps:** shared kernel, then P3 lanes. Login rate limit and contract review are open.

### 2026-11-30: Design session and scaffold
- **Changed:** created the doc set, agent definitions, commands, secret hook, settings, journal and ruling inbox. No application code.
- **Decided:** D-01 to D-16.
- **Deviations:** eight agents instead of the scaffold's usual two to four, to match the approved playbook. No parity doc, because the surfaces share contracts rather than mirror each other.
- **Verified:** secret hook exits 2 on a planted token and 0 on clean and malformed input; brief is git-ignored; no company name in committable files; PRD and ADR ids match; no unfilled template tokens. P0 results are in STATUS: Java, Maven, Node, PostgreSQL and guarded Kafka pass; default Kafka fails on topic deletion.
- **Known issues / next steps:** write the P1 plan and execution docs, then freeze the contracts. Fill the `TODO(dev)` reasons.
