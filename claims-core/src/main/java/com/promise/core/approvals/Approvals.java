package com.promise.core.approvals;

import com.promise.core.claims.ClaimView.Money;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores requests for a manager's decision, and knows how much each person may decide alone. */
@Repository
class Approvals {

    enum Subject { RESERVE, SETTLEMENT }

    enum Outcome { APPROVED, REFUSED }

    record Approval(UUID id, UUID claimId, Subject subject, BigDecimal amount, String reason, UUID requestedBy, boolean pending) {
    }

    /** The API form. claimVersion is the version to send back with the decision. */
    record ApprovalView(UUID approvalId, UUID claimId, String claimNumber, int claimVersion, Subject subject, Money amount,
                        String requestedBy, Instant requestedAt, String reason) {
    }

    private final JdbcClient jdbc;

    Approvals(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Staff without a profile may decide nothing alone. */
    BigDecimal limitOf(UUID userId) {
        return jdbc.sql("select authority_limit from staff_profile where user_id = :user").param("user", userId)
                .query(BigDecimal.class).optional().orElse(BigDecimal.ZERO);
    }

    void request(UUID claimId, Subject subject, BigDecimal amount, String reason, UUID officerId, Instant at) {
        jdbc.sql("""
                        insert into approval (id, claim_id, subject, amount, reason, requested_by, requested_at, status)
                        values (:id, :claim, :subject, :amount, :reason, :officer, :at, 'PENDING')
                        """)
                .param("id", UUID.randomUUID()).param("claim", claimId).param("subject", subject.name())
                .param("amount", amount).param("reason", reason).param("officer", officerId)
                .param("at", at.atOffset(ZoneOffset.UTC)).update();
    }

    boolean hasPending(UUID claimId, Subject subject) {
        return jdbc.sql("select exists (select 1 from approval where claim_id = :claim and subject = :subject and status = 'PENDING')")
                .param("claim", claimId).param("subject", subject.name()).query(Boolean.class).single();
    }

    Optional<Approval> find(UUID id, String market) {
        return jdbc.sql("""
                        select a.* from approval a join claim c on c.id = a.claim_id where a.id = :id and c.market = :market
                        """)
                .param("id", id).param("market", market).query(Approvals::approval).optional();
    }

    List<ApprovalView> pendingIn(String market) {
        return jdbc.sql("""
                        select a.*, c.claim_number, c.version, c.currency, u.display_name
                        from approval a join claim c on c.id = a.claim_id join app_user u on u.id = a.requested_by
                        where a.status = 'PENDING' and c.market = :market order by a.requested_at, a.id
                        """)
                .param("market", market).query(Approvals::view).list();
    }

    /** False means it was decided or cancelled first. */
    boolean decide(UUID id, Outcome outcome, UUID managerId, String reason, Instant at) {
        return jdbc.sql("""
                        update approval set status = :outcome, decided_by = :manager, decided_at = :at, decision_reason = :reason
                        where id = :id and status = 'PENDING'
                        """)
                .param("outcome", outcome.name()).param("manager", managerId).param("at", at.atOffset(ZoneOffset.UTC))
                .param("reason", reason).param("id", id).update() == 1;
    }

    void cancelPending(UUID claimId, Instant at) {
        jdbc.sql("update approval set status = 'CANCELLED', decided_at = :at where claim_id = :claim and status = 'PENDING'")
                .param("at", at.atOffset(ZoneOffset.UTC)).param("claim", claimId).update();
    }

    private static Approval approval(ResultSet rs, int row) throws SQLException {
        return new Approval(rs.getObject("id", UUID.class), rs.getObject("claim_id", UUID.class),
                Subject.valueOf(rs.getString("subject")), rs.getBigDecimal("amount"), rs.getString("reason"),
                rs.getObject("requested_by", UUID.class), rs.getString("status").equals("PENDING"));
    }

    private static ApprovalView view(ResultSet rs, int row) throws SQLException {
        return new ApprovalView(rs.getObject("id", UUID.class), rs.getObject("claim_id", UUID.class),
                rs.getString("claim_number"), rs.getInt("version"), Subject.valueOf(rs.getString("subject")),
                new Money(rs.getBigDecimal("amount").toPlainString(), rs.getString("currency")), rs.getString("display_name"),
                rs.getObject("requested_at", OffsetDateTime.class).toInstant(), rs.getString("reason"));
    }
}
