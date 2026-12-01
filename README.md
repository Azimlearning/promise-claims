<div align="center">

<img src="docs/readme/logo.svg" width="140" alt="Promise logo">

# Promise

**Every promise, in the open.**<br>
A motor and property claims platform that shows claimants, claims staff and managers who owes what, to whom, by when, and under which rule.

<p>
  <img src="https://img.shields.io/badge/Insurance_claims-Promise_Ledger-2b5673?style=for-the-badge" alt="Insurance claims: Promise Ledger">
  <img src="https://img.shields.io/badge/Tests-460_passing-2ea44f?style=for-the-badge" alt="Tests 460 passing">
  <img src="https://img.shields.io/badge/Review_findings-17_of_18_fixed_or_tested-6f42c1?style=for-the-badge" alt="Review findings: 17 of 18 fixed or tested">
</p>

<sub>built with</sub>

<p>
  <img src="https://img.shields.io/badge/Java_25-437291?style=flat&logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/Spring_Boot_4.2-6db33f?style=flat&logo=springboot&logoColor=white" alt="Spring Boot 4.2">
  <img src="https://img.shields.io/badge/Apache_Kafka_4.4-231f20?style=flat&logo=apachekafka&logoColor=white" alt="Apache Kafka 4.4">
  <img src="https://img.shields.io/badge/PostgreSQL_17-4169e1?style=flat&logo=postgresql&logoColor=white" alt="PostgreSQL 17">
</p>

<p>
  <img src="https://img.shields.io/badge/Angular_22-dd0031?style=flat&logo=angular&logoColor=white" alt="Angular 22">
  <img src="https://img.shields.io/badge/TypeScript-3178c6?style=flat&logo=typescript&logoColor=white" alt="TypeScript">
  <img src="https://img.shields.io/badge/nginx-009639?style=flat&logo=nginx&logoColor=white" alt="nginx">
</p>

<p>
  <img src="https://img.shields.io/badge/JUnit-25a162?style=flat&logo=junit5&logoColor=white" alt="JUnit">
  <img src="https://img.shields.io/badge/Vitest-6e9f18?style=flat&logo=vitest&logoColor=white" alt="Vitest">
  <img src="https://img.shields.io/badge/Docker_Compose-2496ed?style=flat&logo=docker&logoColor=white" alt="Docker Compose">
  <img src="https://img.shields.io/badge/GitHub_Actions-2088ff?style=flat&logo=githubactions&logoColor=white" alt="GitHub Actions">
  <img src="https://img.shields.io/badge/Claude_Code-d97757?style=flat&logo=anthropic&logoColor=white" alt="Built with Claude Code">
</p>

<sub>Take-home build · Motor and property claims · AI-assisted engineering</sub>

</div>

---

Claimants often cannot see what is happening to their claim, and different deadlines in claims handling start from different events. Promise makes each one a record: the rule it comes from, when it started, when it is due, and whether it was kept. **A deadline that is missed stays recorded as missed**, even when the claim moves on.

> Local use only: the app is never publicly hosted. The deadline rules are demonstration data, not legal advice.

## What it does

| | |
|---|---|
| **Promise Ledger** | Each side sees what is waiting on the insurer and on the claimant, with due dates and the rule behind each one. |
| **Two clocks** | The step clock restarts when requested documents arrive; the clock from notification never does, so repeated requests stay visible. |
| **Claimants** | Report an incident, follow it, answer information requests, accept or decline an offer, or withdraw. |
| **Officers** | Get claims suggested to them with reasons, assess them, set reserves and make offers through to settlement or rejection. |
| **Managers** | Approve amounts above an officer's authority, reassign work, and see workload, promises at risk and outstanding liability per currency. |
| **First-run intro** | Three slides and a short tour of the real controls for each role, replayable from the header. |

## Architecture

```mermaid
flowchart LR
    subgraph web["Browser · Angular 22"]
        ui["web/<br/>claimant, officer, manager screens"]
    end
    subgraph core["claims-core · Java 25 · port 8081"]
        cmd["claims, promises,<br/>approvals, assignment"]
        relay["outbox/<br/>relay"]
        suggest["assignment/<br/>suggester"]
    end
    subgraph ins["insights · Java 25 · port 8082"]
        rep["workload, exposure,<br/>promises at risk"]
    end
    db[("PostgreSQL<br/>schemas: core, insights")]
    kafka[["Kafka<br/>claims.events.v1"]]
    ui -- "REST /api" --> cmd
    ui -- "REST /api/insights" --> rep
    cmd -- "claim + audit + outbox<br/>in one transaction" --> db
    db --> relay --> kafka
    kafka --> suggest --> db
    kafka --> rep --> db
```

REST is used where the caller needs an answer now; Kafka tells others what already happened. Claims keep working when insights is down, and insights can be rebuilt from the topic. Why it is built this way: [DECISIONS](refdocs/changelog/DECISIONS.md) (D-02, D-07, D-08) and the [API and event contracts](contracts/README.md).

## Measured results

Figures come from CI runs, local live checks and the review records.

