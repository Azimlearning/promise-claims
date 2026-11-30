# Promise: Build Status

> Read this first. Phases come from `refdocs/promise-PRD.md` section 6. Status never rounds up.

**Right now:** every flow in the contracts is built on branch `p3-integration` (not yet in `main`). P4 found 6 problems, filed in `rulings/inbox.md`; one is high severity (an overdue promise can be erased). Next: the developer rules on the findings, then P5 fixes the accepted ones.

## Phase checklist

| Phase | Scope | Status |
|---|---|---|
| P0 | Toolchain proven | ✅ Done, with a Kafka restriction (D-16) |
| P1 | Freeze contracts | 🔶 Written and parsed; not reviewed by the developer, who said to proceed. No full OpenAPI linter run |
| P2 | Skeleton | ✅ Done |
| P3 | Parallel build | ✅ Done on `p3-integration`: 255 backend + 135 web tests pass; live check passes. Web app never run against the live backend |
| P4 | Attack | 🔶 4 of 5 reviewers reported; 6 findings await rulings; sabotage review still running |
| P5 | Fix and refute | ⬜ Not started |
| P6 | Prove | ⬜ Not started |
| P7 | Demo and walkthrough | ⬜ Deferred by the developer |

⬜ Not started · 🔶 In progress · ✅ Done (built and verified) · ⛔ Blocked

## Verification ledger

| Date | What | How | Result |
|---|---|---|---|
| 2026-11-30 | Secret hook | Planted token, clean input, malformed input | Exit 2, 0, 0 as expected |
| 2026-11-30 | Confidentiality | `git check-ignore` on the brief; name search over committable files | Brief ignored; no matches |
| 2026-11-30 | claims-core | `mvn -pl claims-core -am test` | 14 of 14 passed on real PostgreSQL and Kafka |
| 2026-11-30 | insights | `mvn -pl insights -am test` | 6 of 6 passed |
| 2026-11-30 | Database isolation | Each service user tried the other's schema | Refused both ways |
| 2026-11-30 | Live check | `scripts/smoke.ps1`, both apps as processes | Claim reached Insights; claims accepted with Insights stopped; caught up after restart |
| 2026-11-30 | Sabotage | 17 safeguards removed one at a time in a copy | 17 caught. Two early misses were errors in the sabotage itself, redone by hand |
| 2026-11-30 | Memory | Live check | About 217 MB per app; 1.6 GB RAM free afterwards |
| 2026-12-01 | Lane reruns | Each lane's tests rerun by the main session | A 117/117, C 36/36, D 135/135 |
| 2026-12-01 | Integration | `mvn test` on all merged lanes | First run: 14 errors (lane B test deleted append-only promises); after fix 255/255 |
| 2026-12-01 | Live check | `scripts/smoke.ps1` on the merged build | Passed; Insights recovered 35 s after a crash (first run failed: test waited less than Kafka's 45 s session timeout) |

## Toolchain results (P0, 2026-11-30)

| What | How | Result |
|---|---|---|
| Downloads | Published checksums for JDK, Maven, Kafka, Node | All matched |
| PostgreSQL files | Authenticode signature on three files | Valid, EnterpriseDB (no checksum file found for the archive) |
| Java | Compiled and ran a class | 25.0.5.1 LTS |
| Maven, Node | Version commands | Maven 3.10.2 on Java 25; Node 24.22.3 |
| PostgreSQL | `select version()` on 5433; wrong password | 17.12; wrong password rejected |
| Kafka | Produce and consume two keyed messages | Passed; about 360 to 400 MB RAM |
| Kafka hard kill | Kill, restart, read again | Both messages read; restart took 12 to 14 s |
| Kafka topic delete, default config | Delete topic | **Failed: `AccessDeniedException`, broker stopped and could not restart** |
| Kafka guarded config | Delete topic, hard kill, restart | Delete refused, broker stayed up, messages read, no errors |
| Kafka small-footprint config | Same tests again | Passed; data folder 28 MB instead of 1.1 GB |

Not tested: log expiry, compaction, long runs, broker and two Spring apps together, Spring Boot or Angular builds, Compose.

## Known gaps

- Open findings 1 to 6 in `rulings/inbox.md`. Tests need the local services. No lint command yet. Compose and CI are P6.
- Web app not run against the live backend; no browser accessibility audit.
- Holidays seeded for 2026-2027 only.
- Open `ASSUMED:` items: PRD section 8, items 1-6.
- `TODO(dev)` reasons in `AI_JOURNAL.md` and *to be written* reasons in DECISIONS.
- Demonstration values (limits, default reserves, weights) not chosen.
- Low free disk on the development machine (about 5 GB). Maven and npm downloads will use more.
- A file-structure document is worth writing once code exists.
