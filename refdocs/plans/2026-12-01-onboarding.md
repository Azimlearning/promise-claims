# Plan: First-run intro and tour

> Execution doc: `refdocs/execution/2026-12-01-onboarding.md`.

## Why this exists

A first-time user sees three roles' screens with no explanation. The developer asked for a first-run intro and tour.

## What's already covered

All claim flows. No backend change is needed.

## Scope

**In:** a three-slide welcome, a spotlight tour of real controls per role, remembered per user in the browser, a "Show the intro again" button, tests, and a headless browser check.

**Out:** server-side storage of who has seen it; any library; analytics.

## Approach

A small store (localStorage with an in-memory fallback), an intro and a tour component, mounted once in the app shell. The page behind is inert while either shows. Colours come from the existing CSS variables; reduced motion is respected.

## Risks

| Risk | Confidence | Mitigation |
|---|---|---|
| Overlay blocks a flow for someone who has seen it | Low | Gate tests; seen flag kept in memory if storage fails |
| Tour points at a control that is not on screen | Likely on some screens | Stops without a visible control are left out |
| More code for the developer to explain | Certain | Kept small and without dependencies |

## Definition of done

- Shown once per user, not again after signing in again, replayable
- Web tests and production build pass
- Headless check at desktop and phone width, light and dark
