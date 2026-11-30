# Environment Setup: Promise

> Never commit a real value. `.env*` is git-ignored; `.env.example` carries names with blank values.

Last updated: 2026-11-30

## Required variables

No environment variables are read yet, because no application code exists. These names are planned for P2:

| Variable | Where to get it | Read by |
|---|---|---|
| `PROMISE_CORE_DB_PASSWORD` | Choose one locally | claims-core |
| `PROMISE_INSIGHTS_DB_PASSWORD` | Choose one locally | insights |
| `PROMISE_JWT_SIGNING_KEY_FILE` | Path to a locally generated key | claims-core |
| `PROMISE_JWT_PUBLIC_KEY_FILE` | Path to the matching public key | claims-core, insights |

## Local tools on the development machine

Portable, in `%USERPROFILE%\tools\promise`, with no PATH or system changes. Installer: `install.sh` in that folder. PostgreSQL runs on port 5433 with its local password in `pg.pw` there (outside the repo). Use `kafka-safe.properties`; **never use `kafka.properties`**, whose data folder is damaged by the P0 test.

## Rules

- A missing required variable must stop startup with a message naming it.
- The browser bundle is public: no secret may reach `web/`.
- Adding a variable means updating this file, `.env.example` and the changelog in the same session.
