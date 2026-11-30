# Preflight: Promise Session Start

> Six questions before touching code.

## 1. Where are we?

Open `refdocs/STATUS.md`. If it disagrees with the code, fixing that is the first task.

## 2. Which surface am I working in?

`claims-core`, `insights`, `web` or `contracts`. They do not share source; they only agree through `contracts/`. A builder stays in its own directories.

## 3. Does a plan exist?

A plan in `refdocs/plans/` and an execution doc with the same filename in `refdocs/execution/`. If not, write them first.

## 4. Has this been decided?

Read `refdocs/changelog/DECISIONS.md`. Is today's work relying on an `ASSUMED:` item? Confirm it first.

## 5. Did I change one half of a pair?

- **API or event changed?** Update `contracts/`, the producer, every consumer, the generated Angular client and the contract test together. After P1 this needs the developer's approval.
- **State transition changed?** Update the PRD state table, the domain rules, the promise open/close rules and their tests together.
- **Claim write added?** It must also write the audit row and the outbox row in the same transaction.
- **Migration added?** Number it above the highest version that exists anywhere, on any branch. Databases that already ran a later version refuse a lower one (found in P5: V13 and V14 after V20 stopped startup).

Not enforced by a hook yet: there is no code to compare.

## 6. Will I close the session properly?

`/session-end`: changelog, STATUS, ledger, ADRs, and journal rows with the developer's own reasons or `TODO(dev)`.
