# Promise

A motor and property claims platform that shows claimants, claims staff and managers **who owes what, to whom, by when, and under which rule**.

Local use only: the app is never publicly hosted. Deadline rules are demonstration data, not legal advice.

## What it does

- **Claimants** report an incident, track it, answer information requests, and accept or decline an offer. They see what the insurer owes them and by when ("Waiting on us"), and what they owe ("Waiting on you").
- **Officers** get claims suggested to them with reasons, assess them, request information, set reserves and make offers, through to settlement or rejection.
- **Managers** approve amounts above an officer's authority, reassign work, and see workload, promises at risk, missed promises and outstanding liability per currency.

The headline idea is the **Promise Ledger**: every deadline is a record with its rule, start event and outcome. A deadline that is missed stays recorded as missed, even if the claim moves on (D-24).

## Architecture

```
Angular web --REST--> claims-core --(one transaction)--> claim + audit + outbox --> Kafka claims.events.v1
                          ^  assignment suggester <-----------------------------------+
                          |                                                           v
                          +---------------------------- insights (read-only figures) <-+
```

- **claims-core** (Spring Boot): lifecycle, promises, reserves, approvals, assignment, sign-in.
- **insights** (Spring Boot): workload, exposure, promises at risk; rebuilt from Kafka, and claims keep working when it is down.
- **REST** where the caller needs an answer now; **Kafka** to tell others what already happened. Why: [DECISIONS](refdocs/changelog/DECISIONS.md) D-02, D-07, D-08.

## Run it with Docker (any OS)

Needs Docker with Compose.

```bash
cp .env.example .env      # then give every variable a long random value
#   also add PROMISE_POSTGRES_ADMIN_PASSWORD=<random>
docker compose up --build
```

Open <http://localhost:8080> and sign in as `aina` (claimant), `omar` (officer) or `mei` (manager), each with the password you set for them in `.env`. All ports are bound to `127.0.0.1`.

Check it end to end (needs `curl` and `jq`): `bash scripts/compose-smoke.sh`.

## Run it without Docker (Windows development setup)

Needs JDK 25, Maven 3.10, PostgreSQL 17, Kafka 4.4 and Node 24.15 or later, set up as in [env_setup](refdocs/guides/env_setup.md).

```powershell
pwsh scripts/start.ps1             # database, Kafka, both services and the web app on localhost:4200
pwsh scripts/start.ps1 stop
```

Sign in as `aina`, `omar` or `mei`. Their generated passwords are in `dev.env` in the tools folder:
`Select-String PROMISE_DEMO "$HOME\tools\promise\dev.env"`. Five wrong passwords lock that user out for 15 minutes.

Automated check instead (stops the services when done): `pwsh scripts/dev.ps1 up`, `mvn -DskipTests package`, `pwsh scripts/smoke.ps1`.

## Tests

| What | Command | Needs |
|---|---|---|
| Backend (299 tests) | `mvn test` | PostgreSQL on 5433 and Kafka on 9092, `PROMISE_TEST_DB_PASSWORD` |
| Web (146 tests) | `cd web; npx ng test --watch=false` | Node |
| Whole platform | `bash scripts/compose-smoke.sh` | Docker stack running |

GitHub Actions runs all three on every push ([ci.yml](.github/workflows/ci.yml)). It builds and tests; it never deploys.

## How it was built

AI wrote most of the code, under rules in [CLAUDE.md](CLAUDE.md): plan before building, parallel builder agents, then reviewer agents that attack the result, with every finding proven and ruled on by the developer.

- [AI_JOURNAL.md](AI_JOURNAL.md): what was asked, and what was accepted, challenged or overridden, including the AI's own mistakes.
- [refdocs/rulings/inbox.md](refdocs/rulings/inbox.md): every review finding, its proof and its ruling.

## Project layout

```
claims-core/   Spring Boot service: claims, promises, approvals, assignment
insights/      Spring Boot service: figures for managers
web/           Angular application for all three roles
contracts/     OpenAPI files and the Kafka event example (the only shared agreement)
deploy/        Dockerfiles, nginx and database setup for Compose
scripts/       Local start, stop and check scripts
refdocs/       PRD, decisions, status, plans, review findings
```

## Documentation

| Doc | What's in it |
|---|---|
| [refdocs/STATUS.md](refdocs/STATUS.md) | Where the build is, and what was verified how |
| [refdocs/promise-PRD.md](refdocs/promise-PRD.md) | Scope, architecture, roadmap, decision log |
| [refdocs/changelog/DECISIONS.md](refdocs/changelog/DECISIONS.md) | Why things are the way they are |
| [refdocs/changelog/CHANGELOG.md](refdocs/changelog/CHANGELOG.md) | Session history |
| [refdocs/promise-sources.md](refdocs/promise-sources.md) | Research and references |
| [refdocs/review/p4-panel-questions.md](refdocs/review/p4-panel-questions.md) | Questions a panel is likely to ask |

## Upgrading a running system

Start the new **insights** before the new **claims-core**, so that events with missed promises are understood when they arrive. Database migrations only ever take numbers above the highest one already applied.
