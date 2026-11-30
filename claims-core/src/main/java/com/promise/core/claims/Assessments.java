package com.promise.core.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What the officer found the loss to be worth. A correction is a new row. */
@Repository
public class Assessments {

    private final JdbcClient jdbc;

    public Assessments(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void add(Claim claim, BigDecimal amount, String reason, UUID actorId, Instant at) {
        jdbc.sql("""
                        insert into assessment (id, claim_id, stage, amount, reason, actor_id, created_at)
                        values (:id, :claim, :stage, :amount, :reason, :actor, :at)
                        """)
                .param("id", UUID.randomUUID()).param("claim", claim.id()).param("stage", claim.stageRestarts())
                .param("amount", amount).param("reason", reason).param("actor", actorId)
                .param("at", ClaimRepository.utc(at)).update();
    }

    /** Made since the last time the claimant sent information. */
    public boolean isCurrent(Claim claim) {
        return jdbc.sql("select exists (select 1 from assessment where claim_id = :claim and stage = :stage)")
                .param("claim", claim.id()).param("stage", claim.stageRestarts()).query(Boolean.class).single();
    }
}
