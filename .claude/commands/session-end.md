---
description: Close out the session with changelog, STATUS, ADRs and journal
---

1. Run `git status` and `git diff` to see what changed.
2. Add a changelog entry; the Verified line names a command that was run and its result, or says nothing was verified.
3. Update `refdocs/STATUS.md` without rounding up.
4. Add ADRs with ids matching the PRD; resolve or remove `ASSUMED:` items.
5. Make the execution doc and index tables match reality.
6. Add `AI_JOURNAL.md` rows. Use the developer's exact words or `TODO(dev)`.

Show the changelog entry and list anything unresolved.
