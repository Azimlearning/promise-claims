# Promise: Changelog

> Add an entry after every session that changed code, a decision or a plan. Newest first. Lines: Changed, Decided, Deviations, Verified, Known issues / next steps. "Verified" names what was run and its result.

## [Unreleased]

### 2026-12-01: Docker build no longer downloads Maven
- **Changed:** `deploy/service.Dockerfile` builds from the official Maven image.
- **Why:** a CI run failed when Maven's server answered 429 to the wrapper's download.
- **Verified:** by CI only; this machine has no Docker.

### 2026-12-01: README front page
- **Changed:** README rewritten; logo and six screenshots in `docs/readme/`.
- **Verified:** 22 local links resolve; 15 badge images load.

### 2026-12-01: first-run intro and tour
- **Changed:** `web/src/app/onboarding/`, app shell, two screens marked for the tour, styles.
- **Decided:** D-30.
- **Deviations:** the stylesheet is not checked by a unit test; the headless browser check covers it.
- **Verified:** 161 web tests, production build, headless check (see STATUS).
- **Known issues / next steps:** the "seen" flag is per browser.

### 2026-12-01: refute fixes, remaining tests, Compose, CI and merge
- **Changed:** findings 16-18 fixed; tests for findings 7, 8 and 10-15; Docker Compose and CI; README rewritten; `scripts/start.ps1`; merged to `main` and pushed.
- **Decided:** developer accepted findings 7-15, approved the contracts and the merge, and asked for no further local tests or live check.
- **Deviations:** P5 and P6 ran from prompts without their own plan and execution documents. The final merged code was verified by CI only.
- **Verified:** CI run 46538186571 on `7c807d7`: claims-core 254, insights 45, web 146, no failures; Compose smoke check passed.
- **Known issues / next steps:** see STATUS, Known gaps.

### 2026-12-01: P5 fixes
- **Changed:** findings 1 to 6 fixed by three builders (core, Insights, web); contract additions (MISSED, missed count, officer list, sign-in 429); one demo password per user.
- **Decided:** D-24 to D-29, delegated by the developer to the AI.
- **Deviations:** P5 migrations were first numbered V13 and V14 and had to become V30 and V31 (preflight question 5 now says why).
- **Verified:** 283 backend and 146 web tests; live check on an upgraded database. Every fix's proof test failed before the fix and passes after.
- **Known issues / next steps:** refute review; findings 7 to 15; P6.

### 2026-12-01: P3 build and P4 attack
- **Changed:** shared kernel; lanes A (lifecycle, promises, approvals), B (assignment), C (Insights reports), D (Angular app), merged on `p3-integration`. Builder and reviewer prompts saved in `refdocs/prompts/`.
- **Decided:** D-20 to D-23 (Insights behaviour). Lane A and B decisions await rulings.
- **Deviations:** see the P3 + P4 execution doc.
- **Verified:** 255 backend and 135 web tests; live check; each lane's sabotage; 4 attack reviews. Details in STATUS.
- **Known issues / next steps:** six findings to rule on (one high). Docs had drifted behind the code during P3; caught by the panel examiner (question 14).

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
