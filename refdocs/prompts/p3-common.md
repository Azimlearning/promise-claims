# P3 builder prompt: rules for every lane

You build one lane of a claims project (Java 25, Spring Boot 4.2, Kafka 4.4, PostgreSQL 17, Angular 22) in your own git worktree.

## Where you work
- Your worktree is `C:/Users/User/Documents/Coding/Chubb/.claude/worktrees/lane-<letter>`, already on branch `lane-<letter>`, created from the shared kernel.
- The shell may return to another folder between calls. Start **every** command with `cd "/c/Users/User/Documents/Coding/Chubb/.claude/worktrees/lane-<letter>" &&` and use absolute paths inside your worktree for every file tool. Before your first edit, confirm `git rev-parse --show-toplevel` and `git branch --show-current`.
- Never write outside your worktree. Never reset, force, push, switch branch, or touch `main`, `p3-integration` or another lane.

## Read first
`CLAUDE.md`, `refdocs/plans/2026-11-30-p3-p4-build-and-attack.md`, `refdocs/promise-PRD.md`, everything in `contracts/`, and the module you own.

## Environment
- In Git Bash, `. "$HOME/tools/promise/env.sh"` sets JAVA_HOME, PATH and test variables. Never print `dev.env` or any password.
- PostgreSQL and Kafka already run. Do not stop them. **Never delete a Kafka topic.**
- One heavy build at a time: `bash scripts/turn.sh mvn -q -B -ntp -o -pl <module> -am test < /dev/null`. It can wait several minutes; use a 10 minute timeout. One class: add `-Dtest=Name -Dsurefire.failIfNoSpecifiedTests=false`.
- If a command is denied, do not work around it. Do the rest and report it.

## Rules
- Test first. Plain code, short enough for the developer to explain line by line. No new backend dependencies.
- Do not edit `contracts/` or the shared kernel. If one must change, stop that item and report it.
- All time from the injected `Clock`. Money is `BigDecimal` scale 2 with a currency, or a string in the web app.
- Errors: wrong role 403, invisible 404, stale version 409, wrong state or rule 422 with a clear `code`.
- No company names anywhere.
- Small meaningful commits on your branch, ending with a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Final report
Commits; done and not done; exact test commands with real totals; assumptions and decisions the developer must rule on; anything unproven. Be blunt about gaps.
