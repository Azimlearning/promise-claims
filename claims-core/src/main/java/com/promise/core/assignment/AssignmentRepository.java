package com.promise.core.assignment;

import com.promise.core.assignment.AssignmentScoring.Choice;
import com.promise.core.assignment.Suggestion.Outcome;
import com.promise.core.claims.ClaimView.Money;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Suggestions, and the officers they can go to. */
@Repository
class AssignmentRepository {

    private static final String OFFICERS = """
            select u.id, u.username, u.market, p.authority_limit,
                array(select l.line from staff_line l where l.user_id = u.id) as lines,
                (select count(*) from claim c where c.officer_id = u.id
                    and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')) as open_claims,
                (select count(*) from claim c where c.officer_id = u.id
                    and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN') and c.reserve_amount > :complex) as complex_claims,
                (select count(*) from claim c join promise w on w.claim_id = c.id where c.officer_id = u.id
                    and c.status not in ('SETTLED', 'REJECTED', 'WITHDRAWN')
                    and w.outcome = 'OPEN' and w.owed_by = 'INSURER' and w.due_at <= :soon) as urgent_promises
            from app_user u join staff_profile p on p.user_id = u.id
            where u.role = 'OFFICER'
            """;

    private final JdbcClient jdbc;

    AssignmentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Holds the claim's row until the transaction ends. Everything that reads and then changes a claim's
     * suggestions does this first, so for one claim these steps happen one after the other.
     */
    Optional<ClaimToAssign> lockClaim(UUID claimId) {
        return jdbc.sql("""
                        select id, version, status, officer_id, market, line, currency, reserve_amount
                        from claim where id = :id for update
                        """)
                .param("id", claimId).query(ClaimToAssign.class).optional();
    }

    List<OfficerWork> officersIn(String market, Instant now) {
        return jdbc.sql(OFFICERS + " and u.market = :market").param("market", market)
                .param("complex", AssignmentScoring.COMPLEX_ABOVE).param("soon", utc(now.plus(AssignmentScoring.URGENT_WITHIN)))
                .query(AssignmentRepository::officer).list();
    }

    Optional<OfficerWork> officer(UUID id, Instant now) {
        return jdbc.sql(OFFICERS + " and u.id = :id").param("id", id)
                .param("complex", AssignmentScoring.COMPLEX_ABOVE).param("soon", utc(now.plus(AssignmentScoring.URGENT_WITHIN)))
                .query(AssignmentRepository::officer).optional();
    }

    /** Officers a manager may pick when reassigning: those with a profile, in the manager's market, by name. */
    List<AssignmentController.Officer> officersFor(String market) {
        return jdbc.sql("""
                        select u.id, u.display_name, p.authority_limit, m.currency,
                            array(select l.line from staff_line l where l.user_id = u.id order by l.line) as lines
                        from app_user u join staff_profile p on p.user_id = u.id join market m on m.code = u.market
                        where u.role = 'OFFICER' and u.market = :market
                        order by u.display_name, u.id
                        """)
                .param("market", market)
                .query((rs, row) -> new AssignmentController.Officer(rs.getObject("id", UUID.class), rs.getString("display_name"),
                        List.of((String[]) rs.getArray("lines").getArray()),
                        new Money(rs.getBigDecimal("authority_limit").setScale(2).toPlainString(), rs.getString("currency"))))
                .list();
    }

    boolean everSuggested(UUID claimId) {
        return jdbc.sql("select exists (select 1 from assignment_suggestion where claim_id = :claim)")
                .param("claim", claimId).query(Boolean.class).single();
    }

    Set<UUID> declinedBy(UUID claimId) {
        return jdbc.sql("select officer_id from assignment_suggestion where claim_id = :claim and outcome = 'DECLINED'")
                .param("claim", claimId).query(UUID.class).set();
    }

    /** The suggestion still waiting for an answer. One past its time is not live, even before it is marked EXPIRED. */
    Optional<Suggestion> live(UUID claimId, Instant now) {
        return jdbc.sql("""
                        select id, officer_id from assignment_suggestion
                        where claim_id = :claim and outcome = 'SUGGESTED' and expires_at > :now
                        """)
                .param("claim", claimId).param("now", utc(now)).query(Suggestion.class).optional();
    }

    void add(UUID claimId, Choice choice, Instant at, Instant expiresAt) {
        jdbc.sql("""
                        insert into assignment_suggestion (id, claim_id, officer_id, score, reasons, outcome, suggested_at, expires_at)
                        values (:id, :claim, :officer, :score, :reasons, 'SUGGESTED', :at, :expires)
                        """)
                .param("id", UUID.randomUUID()).param("claim", claimId).param("officer", choice.officerId())
                .param("score", choice.score()).param("reasons", choice.reasons().toArray(String[]::new))
                .param("at", utc(at)).param("expires", utc(expiresAt)).update();
    }

    /** False means it had already ended. */
    boolean end(Suggestion suggestion, Outcome outcome, UUID actorId, String reason, Instant at) {
        return jdbc.sql("""
                        update assignment_suggestion set outcome = :outcome, closed_at = :at, actor_id = :actor, reason = :reason
                        where id = :id and outcome = 'SUGGESTED'
                        """)
                .param("outcome", outcome.name()).param("at", utc(at)).param("actor", actorId).param("reason", reason)
                .param("id", suggestion.id()).update() == 1;
    }

    int expireOverdue(Instant now) {
        return jdbc.sql("""
                        update assignment_suggestion set outcome = 'EXPIRED', closed_at = :now
                        where outcome = 'SUGGESTED' and expires_at <= :now
                        """)
                .param("now", utc(now)).update();
    }

    /** The same for one claim, so that a claim's own command does not wait for the others. */
    void expireOverdue(UUID claimId, Instant now) {
        jdbc.sql("""
                        update assignment_suggestion set outcome = 'EXPIRED', closed_at = :now
                        where claim_id = :claim and outcome = 'SUGGESTED' and expires_at <= :now
                        """)
                .param("claim", claimId).param("now", utc(now)).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static OfficerWork officer(ResultSet rs, int row) throws SQLException {
        return new OfficerWork(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("market"),
                Set.of((String[]) rs.getArray("lines").getArray()), rs.getBigDecimal("authority_limit"),
                rs.getInt("open_claims"), rs.getInt("complex_claims"), rs.getInt("urgent_promises"));
    }
}
