# Plan: P3 + P4 Build and Attack

> Phases P3 and P4 of `refdocs/promise-PRD.md` section 6, run as a pair. Execution doc: `refdocs/execution/2026-11-30-p3-p4-build-and-attack.md`.

## Why this exists

Turn the skeleton into every flow in the brief, then attack it before anyone else does.

## What's already covered

Sign-in, claim reporting, audit, outbox, relay, Insights exposure (P2). Contracts (P1).

## Scope

**In:** every operation in `contracts/`; promise rules for Malaysia and Singapore; assignment; approvals; workload and promises at risk; Angular screens for the three roles; five read-only attack reviews.

**Out:** fixing findings (P5, after rulings), Compose and CI (P6), demo work (P7), the four extra demo markets and charts (first in the cut order).

## Approach

1. **Shared kernel first**, by the main session: versioned claim update, transition table, in-transaction change hook, officer profile, typed promises in the event. Two lanes share claims-core and would otherwise collide here.
2. **Four builders in separate worktrees**, each owning its folders and migration numbers.

| Lane | Owns | Migrations |
|---|---|---|
| A Lifecycle + promises | `claims-core/.../claims`, `promises`, `approvals` | V10 to V19 |
| B Assignment | `claims-core/.../assignment` | V20 to V29 |
| C Insights | `insights/` | V2 onward |
| D Web | `web/` | none |

3. **Integration branch** `p3-integration`, lifecycle first. `main` changes only when the developer approves.
4. **Attack** the integration branch with five reviewers. Findings go to `refdocs/rulings/inbox.md` with proof. Nothing is fixed before a ruling.

## Risks & unknowns

| Risk | Confidence | Mitigation |
|---|---|---|
| Lanes collide | Likely without a kernel | Kernel, folder ownership, migration ranges |
| RAM: several builds at once | Certain on this machine | One heavy build at a time, using `scripts/turn.sh` |
| Disk: about 3 GB free | Certain | Stop Angular install if under 1.5 GB |
| More code than the developer can read | Likely | Panel examiner; anything unexplainable is removed |
| npm install may be blocked or too large | Unknown | Lane D stops and reports |

## Definition of done

- Each lane's tests pass alone and on the integration branch
- Every operation in the contracts answers as specified
- Every finding has proof and waits for a ruling
