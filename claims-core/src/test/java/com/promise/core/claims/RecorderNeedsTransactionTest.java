package com.promise.core.claims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promise.core.IsolatedCore;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;

/**
 * Inbox 12: the audit and outbox writer refuses to run on its own. If it opened its own transaction, a claim
 * change could commit without its history and event, or the history and event without the change.
 */
@SpringBootTest
@TestPropertySource(properties = "promise.outbox.enabled=false")
class RecorderNeedsTransactionTest {

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry registry) throws Exception {
        IsolatedCore.isolate(registry);
    }

    @Autowired
    ClaimChangeRecorder recorder;
    @Autowired
    ClaimRepository claims;
    @Autowired
    ReportClaimService reports;
    @Autowired
    JdbcClient jdbc;

    @Test
    void recordingOutsideATransactionIsRefusedAndWritesNothing() {
        UUID id = IsolatedCore.reportedClaim(jdbc, reports);
        Claim next = claims.findById(id).orElseThrow().withStatus(ClaimStatus.WITHDRAWN).nextVersion();

        assertThatThrownBy(() -> recorder.record("CLAIM_WITHDRAWN", ClaimStatus.REPORTED, next, null, "Test", Instant.now()))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(rows("audit_entry", id)).as("only the report's row").isEqualTo(1);
        assertThat(rows("outbox", id)).as("only the report's row").isEqualTo(1);
    }

    private long rows(String table, UUID claim) {
        return jdbc.sql("select count(*) from " + table + " where claim_id = ?").param(claim).query(Long.class).single();
    }
}
