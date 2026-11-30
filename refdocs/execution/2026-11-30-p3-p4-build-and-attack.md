# Execution: P3 + P4 Build and Attack

> Plan: `refdocs/plans/2026-11-30-p3-p4-build-and-attack.md`.

## Before starting

P2 live check passed. P1 and P2 committed, because worktrees start from a commit. Nothing is pushed.

## Tasks

1. **Shared kernel.** **Verify:** all P2 tests still pass, plus a two-officers race test.
2. **Lanes A to D** in worktrees. **Verify:** each lane's own tests.
3. **Integrate** A, B, C, D onto `p3-integration`. **Verify:** full build and live check after each merge.
4. **Attack:** domain, concurrency, security, saboteur, panel examiner. **Verify:** every finding has a failing test or exact steps.
5. **Hand over:** findings in the ruling inbox; merge to `main` waits for the developer.

## Wrap-up

- [x] STATUS, changelog, ADRs, journal and this doc updated with real results

## What differed

- The isolated-worktree tool refused to start (path case mismatch), so the main session made the four worktrees itself.
- Three builders stopped on an account usage limit and were resumed; nothing was lost.
- Integration found one real conflict between lanes (see STATUS); fixed in the test, not the rule.
- The panel examiner could not quiz the developer live, so it wrote questions instead (`review/p4-panel-questions.md`).
- Merge to `main` waits for the developer.
