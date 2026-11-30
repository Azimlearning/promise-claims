# Promise

A motor and property claims platform that shows claimants, claims staff and managers who owes what, to whom, by when, and under which rule.

**Status:** design and scaffold only. No application code exists yet. See [STATUS](refdocs/STATUS.md).

## What it will do

- Claimants report an incident, track it, answer information requests and accept or decline an offer.
- Officers accept suggested claims, assess them and progress them to settlement or rejection.
- Managers approve amounts above an officer's limit and see workload, promises at risk and outstanding liability.

Local use only. The deadline rules are demonstration data, not legal advice.

## Requirements

Java 25, Maven 3.10, PostgreSQL 17, Kafka 4.4, Node 24.15 or later.

## Setup and usage

Not available yet. Commands are added in phase P2, after they have been run. See [env_setup](refdocs/guides/env_setup.md).

## Planned layout

```
claims-core/   Spring Boot: lifecycle, promises, reserves, approvals, assignment
insights/      Spring Boot: workload, exposure, promises at risk
web/           Angular application
contracts/     OpenAPI, event schema, state table
refdocs/       Product and process documents
```

## Documentation

| Doc | What's in it |
|---|---|
| [AI_JOURNAL.md](AI_JOURNAL.md) | What was asked of AI, and what was accepted, challenged or overridden |
| [refdocs/STATUS.md](refdocs/STATUS.md) | Where the build is now |
| [refdocs/promise-PRD.md](refdocs/promise-PRD.md) | Scope, architecture, roadmap, decision log |
| [refdocs/changelog/DECISIONS.md](refdocs/changelog/DECISIONS.md) | Why things are the way they are |
| [refdocs/changelog/CHANGELOG.md](refdocs/changelog/CHANGELOG.md) | Session history |
| [refdocs/promise-sources.md](refdocs/promise-sources.md) | Research and references |
| [refdocs/guides/checklist.md](refdocs/guides/checklist.md) | Pre-ship checklist |
| [CLAUDE.md](CLAUDE.md) | Operating brief for AI sessions |
