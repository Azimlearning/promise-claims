package com.promise.insights;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClaimViewRepository {

    public record ExposureRow(String market, String line, String currency, long openClaims, String exposure) {
    }

    private final JdbcClient jdbc;

    public ClaimViewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** One statement, so duplicates and old versions cannot overwrite newer state even if they arrive together. */
    public boolean applyIfNewer(ClaimEvent event) {
        ClaimEvent.State c = event.claim();
        return jdbc.sql("""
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
                .param("restarts", c.stageRestarts())
                .param("at", OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC)).update() == 1;
    }

    /** Totals come from current rows, never from adding up events. Currencies are never mixed. */
    public List<ExposureRow> exposure(String market) {
        return jdbc.sql("""
                        select market, line, currency,
                               count(*) filter (where status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')) as open_claims,
                               sum(exposure)::text as exposure
                        from claim_view where market = :market
                        group by market, line, currency order by line, currency
                        """)
                .param("market", market).query(ExposureRow.class).list();
    }

    public Instant newest(String market) {
        OffsetDateTime at = jdbc.sql("select max(occurred_at) from claim_view where market = :market")
                .param("market", market).query(OffsetDateTime.class).optional().orElse(null);
        return at == null ? null : at.toInstant();
    }
}
