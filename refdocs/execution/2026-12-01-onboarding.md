# Execution: First-run intro and tour

> Plan: `refdocs/plans/2026-12-01-onboarding.md`.

## Tasks

1. Store `web/src/app/onboarding/intro-tour.ts`. **Verify:** its tests.
2. Intro and tour components, content per role. **Verify:** their tests.
3. Mount in `app.ts`, mark controls with `data-tour`, add the replay button and CSS. **Verify:** `npm test`, `npm run build`.
4. Headless browser check. **Verify:** screenshots read; alignment and tour stops measured.

## Wrap-up

- [x] STATUS, changelog, ADR, journal and this doc updated

## What differed

- No unit test reads the stylesheet; reduced motion and layout were checked in the headless browser.
- The last slide's buttons wrapped and a two-line title shifted the text on a phone; both fixed.
