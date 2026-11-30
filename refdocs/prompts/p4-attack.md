# P4 attack prompt: rules for every reviewer

You attack the integrated claims platform at commit `1d82f55` on branch `p3-integration` in `C:/Users/User/Documents/Coding/Chubb`. Read `CLAUDE.md`, `refdocs/promise-PRD.md` (sections 2.1, 3, 4), `refdocs/changelog/DECISIONS.md` and `contracts/` first.

## Rules
- **Read-only** in the main checkout. Never edit, commit, switch branch, push, or stop shared services. Never delete a Kafka topic.
- **A finding needs proof:** a failing test you describe precisely (file, method, steps, expected against actual) or exact reproduction steps with real output. If you cannot show it, drop it. Settled decisions (D-01 to D-23) are not findings unless the code breaks them.
- Running code is allowed through `bash scripts/turn.sh ...` only (one heavy job at a time; allow 10 minutes). Load `. "$HOME/tools/promise/env.sh"` first and never print secrets. Test only this local application.
- Keep the report short. No praise, no style nits.

## Report
A table with the columns of `refdocs/rulings/inbox.md`: Filed by, Finding, Proof, and empty Ruling and Developer's reason. Most severe first, with a severity (high, medium, low). Then one line saying what you checked and found nothing in.