| What | Result or where |
|---|---|
| Automated tests | claims-core 254 and insights 45 (CI on `0026fcb`; backend unchanged since), web 161 |
| Review findings | 18 filed with proof; 17 fixed or covered by a test, 1 left unproven: [ruling inbox](refdocs/rulings/inbox.md) |
| Sabotage review | 27 safeguards removed one at a time; tests caught 18. Tests were then added for 8 of the other 9 |
| Insights recovery | About 35 s to catch up after being killed (Kafka's session timeout) |
| Memory | About 215 to 230 MB per service on a laptop |
| Login flood, before the limit was added | A signed-in request slowed from 8 ms to 3,331 ms; this led to the sign-in limit. Not re-measured afterwards |

Full verification record: [STATUS](refdocs/STATUS.md).

## Honest limits

All data is demonstration data. Deadline values were taken from public sources or made up, and holidays cover 2026 and 2027 only. The seeded data has one motor policy, one claimant, one officer and one manager, so a property claim cannot be tried by hand. Payments are recorded, not made; there is no email or single sign-on. There was no load test and no accessibility audit. One safeguard, keeping each report's figures and its timestamp in step, has no test. Some manager screens show officers by their internal id. The intro is remembered per browser.

## Run it locally

### With Docker (any OS)

```bash
git clone https://github.com/Azimlearning/promise-claims && cd promise-claims
cp .env.example .env      # give every variable a long random value,
                          # and add PROMISE_POSTGRES_ADMIN_PASSWORD=<random>
docker compose up --build
```

Open <http://localhost:8080> and sign in as `aina` (claimant), `omar` (officer) or `mei` (manager), each with the password you set for them. All ports are bound to `127.0.0.1`.

### Without Docker (Windows)

Needs JDK 25, Maven 3.10, PostgreSQL 17, Kafka 4.4 and Node 24.15 or later, set up as described in [env_setup](refdocs/guides/env_setup.md).

```powershell
pwsh scripts/start.ps1             # database, Kafka, both services and the web app on localhost:4200
pwsh scripts/start.ps1 stop
```

The generated demo passwords are in `dev.env` in the tools folder: `Select-String PROMISE_DEMO "$HOME\tools\promise\dev.env"`. Five wrong passwords lock that user out for 15 minutes.

When upgrading a running system, start the new **insights** before the new **claims-core**.

## Tests

| What | Command |
|---|---|
| Backend (needs PostgreSQL on 5433, Kafka on 9092 and `PROMISE_TEST_DB_PASSWORD`) | `mvn test` |
| Web | `cd web && npx ng test --watch=false` |
| Whole platform in Docker | `bash scripts/compose-smoke.sh` |
| Live check with crash recovery (Windows, after `dev.ps1 up` and a package build) | `pwsh scripts/smoke.ps1` |

GitHub Actions runs the backend, web and Docker checks on every push ([ci.yml](.github/workflows/ci.yml)). It builds and tests; it never deploys.

## How it was built

AI wrote most of the code under rules in [CLAUDE.md](CLAUDE.md): plan before building, parallel builder agents, then reviewer agents that attack the result, with every finding proven before it is ruled on.

- [AI_JOURNAL.md](AI_JOURNAL.md): what was asked, and what was accepted, challenged or overridden, including the AI's own mistakes.
- [Ruling inbox](refdocs/rulings/inbox.md): every review finding, its proof and its ruling.

## Repository layout

```text
claims-core/   Spring Boot service: claims, promises, approvals, assignment, sign-in
insights/      Spring Boot service: figures for managers
web/           Angular application for all three roles
contracts/     OpenAPI files and Kafka event examples
deploy/        Dockerfiles, nginx and database setup for Compose
scripts/       Start, stop and check scripts
refdocs/       Product, decisions, status, plans and review records
docs/readme/   Logo and pictures for this README
```

## Documentation

| Doc | What's in it |
|---|---|
| [`refdocs/STATUS.md`](refdocs/STATUS.md) | Where the build is, and what was verified how |
| [`refdocs/promise-PRD.md`](refdocs/promise-PRD.md) | Scope, architecture, roadmap, decision log |
| [`refdocs/changelog/DECISIONS.md`](refdocs/changelog/DECISIONS.md) | Why things are the way they are |
| [`refdocs/changelog/CHANGELOG.md`](refdocs/changelog/CHANGELOG.md) | Session history |
| [`refdocs/promise-sources.md`](refdocs/promise-sources.md) | Research and references |
| [`refdocs/review/p4-panel-questions.md`](refdocs/review/p4-panel-questions.md) | Questions a reviewer is likely to ask |

## Screens

<table>
  <tr>
    <td width="50%"><img src="docs/readme/claimant-claim.jpg" alt="Claimant's claim page with promises waiting on the insurer and on the claimant"><br><sub><b>Both sides of the promise.</b> What the insurer owes, and what it needs from the claimant.</sub></td>
    <td width="50%"><img src="docs/readme/intro.jpg" alt="Welcome slide over the claimant's claim list"><br><sub><b>First run.</b> Three slides, then a tour of the real controls.</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/readme/officer-queue.jpg" alt="Officer queue with the next promise due and the reasons a claim is open to the officer"><br><sub><b>Officer queue.</b> Ordered by the next promise due, with the reasons shown.</sub></td>
    <td width="50%"><img src="docs/readme/officer-claim.jpg" alt="Officer claim workspace with the actions allowed in this state"><br><sub><b>Claim workspace.</b> Only the actions allowed in the claim's current state.</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/readme/manager-approvals.jpg" alt="Manager approval for a reserve above the officer's limit"><br><sub><b>Approvals.</b> An amount above an officer's limit waits for a manager.</sub></td>
    <td width="50%"><img src="docs/readme/manager-figures.jpg" alt="Manager figures: exposure, workload and promises at risk"><br><sub><b>Figures.</b> Exposure per currency, workload and promises at risk, each with its time.</sub></td>
  </tr>
</table>

## Author

[@Azimlearning](https://github.com/Azimlearning)

## Licence

No open-source licence has been chosen yet, so all rights are reserved: © 2026 Azimlearning.
