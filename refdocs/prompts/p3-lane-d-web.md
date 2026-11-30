# Lane D: web

**Owns:** `web/` only. One Angular 22 application for claimants, officers and managers. The contracts are the only source for the API; the backend lanes are built at the same time. If a contract does not support a screen, report it; do not invent fields.

**Environment:** `export PATH="$HOME/tools/promise/node:$PATH"` (system Node is too old). Check `df -h /c` before and after installing; stop and report if free space would fall under 1.5 GB. Disable Angular analytics. Run install, build and test through `scripts/turn.sh`. Commit the lockfile, never `node_modules`. Angular and its default test runner only; no UI or state library, no generator. Write API types by hand from the contract in one file.

1. Standalone components, signals, strict TypeScript, reactive forms, lazy routes. `proxy.conf.json`: `/api/insights` to 8082, `/api` to 8081.
2. **Sign-in:** token in memory only. Interceptor adds token and `X-Correlation-Id`; 401 goes to sign-in. Role guards; the server is the real check.
3. **Claimant:** my claims; report form (one Idempotency-Key per attempt, kept on retry); claim page with status, "Waiting on us" and "Waiting on you" (plain language, due date, overdue, rule source), both clocks with restarts and reason, checklist with why, offer accept or decline, withdraw with confirmation, timeline.
4. **Officer:** queue (Suggested with reasons, Open, Mine) in API order; workspace showing only actions allowed in the current state.
5. **Manager:** approvals; reassignment; figures page (exposure per line and currency, never added across currencies; workload; promises at risk with a days filter), each with "as of"; says clearly when Insights is unavailable while the rest keeps working.
6. **Errors:** show the problem detail. On 409 explain and offer a reload that keeps what was typed. Loading, empty and error states. Buttons disabled while running.
7. **Accessibility:** labels, keyboard, visible focus, aria-live, never colour alone, phone width. Calm neutral design with CSS variables, light and dark. No logos or brand colours.
8. Amounts stay strings; no floating point for money.

**Tests must cover:** interceptor, guards, key reuse, promise grouping, 409 handling, allowed actions per state, money formatting. The build passes without errors. Report build size, disk before and after, and what was never checked against a live backend.
