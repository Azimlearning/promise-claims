# Promise: Build Status

> Read this first. Phases come from `refdocs/promise-PRD.md` section 6. Status never rounds up.

**Right now:** no application code exists. Docs and agent configuration are written. P0 (toolchain) is done. Next: P1, freeze the contracts. P1 still needs a plan and execution doc.

## Phase checklist

| Phase | Scope | Status |
|---|---|---|
| P0 | Toolchain proven | ✅ Done, with a Kafka restriction (D-16) |
| P1 | Freeze contracts | ⬜ Not started |
| P2 | Skeleton | ⬜ Not started |
| P3 | Parallel build | ⬜ Not started |
| P4 | Attack | ⬜ Not started |
| P5 | Fix and refute | ⬜ Not started |
| P6 | Prove | ⬜ Not started |
| P7 | Demo and walkthrough | ⬜ Deferred by the developer |

⬜ Not started · 🔶 In progress · ✅ Done (built and verified) · ⛔ Blocked

## Verification ledger

| Date | What | How | Result |
|---|---|---|---|
| 2026-11-30 | Secret hook | Planted token, clean input, malformed input | Exit 2, 0, 0 as expected |
| 2026-11-30 | Confidentiality | `git check-ignore` on the brief; name search over committable files | Brief ignored; no matches |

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

- No application code or tests; build, test and lint commands are not set.
- Open `ASSUMED:` items: PRD section 8, items 1-6.
- `TODO(dev)` reasons in `AI_JOURNAL.md` and *to be written* reasons in DECISIONS.
- Demonstration values (limits, default reserves, weights) not chosen.
- Low free disk on the development machine (5.3 GB after P0; two spent Kafka test folders still hold about 2.2 GB). Maven and npm downloads will use more.
- A file-structure document is worth writing once code exists.
