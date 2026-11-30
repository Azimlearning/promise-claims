package com.promise.core.approvals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Append-only history of reserves and offers, and the policy limit they must respect. */
@Repository
class MoneyHistory {

    private final JdbcClient jdbc;

    MoneyHistory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void addReserve(UUID claimId, BigDecimal amount, String reason, UUID actorId, Instant at) {
        add("reserve_entry", claimId, amount, reason, actorId, at);
    }

    void addOffer(UUID claimId, BigDecimal amount, String reason, UUID actorId, Instant at) {
        add("offer_entry", claimId, amount, reason, actorId, at);
    }

    BigDecimal policyLimit(UUID policyId) {
        return jdbc.sql("select limit_amount from policy where id = :id").param("id", policyId).query(BigDecimal.class).single();
    }

    private void add(String table, UUID claimId, BigDecimal amount, String reason, UUID actorId, Instant at) {
        jdbc.sql("insert into " + table + " (id, claim_id, amount, reason, actor_id, created_at) values (:id, :claim, :amount, :reason, :actor, :at)")
                .param("id", UUID.randomUUID()).param("claim", claimId).param("amount", amount).param("reason", reason)
                .param("actor", actorId).param("at", at.atOffset(ZoneOffset.UTC)).update();
    }
}
