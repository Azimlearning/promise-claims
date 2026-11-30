# Environment Setup: Promise

> Never commit a real value. `.env*` is git-ignored; `.env.example` carries names with blank values.

Last updated: 2026-12-01

## Required variables

`scripts/dev.ps1 up` generates these into `dev.env` in the tools folder. An older `dev.env` gets any missing demo passwords added; the old shared `PROMISE_DEMO_PASSWORD` is no longer read.

| Variable | Where to get it | Read by |
|---|---|---|
| `PROMISE_CORE_DB_PASSWORD` | Choose one locally | claims-core |
| `PROMISE_INSIGHTS_DB_PASSWORD` | Choose one locally | insights |
| `PROMISE_JWT_SIGNING_KEY_FILE` | Path to a locally generated key | claims-core |
| `PROMISE_JWT_PUBLIC_KEY_FILE` | Path to the matching public key | claims-core, insights |
| `PROMISE_DEMO_PASSWORD_AINA` | Generated, one per demo user (D-26) | claims-core with the `demo` profile; `scripts/smoke.ps1` |
| `PROMISE_DEMO_PASSWORD_OMAR` | Generated | claims-core with the `demo` profile; `scripts/smoke.ps1` |
| `PROMISE_DEMO_PASSWORD_MEI` | Generated | claims-core with the `demo` profile; `scripts/smoke.ps1` |
| `PROMISE_TEST_DB_PASSWORD` | Generated | tests |

## Local tools on the development machine

Portable, in `%USERPROFILE%\tools\promise`, with no PATH or system changes. Installer: `install.sh` in that folder. PostgreSQL runs on port 5433 with its local password in `pg.pw` there (outside the repo). Use `kafka-safe.properties`; **never use `kafka.properties`**, whose data folder is damaged by the P0 test.

## Rules

- A missing required variable must stop startup with a message naming it.
- The browser bundle is public: no secret may reach `web/`.
- Adding a variable means updating this file, `.env.example` and the changelog in the same session.
