package com.promise.core.claims;

import com.promise.core.web.CorrelationIdFilter;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the audit row and the outbox row for a claim change. MANDATORY means it refuses to run
 * outside the caller's transaction, so a claim cannot change without its history and its event.
 */
@Component
public class ClaimChangeRecorder {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final PromiseReader promises;

    public ClaimChangeRecorder(JdbcClient jdbc, JsonMapper json, PromiseReader promises) {
        this.jdbc = jdbc;
        this.json = json;
        this.promises = promises;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, ClaimStatus from, Claim after, UUID actorId, String reason, Instant at) {
        String correlationId = CorrelationIdFilter.current();
        jdbc.sql("""
                        insert into audit_entry (claim_id, claim_version, action, from_status, to_status, actor_id, reason,
                            correlation_id, created_at)
                        values (:claim, :version, :action, :from, :to, :actor, :reason, :correlation, :at)
                        """)
                .param("claim", after.id()).param("version", after.version()).param("action", action)
                .param("from", from == null ? null : from.name()).param("to", after.status().name())
                .param("actor", actorId).param("reason", reason).param("correlation", correlationId)
                .param("at", ClaimRepository.utc(at)).update();

        var event = new ClaimEvent(UUID.randomUUID(), action, 1, at, correlationId, ClaimEvent.stateOf(after, promises.published(after.id(), at)));
        jdbc.sql("""
                        insert into outbox (event_id, claim_id, claim_version, payload, created_at)
                        values (:event, :claim, :version, :payload, :at)
                        """)
                .param("event", event.eventId()).param("claim", after.id()).param("version", after.version())
                .param("payload", json.writeValueAsString(event)).param("at", ClaimRepository.utc(at)).update();
    }
}
