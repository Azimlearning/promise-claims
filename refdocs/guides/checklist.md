# Pre-Ship Checklist: Promise

Build: `mvn -DskipTests package`. Tests: `mvn test`. Live check: `pwsh scripts/smoke.ps1`. No lint command yet (STATUS, Known gaps).

## Every change

- [ ] It was run and the result observed
- [ ] Build, tests and lint pass, or the gap is stated
- [ ] No secrets, debug output or confidential material in the diff
- [ ] The developer can explain every changed line
- [ ] Journal row added; the reason is the developer's own or `TODO(dev)`
- [ ] Changelog, STATUS and execution doc match reality

## Contract, state or claim-write change

- [ ] Both halves of the pair updated (preflight question 5)
- [ ] Developer approved, if after P1

## New dependency

- [ ] License and reason recorded in `promise-sources.md`
- [ ] Current documentation was read

## Architectural decision

- [ ] ADR added, and the same id in the PRD
- [ ] Any resolved `ASSUMED:` removed

## Before submission

- [ ] Clean clone builds, tests and starts by following README only
- [ ] `git ls-files` shows no brief, and a search finds no company name or branding
- [ ] All `TODO(dev)` reasons written by the developer
- [ ] BNM figures rechecked for amendments
- [ ] Nothing is publicly hosted
