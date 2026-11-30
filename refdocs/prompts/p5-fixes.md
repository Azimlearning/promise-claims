# P5 fix prompts

The rules in `refdocs/prompts/p3-common.md` apply, with these changes:
- Your worktree is the one named in your lane below, already on its branch at `e3c735f`, which includes the P5 contract changes.
- Fix **only** what your lane lists. Each item traces to a ruling in `refdocs/changelog/DECISIONS.md` (D-24 to D-29) and a finding in `refdocs/rulings/inbox.md`. Read both first.
- For each finding, write the reviewer's failing proof as a real test first, watch it fail, then fix. Proof tests are in the scratchpad: `C:/Users/User/AppData/Local/Temp/claude/dd831ca15d16eb81/cf9d80f5-2808-41ac-b385-513acbe217e6/scratchpad/repo/claims-core/src/test/java/com/promise/core/DomainAttackTest.java` and `.../scratchpad/cr-repo/claims-core/src/test/java/com/promise/core/Cr*Test.java`. Copy and adapt; do not edit them there.
- The contracts are already changed. Do not change them again.

## Lane P5-core: worktree `.claude/worktrees/lane-a`, branch `lane-a`, module `claims-core`
1. **D-24, inbox 1.** A promise that is past due when it is closed by anything other than being kept (information request, claim closed, replaced, cancelled) gets outcome `MISSED`, not `CANCELLED`. `CANCELLED` stays only for promises not yet due. Check the database trigger and constraints allow `MISSED`. Claim views and events show it.
2. **D-25, inbox 5.** The outbox relay tries a row at most a set number of times (property, default 5, counted in a new column), then marks it parked with the error, logs at ERROR, and moves on to later rows. Rows for the same claim after a parked row must still be sent. Events carry open promises and every `MISSED` promise, plus promises closed by this change; no older kept or cancelled ones. Prove events no longer grow with each status update.
3. **D-26, inbox 2.** Failed logins limited per username and per client address (simple in-memory window, values as properties, explained in a comment), returning 429 with a problem body and `Retry-After`. Successful logins are not slowed. Demo users each get their own generated password: read `PROMISE_DEMO_PASSWORD_<USERNAME>` if set, else derive nothing and fail loudly. Update `scripts/dev.ps1` and `scripts/smoke.ps1` to generate and use per-user passwords, and `refdocs/guides/env_setup.md` and `.env.example` with the names.
4. **D-27, inbox 4 and 6.** `/actuator/metrics` only for OFFICER and MANAGER. The assignment listener waits out database failures like Insights does (D-20), parks everything else after 3 tries.
5. **D-28, inbox 3.** The claimant timeline shows the approval step as a plain entry with action `OFFER_READY`, no actor name, no reason. The manager's name and approval steps stay staff-only.
6. **Officer list.** `GET /api/officers` per the contract, manager only, own market.
7. **One timestamp per command** (panel question 15): read the time once per command and use it for every write in that command. Make the comment true and prove it with a test using a clock that moves on each read.

## Lane P5-insights: worktree `.claude/worktrees/lane-c`, branch `lane-c`, module `insights`
1. Store `MISSED` promises from events (they are not open). Add `missedPromises` to the workload report per the contract: insurer promises recorded as MISSED on the officer's claims, open or closed. Promises-at-risk stays open promises only.
2. `/actuator/metrics` only for MANAGER.
3. Update the contract field-name test.

## Lane P5-web: worktree `.claude/worktrees/lane-d`, branch `lane-d`, app `web/`
1. Show `MISSED` promises clearly (for claimant and staff), never by colour alone, in "Waiting on us" history.
2. Show `OFFER_READY` on the claimant timeline as "Your offer is ready".
3. Reassignment: pick an officer from `GET /api/officers` (name, lines, limit) instead of typing an id.
4. Workload page shows `missedPromises` per officer.
5. Handle 429 on sign-in with the `Retry-After` time.
