package com.promise.core.approvals;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.IsolatedCore;
import com.promise.core.approvals.Approvals.Outcome;
import com.promise.core.approvals.Approvals.Subject;
import com.promise.core.claims.ReportClaimService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

/**
 * Inbox 8 and 14: the repository's own guards, which the service's earlier checks normally hide.
 * Calls Approvals directly, so each guard is the only thing that can stop the change.
 */
@SpringBootTest
@TestPropertySource(properties = "promise.outbox.enabled=false")
class ApprovalsGuardTest {

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry registry) throws Exception {
        IsolatedCore.isolate(registry);
    }

    @Autowired
    Approvals approvals;
    @Autowired
    ReportClaimService reports;
    @Autowired
    JdbcClient jdbc;

    UUID claim;
    UUID approval;

    @BeforeEach
    void anApprovalWaits() {
        claim = IsolatedCore.reportedClaim(jdbc, reports);
        UUID officer = IsolatedCore.user(jdbc, "OFFICER", "MY");
        approvals.request(claim, Subject.RESERVE, new BigDecimal("30000.00"), "Engine damage found", officer, Instant.now());
        approval = jdbc.sql("select id from approval where claim_id = ?").param(claim).query(UUID.class).single();
    }

    /** Inbox 8: the second decision must not overwrite the first, even if it gets past the service's check. */
    @Test
    void aDecidedApprovalCannotBeDecidedAgain() {
        UUID first = IsolatedCore.user(jdbc, "MANAGER", "MY");
        UUID second = IsolatedCore.user(jdbc, "MANAGER", "MY");

        assertThat(approvals.decide(approval, Outcome.APPROVED, first, null, Instant.now())).isTrue();
        assertThat(approvals.decide(approval, Outcome.REFUSED, second, "Too high", Instant.now())).isFalse();

        assertThat(row("status")).isEqualTo("APPROVED");
        assertThat(row("decided_by")).isEqualTo(first.toString());
        assertThat(row("decision_reason")).isNull();
    }

    /** Inbox 8: a cancelled approval cannot be decided either. */
    @Test
    void aCancelledApprovalCannotBeDecided() {
        approvals.cancelPending(claim, Instant.now());
        UUID manager = IsolatedCore.user(jdbc, "MANAGER", "MY");

        assertThat(approvals.decide(approval, Outcome.APPROVED, manager, null, Instant.now())).isFalse();
        assertThat(row("status")).isEqualTo("CANCELLED");
        assertThat(row("decided_by")).isNull();
    }

    /** Inbox 14: a manager of another market cannot even read the approval of a Malaysian claim. */
    @Test
    void anApprovalIsFoundOnlyInItsClaimsMarket() {
        assertThat(approvals.find(approval, "MY")).isPresent();
        assertThat(approvals.find(approval, "SG")).isEmpty();
    }

    private String row(String column) {
        return jdbc.sql("select " + column + "::text from approval where id = ?").param(approval)
                .query((rs, n) -> rs.getString(1)).list().getFirst();
    }
}
