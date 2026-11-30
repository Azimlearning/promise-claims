package com.promise.core.claims;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads promises for the API and for events. Writing them belongs to the promises package. */
@Repository
public class PromiseReader {

    /** What is published. Overdue is missing on purpose: it depends on when you ask. */
    public record Published(UUID promiseId, String type, String owedBy, Instant openedAt, Instant dueAt,
                            Instant closedAt, String outcome, String ruleId, int ruleVersion) {
    }

    public record Shown(UUID promiseId, String type, String owedBy, Instant openedAt, Instant dueAt, Instant closedAt,
                        String outcome, boolean overdue, String ruleId, int ruleVersion, String ruleSource) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    public PromiseReader(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public List<Shown> shown(UUID claimId) {
        Instant now = clock.instant();
        return jdbc.sql("select * from promise where claim_id = :claim order by opened_at, type").param("claim", claimId)
                .query((rs, row) -> map(rs, now)).list();
    }

    /**
     * What an event carries (D-25): open and MISSED promises, and those this change closed. Older kept and cancelled
     * ones are left out, so a claim's events do not grow with every change. It relies on a command writing one time.
     */
    public List<Published> published(UUID claimId, Instant changedAt) {
        return jdbc.sql("""
                        select * from promise where claim_id = :claim and (outcome in ('OPEN', 'MISSED') or closed_at = :at)
                        order by opened_at, type
                        """)
                .param("claim", claimId).param("at", changedAt.atOffset(ZoneOffset.UTC))
                .query((rs, row) -> map(rs, changedAt)).list().stream()
                .map(p -> new Published(p.promiseId(), p.type(), p.owedBy(), p.openedAt(), p.dueAt(), p.closedAt(),
                        p.outcome(), p.ruleId(), p.ruleVersion())).toList();
    }

    private static Shown map(ResultSet rs, Instant now) throws SQLException {
        Instant due = rs.getObject("due_at", OffsetDateTime.class).toInstant();
        OffsetDateTime closed = rs.getObject("closed_at", OffsetDateTime.class);
        boolean overdue = closed == null && now.isAfter(due);
        return new Shown(rs.getObject("id", UUID.class), rs.getString("type"), rs.getString("owed_by"),
                rs.getObject("opened_at", OffsetDateTime.class).toInstant(), due, closed == null ? null : closed.toInstant(),
                rs.getString("outcome"), overdue, rs.getString("rule_id"), rs.getInt("rule_version"), rs.getString("rule_source"));
    }
}
