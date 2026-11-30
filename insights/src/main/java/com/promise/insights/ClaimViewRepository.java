package com.promise.insights;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Writes what the reports read. */
@Repository
public class ClaimViewRepository {

    private final JdbcClient jdbc;

    public ClaimViewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * The first statement checks the version and locks the claim's row until the transaction ends. A second event for
     * the same claim waits there, then compares itself with what the first one saved. Only a newer event gets past it
     * to replace the promises.
     */
    @Transactional
    public boolean applyIfNewer(ClaimEvent event) {
        ClaimEvent.State c = event.claim();
        boolean newer = jdbc.sql("""
                        insert into claim_view (claim_id, claim_number, version, status, market, line, currency, officer_id,
                            exposure, stage_restarts, occurred_at)
                        values (:id, :number, :version, :status, :market, :line, :currency, :officer, :exposure, :restarts, :at)
                        on conflict (claim_id) do update set
                            version = excluded.version, status = excluded.status, officer_id = excluded.officer_id,
                            exposure = excluded.exposure, stage_restarts = excluded.stage_restarts,
                            occurred_at = excluded.occurred_at
                        where claim_view.version < excluded.version
                        """)
                .param("id", c.claimId()).param("number", c.claimNumber()).param("version", c.version())
                .param("status", c.status()).param("market", c.market()).param("line", c.line())
                .param("currency", c.currency()).param("officer", c.officerId()).param("exposure", c.exposureAmount())
                .param("restarts", c.stageRestarts()).param("at", utc(event.occurredAt())).update() == 1;
        if (newer) {
            replacePromises(c);
        }
        return newer;
    }

    /** Keeps open and missed promises. Kept and cancelled ones are not needed by any report. */
    private void replacePromises(ClaimEvent.State c) {
        jdbc.sql("delete from promise_view where claim_id = :claim").param("claim", c.claimId()).update();
        for (ClaimEvent.PromiseItem p : c.promises()) {
            if (p.open() || p.missed()) {
                jdbc.sql("""
                                insert into promise_view (promise_id, claim_id, type, owed_by, due_at, missed)
                                values (:id, :claim, :type, :owedBy, :due, :missed)
                                """)
                        .param("id", p.promiseId()).param("claim", c.claimId()).param("type", p.type())
                        .param("owedBy", p.owedBy()).param("due", utc(p.dueAt())).param("missed", p.missed()).update();
            }
        }
    }

    private static OffsetDateTime utc(Instant at) {
        return OffsetDateTime.ofInstant(at, ZoneOffset.UTC);
    }
}
