package com.promise.insights;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The three reports, always for one market. Each report reads one snapshot, so its asOf matches its rows
 * even if an event is applied in between.
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class Reports {

    public record Exposure(Instant asOf, List<ExposureRow> rows) {
    }

    public record ExposureRow(String market, String line, String currency, long openClaims, String exposure) {
    }

    public record Workload(Instant asOf, List<WorkloadRow> rows) {
    }

    /** The row without an officer is unassigned work. */
    public record WorkloadRow(UUID officerId, long openClaims, long overduePromises, long stageRestarts) {
    }

    public record Risk(Instant asOf, List<RiskRow> rows) {
    }

    public record RiskRow(UUID claimId, String claimNumber, UUID officerId, String type, Instant dueAt, boolean overdue) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    public Reports(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Totals come from current rows, never from adding up events. Currencies are never mixed. */
    public Exposure exposure(String market) {
        List<ExposureRow> rows = jdbc.sql("""
                        select market, line, currency,
                               count(*) filter (where status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')) as open_claims,
                               sum(exposure)::text as exposure
                        from claim_view where market = :market
                        group by market, line, currency order by line, currency
                        """)
                .param("market", market).query(ExposureRow.class).list();
        return new Exposure(newest(market), rows);
    }

    /** A promise is overdue after its due time, not at it, as in claims-core. */
    public Workload workload(String market) {
        List<WorkloadRow> rows = jdbc.sql("""
                        select c.officer_id, count(*) as open_claims, sum(c.stage_restarts) as stage_restarts,
                               sum((select count(*) from promise_view p
                                    where p.claim_id = c.claim_id and p.owed_by = 'INSURER' and p.due_at < :now)) as overdue_promises
                        from claim_view c
                        where c.market = :market and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')
                        group by c.officer_id order by c.officer_id nulls last
                        """)
                .param("market", market).param("now", utc(clock.instant())).query(WorkloadRow.class).list();
        return new Workload(newest(market), rows);
    }

    /** A day here is 24 hours. The limit is included, so withinDays 0 shows a promise due at this very moment. */
    public Risk promisesAtRisk(String market, int withinDays) {
        Instant now = clock.instant();
        List<RiskRow> rows = jdbc.sql("""
                        select c.claim_id, c.claim_number, c.officer_id, p.type, p.due_at, p.due_at < :now as overdue
                        from promise_view p join claim_view c on c.claim_id = p.claim_id
                        where c.market = :market and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')
                          and p.owed_by = 'INSURER' and p.due_at <= :limit
                        order by p.due_at, c.claim_number, p.promise_id
                        """)
                .param("market", market).param("now", utc(now)).param("limit", utc(now.plus(Duration.ofDays(withinDays))))
                .query(Reports::riskRow).list();
        return new Risk(newest(market), rows);
    }

    private static RiskRow riskRow(ResultSet rs, int row) throws SQLException {
        return new RiskRow(rs.getObject("claim_id", UUID.class), rs.getString("claim_number"),
                rs.getObject("officer_id", UUID.class), rs.getString("type"),
                rs.getObject("due_at", OffsetDateTime.class).toInstant(), rs.getBoolean("overdue"));
    }

    /** Time of the newest event applied for this market, or null if there is none. */
    private Instant newest(String market) {
        OffsetDateTime at = jdbc.sql("select max(occurred_at) from claim_view where market = :market")
                .param("market", market).query(OffsetDateTime.class).optional().orElse(null);
        return at == null ? null : at.toInstant();
    }

    private static OffsetDateTime utc(Instant at) {
        return OffsetDateTime.ofInstant(at, ZoneOffset.UTC);
    }
}
