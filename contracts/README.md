# Contracts

The only agreement shared by claims-core, insights and web. **After approval, a change here stops work and goes to the developer.**

| File | What it fixes |
|---|---|
| `openapi-core.yaml` | Claims Core REST API |
| `openapi-insights.yaml` | Insights REST API |
| `examples/claim-event.json` | The Kafka event. Both services test against this file |

## Event rules

- Topic `claims.events.v1`, key = `claimId`. Dead letters go to `claims.events.v1.DLT`.
- One command, one claim version, one event with the claim's full current state.
- A consumer ignores an event whose `claim.version` is not newer than what it holds.
- Adding an optional field keeps `schemaVersion` 1. Removing or changing a field needs a new topic version.
- No claimant name, description or address is published.
- `promises` items: `promiseId`, `type`, `owedBy`, `openedAt`, `dueAt`, `closedAt`, `outcome`, `ruleId`, `ruleVersion`.
- `promises` carries every promise that is open, plus every promise ever recorded as MISSED (D-24, D-25). Kept and cancelled promises older than the latest change are left out, so events cannot grow without limit.
- Dead letters: Insights uses `claims.events.v1.DLT`; the assignment suggester uses `claims.events.v1.core.DLT`.
- `eventType` is the command that happened, such as `CLAIM_REPORTED`. Consumers must not depend on it for state.

The state table is in `refdocs/promise-PRD.md` section 3.2.
