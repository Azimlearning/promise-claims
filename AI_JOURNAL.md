# AI Working Journal

A running log of what was asked, what AI produced, and what was accepted, challenged or overridden.

- Facts are drafted by AI from the session. **The developer's reason is written only by the developer**, or quoted exactly from what they typed.
- A dash in the reason column means no reason is written here; the developer gives it on request.
- AI mistakes stay in the log.

## 2026-11-30: design session (before any application code)

| # | Asked | AI produced | Ruling | Developer's reason | Evidence |
|---|---|---|---|---|---|
| 1 | Start the project and brainstorm how to use AI | Read the brief, emails and poster; recommended one builder and one attacker | Overridden: many agents | "many agents and skills i prefer cause that would show my ai usage skill" | D-13 |
| 2 | (machine check) | **AI mistake:** said there was no .NET or Java. A second check found runtimes without SDKs | Corrected by AI | n/a | session |
| 3 | Documentation size | Recommended about 6 files | Overridden: full set | — | this repo |
| 4 | Agent team | Recommended debate, build, attack | Overridden: parallel builders first, attack-heavy at the end | "phases starting with max parrallel builders and change to , attack-heavy at the end" | D-13 |
| 5 | Scope | Assumed demo scale | Overridden: full function | "note just demo scall asume full function" | PRD 1, 2.1 |
| 6 | Service split | Recommended a monolith | Challenged; AI changed its recommendation to two services after research | "debating between 1 and 3 but microservises and more best practices yes? i want the best practice one" | D-02 |
| 7 | "do reseacrh om similar cases and see what answer or implimentation is uniqe, solve a real problem and is the best" | Compared regulators, vendors and public repos; proposed the Promise Ledger | Accepted | — | D-03 |
| 8 | (from 7) | **AI mistake found:** its first lifecycle had no claimant acceptance, though payment is timed from it | Design corrected | — | D-04 |
| 9 | (from 7) | **Misleading search summary:** implied a claims deadline fell from 14 to 5 days; the article appears to be about complaints | Left out | n/a | sources doc |
| 10 | Assignment | Offered three separate options | Challenged: combine suggestion with human acceptance | "auto assign with reasoning and approval is kinda okay like 1 + 2" | D-09 |
| 11 | Clock rule | Recommended a restarting clock | Challenged: compare with other companies; became two clocks | "i think 1 but compare with what top campanies does" | D-05 |
| 12 | Scoring | Recommended weighted workload | Challenged: is ML better? Kept weighted scoring after research | "interms of data or machine learning which one is the best? i assume 1" | D-09 |
| 13 | Events | **AI overrode its own earlier design:** version checks replaced a handled-event table | Accepted | — | D-07 |
| 14 | Demo | Proposed a demo plan and a movable clock | Deferred until the app is finished | "i have other plans" | D-15 |
| 15 | Name | Offered three names | Overridden: Promise | "just do Promise , i think can justify why" | D-14 |
| 16 | Quality bar | (developer instruction during planning) | Set by the developer | "yes a want prodcution grade and best practices" | D-15 |
| 17 | Install tools and test Kafka | Found that deleting a topic stops Kafka for good on Windows; proposed a guarded configuration | Accepted | "i agree with the all 4" | D-16, STATUS |
| 18 | (from 17) | **AI mistakes:** its installer could treat a partial download as complete (fixed), and a slow mirror was used at first | Corrected by AI | n/a | session |
| 19 | (from 17) | **AI mistake:** recorded 7 GB free before measuring; it was 4.4 GB. Kafka index files were the cause; the config was reduced | Corrected by AI | n/a | STATUS |
| 20 | "make it 2 p at a time" | Re-planned the phases in pairs | Set by the developer | "make it 2 p at a time so next should be p1 and p2" | D-19 |
| 21 | P1 contracts | Wrote the contracts. **AI mistake:** used an invalid OpenAPI shortcut 15 times; its own check found it | Corrected by AI. Developer said "okay whenevr u can just proceed"; not recorded as a review | — | contracts/ |
| 22 | P2 skeleton | Built report, outbox, relay and Insights exposure. Chose a hand-written outbox over Spring Modulith | Awaiting ruling | — | D-17 |
| 23 | (from 22) | **AI mistakes:** the start script hung waiting for the database server; a test command hung at a password prompt | Corrected by AI | n/a | scripts/dev.ps1 |
| 24 | (from 22) | All 20 tests passed first time, so AI broke 17 safeguards one at a time in a throwaway copy. All were caught. **AI mistake:** two reported misses were bad sabotage edits, redone by hand | Own check by AI | n/a | STATUS |
| 25 | Repository | Recommended the name promise-claims and a private repository | Name accepted; private overridden: public | "the email said it needs to be public so just follow what he say bro, it just means no hosting" | D-18 |
| 26 | P3 lane C | Builder agent built Insights reports (36 tests). AI reran the tests itself and read the code before recommending; proposed four behaviours, one contradicting the PRD | Accepted | "accept all" | D-20 to D-23 |
| 27 | P3 lanes A, B, D | Three builder agents stopped mid-work on a usage limit; their commits were kept and they were resumed | n/a | n/a | session |
| 28 | P3 integration | Merging the lanes found a conflict: lane B's test deleted promises that lane A made append-only | Test fixed, rule kept | — | commit a5bb3da |
| 29 | P4 attack | Five reviewer agents attacked the merged code; findings need proof and wait for rulings | Awaiting rulings | n/a | rulings/inbox.md |
| 30 | (from 29) | **AI design flaw found by AI:** the promise ledger erased overdue deadlines, re-opening the restart loophole the product exists to expose | Awaiting ruling | — | inbox 1 |
| 31 | (from 29) | **AI mistake found by AI:** the outbox relay the AI wrote in P2 can be blocked forever by one refused event | Awaiting ruling | — | inbox 5 |
| 32 | (from 29) | **Docs drift:** STATUS still said P3 had not started; found by the panel examiner | Corrected by AI | n/a | STATUS |
| 33 | P4 rulings | Developer delegated the rulings; AI accepted all six findings, changed A1, kept A2, A3, B1, B2, and added an officer list and one timestamp per command | Delegated to AI | "u suggest best one, make sure has solid reasoning"; "Keep, fix it" (D-17); "After P5 fixes" (merge) | D-24 to D-29 |
| 34 | P5 fixes | Three builder agents fixed findings 1 to 6; each proof test shown failing first. AI reran every lane and the merged suite | Done | n/a | STATUS |
| 35 | (from 34) | **AI mistake:** the fixes added migrations numbered below one already applied, so the app would not start on upgrade. Tests could not see it; the live check did | Corrected by AI; rule added to preflight | n/a | commit 5818b82 |
| 36 | Sabotage findings 7-15 | AI recommended adding tests for nine untested safeguards | Accepted | "accept 7-15, proceed, lets get this project done pls" | inbox 7-15 |
| 37 | Refute review | A fresh reviewer broke D-28 and part of D-26 after P5; the fixes were incomplete | Fixed under the existing rulings | n/a | inbox 16-18 |
| 38 | Contracts approval | Asked whether P1 needed a formal review | Approved | "p1 is okay no need formal review i checked and its okay" | contracts/ |
| 39 | Merge and push | Asked before merging to main and pushing to the public repository | Approved | "okay merg into main and push" | main |
| 40 | Last verification | AI planned to rerun all tests and a live check | Overridden: merge, push and let CI check | "i dont think need todo any more test, just merge , no need live check" | CI run on 7c807d7 |
| 41 | CI on the final merge | Web, backend and Compose passed; 254 + 45 backend and 146 web tests | n/a | n/a | STATUS |
| 42 | "how do i test the system my self via localhost" | **AI mistake found:** the README's local steps never left the services running. Added a start script | Tried by the developer | "i have tested the app myself looks good" | scripts/start.ps1 |
| 43 | Property data for manual testing | AI recommended adding a property policy to the demo data | Rejected: not needed | "2- its fine" | STATUS |
| 44 | Reasons in this journal | AI recommended writing the developer's reasons here, since the brief asks for brief reasoning | Overridden: given on request, not written here | — | this file |
| 45 | Stale notes | AI found run notes and a "generated web client" claim that were no longer true | Accepted | "small fix, sure can fix" | CLAUDE.md |
| 46 | First-run onboarding | AI built a three-slide intro and a spotlight tour per role, with tests; its browser check found two layout faults, which it fixed | Requested by the developer | "pls do /azimskill:onboarding on the app and also /azimskill:readme-setup" | D-30 |
| 47 | README as a front page | AI rewrote the README with a logo, badges, a diagram, measured results, honest limits and six screenshots taken headlessly from the running app | Requested by the developer | "pls do /azimskill:onboarding on the app and also /azimskill:readme-setup" | README.md, docs/readme/ |
| 48 | CI failure after the push | A Docker build failed because Maven's server rate-limited the build tool download; the rerun passed. AI proposed building from the Maven image | Accepted | "go" | deploy/service.Dockerfile |
