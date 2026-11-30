package com.promise.core.assignment;

import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.claims.PromiseReader;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The work of one officer: suggested to them, open to them, or already theirs. */
@Repository
class QueueReader {

    enum Kind { SUGGESTED, OPEN, MINE }

    record QueueItem(UUID claimId, String claimNumber, int version, ClaimStatus status, String line, Kind kind,
                     List<String> reasons, PromiseReader.Shown nextPromise) {
    }

    private record Row(ClaimToAssign claim, String claimNumber, List<String> suggestedBecause, PromiseReader.Shown nextPromise) {
    }

    private final JdbcClient jdbc;
    private final AssignmentRepository repository;
    private final Clock clock;

    QueueReader(JdbcClient jdbc, AssignmentRepository repository, Clock clock) {
        this.jdbc = jdbc;
        this.repository = repository;
        this.clock = clock;
    }

    List<QueueItem> queueOf(CurrentUser officer) {
        Instant now = clock.instant();
        Optional<OfficerWork> profile = repository.officer(officer.id(), now);
        // My open claims, and waiting claims not suggested to someone else.
        List<Row> rows = jdbc.sql("""
                        select c.id, c.claim_number, c.version, c.status, c.officer_id, c.market, c.line, c.currency,
                            c.reserve_amount, s.reasons, p.id as promise_id, p.type, p.owed_by, p.opened_at, p.due_at,
                            p.outcome, p.rule_id, p.rule_version, p.rule_source
                        from claim c
                        left join assignment_suggestion s
                            on s.claim_id = c.id and s.outcome = 'SUGGESTED' and s.expires_at > :now
                        left join lateral (select * from promise o
                            where o.claim_id = c.id and o.outcome = 'OPEN' and o.owed_by = 'INSURER'
                            order by o.due_at, o.type limit 1) p on true
                        where c.market = :market
                            and ((c.officer_id = :me and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN'))
                                or (c.officer_id is null and c.status = 'REPORTED' and (s.id is null or s.officer_id = :me)))
                        order by p.due_at nulls last, c.reported_at, c.claim_number
                        """)
                .param("now", now.atOffset(ZoneOffset.UTC)).param("market", officer.market()).param("me", officer.id())
                .query((rs, n) -> row(rs, now)).list();
        return rows.stream().flatMap(r -> item(r, profile).stream()).toList();
    }

    private static Optional<QueueItem> item(Row r, Optional<OfficerWork> profile) {
        if (r.claim().officerId() != null) {
            return Optional.of(item(r, Kind.MINE, List.of("You are handling this claim")));
        }
        if (r.suggestedBecause() != null) {
            return Optional.of(item(r, Kind.SUGGESTED, r.suggestedBecause()));
        }
        return profile.filter(me -> AssignmentScoring.whyNotQualified(r.claim(), me).isEmpty())
                .map(me -> item(r, Kind.OPEN, AssignmentScoring.whyQualified(r.claim(), me)));
    }

    private static QueueItem item(Row r, Kind kind, List<String> reasons) {
        ClaimToAssign c = r.claim();
        return new QueueItem(c.id(), r.claimNumber(), c.version(), c.status(), c.line(), kind, reasons, r.nextPromise());
    }

    private static Row row(ResultSet rs, Instant now) throws SQLException {
        var claim = new ClaimToAssign(rs.getObject("id", UUID.class), rs.getInt("version"),
                ClaimStatus.valueOf(rs.getString("status")), rs.getObject("officer_id", UUID.class), rs.getString("market"),
                rs.getString("line"), rs.getString("currency"), rs.getBigDecimal("reserve_amount"));
        Array reasons = rs.getArray("reasons");
        return new Row(claim, rs.getString("claim_number"),
                reasons == null ? null : List.of((String[]) reasons.getArray()), promise(rs, now));
    }

    private static PromiseReader.Shown promise(ResultSet rs, Instant now) throws SQLException {
        UUID id = rs.getObject("promise_id", UUID.class);
        if (id == null) {
            return null;
        }
        Instant due = rs.getObject("due_at", OffsetDateTime.class).toInstant();
        return new PromiseReader.Shown(id, rs.getString("type"), rs.getString("owed_by"),
                rs.getObject("opened_at", OffsetDateTime.class).toInstant(), due, null, rs.getString("outcome"),
                now.isAfter(due), rs.getString("rule_id"), rs.getInt("rule_version"), rs.getString("rule_source"));
    }
}
