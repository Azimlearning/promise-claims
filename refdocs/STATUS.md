# Promise: Build Status

> Read this first. Phases come from `refdocs/promise-PRD.md` section 6. Status never rounds up.

**Right now:** the planned phases P0 to P6 are done and on `main`. The developer has tried the app on localhost. P7 (demo) is deferred. What is still unproven or left out is listed under Known gaps.

## Phase checklist

| Phase | Scope | Status |
|---|---|---|
| P0 | Toolchain proven | ✅ Done, with a Kafka restriction (D-16) |
| P1 | Freeze contracts | ✅ Done; checked and approved by the developer |
| P2 | Skeleton | ✅ Done |
| P3 | Parallel build | ✅ Done |
| P4 | Attack | ✅ 5 reviewers; 15 findings filed with proof |
| P5 | Fix and refute | ✅ Done: findings 1-8 and 10-18 fixed or tested; 9 left unproven by ruling |
| P6 | Prove | ✅ Done: CI proves a fresh checkout builds, tests and starts in Docker; the developer tried the app on localhost |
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
| 2026-12-01 | P5 lanes | Each lane rerun by the main session | Core 239/239, Insights 44/44, web 146/146 |
| 2026-12-01 | P5 integration | `mvn test` after merging | 283/283 |
| 2026-12-01 | P5 live check | `scripts/smoke.ps1` on the existing local database | First run: claims-core refused to start (V13, V14 below an applied V20). Renumbered to V30, V31; then passed |
| 2026-12-01 | Refute review | A fresh reviewer tried to break the P5 fixes | 5 held; 3 gaps (findings 16-18), fixed in `d25f16a` |
| 2026-12-01 | CI, first run | GitHub Actions on `e52ce07` | Web, backend and Compose passed |
| 2026-12-01 | CI, refute fixes | GitHub Actions on `ac461c7` | Web, backend and Compose passed |
| 2026-12-01 | CI, final | GitHub Actions run 46538186571 on `7c807d7` | claims-core 254, insights 45, web 146: no failures; Compose started the platform, reported a claim and showed exposure MYR 5,000.00 |
| 2026-12-01 | Manual check | Developer ran the app on localhost (`scripts/start.ps1` logs show a clean start) | Developer reported it looks good; steps not recorded |
| 2026-12-01 | Onboarding | Web tests and build | 161 of 161 passed; initial bundle 300.87 kB |
| 2026-12-01 | Onboarding in a headless browser | Three roles at 1440x900 and 390x844, light and dark | Slides aligned, every tour stop on screen, not shown again after signing in again, replay works, reduced motion respected, no page errors. Two layout faults found and fixed first |

The merged result of `d25f16a` and `7c807d7` was checked by CI only; the developer asked for no further local tests or live check.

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

Not tested in P0: log expiry, compaction and long runs.

## Known gaps

- No browser accessibility audit; the steps of the manual check were not recorded.
- Demo data has one motor policy only, so a property claim cannot be tried by hand (accepted by the developer).
- One officer and one manager are seeded.
- Finding 9: the reports' single-snapshot guarantee has no test.
- Open questions from the last fixes, not yet ruled: claimants see the handling officer's name on the claim; behind the web proxy all users share one address for the sign-in limit; a sign-in can wait briefly for others being checked.
- Holidays seeded for 2026-2027 only. No lint command. Backend tests need local services or CI.
- Open `ASSUMED:` items: PRD section 8, items 1-6.
- Many journal rows and decisions record no developer reason; the developer gives them on request.
- Demonstration values (limits, default reserves, weights) chosen by AI, not reviewed.
- Low free disk on the development machine (about 2 GB).
