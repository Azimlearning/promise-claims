package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.claims.PromiseReader.Shown;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Which promises open and close, driven straight through the kernel. */
class PromiseLedgerTest extends LifecycleTestBase {

    @Test
    void reportingOpensAcknowledgeAndStatusUpdate() throws Exception {
        UUID id = reported();
        assertThat(promiseReader.shown(id)).extracting(Shown::type).containsExactly("ACKNOWLEDGE", "STATUS_UPDATE");
        Shown ack = promises(id, "ACKNOWLEDGE").getFirst();
        assertThat(ack.owedBy()).isEqualTo("INSURER");
        assertThat(ack.openedAt()).isEqualTo(START);
        assertThat(ack.dueAt()).as("3 working days").isEqualTo("2026-12-04T15:59:59Z");
        assertThat(ack.ruleId()).isEqualTo("MY-MOTOR-ACKNOWLEDGE");
        assertThat(ack.ruleVersion()).isEqualTo(1);
        assertThat(ack.ruleSource()).isEqualTo("BNM policy document 10.3 (demonstration)");
    }

    @Test
    void theMarketDecidesTheRule() throws Exception {
        UUID id = reported(ainaSgPolicy);
        assertThat(promises(id, "ACKNOWLEDGE").getFirst().ruleSource()).isEqualTo("GIA code (demonstration)");
        assertThat(promises(id, "STATUS_UPDATE").getFirst().ruleSource()).isEqualTo("Demonstration value");
    }

    @ParameterizedTest
    @CsvSource({"2026-12-04T15:59:59Z,KEPT", "2026-12-04T16:00:00Z,KEPT_LATE", "2026-12-02T00:00:00Z,KEPT"})
    void closingAfterTheDueTimeIsLate(String closedAt, String outcome) throws Exception {
        UUID id = reported();
        clock.set(closedAt);
        assign(id, omar);
        Shown ack = promises(id, "ACKNOWLEDGE").getFirst();
        assertThat(ack.outcome()).isEqualTo(outcome);
        assertThat(ack.closedAt()).isEqualTo(closedAt);
    }

    @Test
    void overdueDependsOnlyOnTheTime() throws Exception {
        UUID id = reported();
        clock.set("2026-12-04T15:59:59Z");
        assertThat(promises(id, "ACKNOWLEDGE").getFirst().overdue()).isFalse();
        clock.set("2026-12-04T16:00:00Z");
        assertThat(promises(id, "ACKNOWLEDGE").getFirst().overdue()).isTrue();
    }

    @Test
    void aStatusUpdateKeepsThePromiseAndOpensTheNext() throws Exception {
        UUID id = underReview();
        clock.set("2026-12-10T02:00:00Z");
        change(id, "STATUS_UPDATE_RECORDED", same());
        assertThat(outcomes(id, "STATUS_UPDATE")).containsExactly("KEPT", "OPEN");
        Shown next = promises(id, "STATUS_UPDATE").getLast();
        assertThat(next.openedAt()).isEqualTo("2026-12-10T02:00:00Z");
        // Working days from 11 December, without 25 December and 1 January: the 21st is 12 January.
        assertThat(next.dueAt()).isEqualTo("2027-01-12T15:59:59Z");
    }

    @Test
    void askingForInformationPutsAPromiseOnEachSide() throws Exception {
        UUID id = underReview();
        change(id, "INFO_REQUESTED", to(ClaimStatus.INFO_REQUESTED));
        assertThat(promises(id, "CHASE_INFO").getFirst().owedBy()).isEqualTo("INSURER");
        Shown provide = promises(id, "PROVIDE_INFO").getFirst();
        assertThat(provide.owedBy()).isEqualTo("CLAIMANT");
        assertThat(provide.dueAt()).as("14 working days").isEqualTo("2026-12-21T15:59:59Z");

        change(id, "INFO_ANSWERED", same());
        assertThat(outcomes(id, "PROVIDE_INFO")).as("a partial answer keeps the promise open").containsExactly("OPEN");
        change(id, "INFO_ANSWERED", to(ClaimStatus.UNDER_REVIEW));
        assertThat(outcomes(id, "CHASE_INFO")).containsExactly("KEPT");
        assertThat(outcomes(id, "PROVIDE_INFO")).containsExactly("KEPT");
    }

    @Test
    void aStatusUpdateWhileWaitingIsTheReminder() throws Exception {
        UUID id = underReview();
        change(id, "INFO_REQUESTED", to(ClaimStatus.INFO_REQUESTED));
        clock.set("2026-12-02T02:00:00Z");
        change(id, "STATUS_UPDATE_RECORDED", same());
        assertThat(outcomes(id, "CHASE_INFO")).containsExactly("KEPT");
        assertThat(outcomes(id, "PROVIDE_INFO")).containsExactly("OPEN");
        Instant reminded = promises(id, "CHASE_INFO").getFirst().closedAt();
        clock.set("2026-12-03T02:00:00Z");
        change(id, "INFO_ANSWERED", to(ClaimStatus.UNDER_REVIEW));
        assertThat(promises(id, "CHASE_INFO").getFirst().closedAt()).as("closed once, not again").isEqualTo(reminded);
    }

    @Test
    void completeDocumentsStartTheAssessmentAndTheAssignedOfficerIsTheAssessor() throws Exception {
        UUID id = underReview();
        change(id, "DOCUMENTS_COMPLETE", same());
        assertThat(outcomes(id, "ASSIGN_ASSESSOR")).containsExactly("KEPT");
        assertThat(outcomes(id, "ASSESS")).containsExactly("OPEN");
        assertThat(promises(id, "ASSESS").getFirst().dueAt()).isEqualTo("2026-12-15T15:59:59Z");
    }

    @Test
    void assignAssessorWaitsForAnOfficerWhenThereIsNone() throws Exception {
        UUID id = reported();
        change(id, "DOCUMENTS_COMPLETE", same());
        assertThat(outcomes(id, "ASSIGN_ASSESSOR")).containsExactly("OPEN");
        assign(id, omar);
        assertThat(outcomes(id, "ASSIGN_ASSESSOR")).containsExactly("KEPT");
    }

    @Test
    void newInformationRestartsAssessButNeverTheTotalClockOrStatusUpdate() throws Exception {
        UUID id = underReview();
        change(id, "DOCUMENTS_COMPLETE", same());
        clock.set("2026-12-03T02:00:00Z");
        change(id, "INFO_REQUESTED", to(ClaimStatus.INFO_REQUESTED));
        assertThat(outcomes(id, "ASSESS")).containsExactly("CANCELLED");

        clock.set("2026-12-09T02:00:00Z");
        Claim after = change(id, "INFO_ANSWERED",
                c -> c.withStatus(ClaimStatus.UNDER_REVIEW).withStageRestarted(commands.now(), "Photos arrived"));
        assertThat(outcomes(id, "ASSESS")).containsExactly("CANCELLED", "OPEN");
        assertThat(promises(id, "ASSESS").getLast().dueAt()).isEqualTo("2026-12-23T15:59:59Z");
        assertThat(promises(id, "STATUS_UPDATE")).hasSize(1);
        assertThat(promises(id, "STATUS_UPDATE").getFirst().openedAt()).isEqualTo(START);
        assertThat(outcomes(id, "ASSIGN_ASSESSOR")).as("the assessor did not change").containsExactly("KEPT");
        assertThat(after.reportedAt()).isEqualTo(START);
        assertThat(after.stageStartedAt()).isEqualTo("2026-12-09T02:00:00Z");
    }

    @Test
    void assessmentOfferDeclineAcceptanceAndPaymentEachMoveThePromises() throws Exception {
        UUID id = underReview();
        next(id, "DOCUMENTS_COMPLETE", same());
        next(id, "ASSESSMENT_RECORDED", same());
        assertThat(outcomes(id, "ASSESS")).containsExactly("KEPT");
        assertThat(outcomes(id, "DECIDE")).containsExactly("OPEN");
        assertThat(promises(id, "DECIDE").getFirst().dueAt()).as("5 working days").isEqualTo("2026-12-08T15:59:59Z");

        next(id, "ASSESSMENT_RECORDED", same());
        assertThat(promises(id, "DECIDE")).as("a corrected assessment does not move the deadline").hasSize(1);

        next(id, "OFFER_APPROVAL_REQUESTED", c -> c.withOffer(new BigDecimal("4000.00")).withStatus(ClaimStatus.PENDING_APPROVAL));
        assertThat(outcomes(id, "DECIDE")).as("the claimant has no offer yet").containsExactly("OPEN");
        next(id, "OFFER_REFUSED", to(ClaimStatus.UNDER_REVIEW));
        assertThat(outcomes(id, "DECIDE")).containsExactly("OPEN");

        next(id, "OFFER_MADE", c -> c.withOffer(new BigDecimal("4000.00")).withStatus(ClaimStatus.OFFERED));
        assertThat(outcomes(id, "DECIDE")).containsExactly("KEPT");
        next(id, "OFFER_DECLINED", to(ClaimStatus.UNDER_REVIEW));
        assertThat(outcomes(id, "DECIDE")).containsExactly("KEPT", "OPEN");

        next(id, "OFFER_MADE", to(ClaimStatus.OFFERED));
        next(id, "OFFER_ACCEPTED", c -> c.withAccepted(c.offeredAmount()).withStatus(ClaimStatus.ACCEPTED));
        assertThat(promises(id, "PAY").getFirst().dueAt()).as("7 working days").isEqualTo("2026-12-10T15:59:59Z");
        next(id, "PAYMENT_RECORDED", to(ClaimStatus.SETTLED));
        assertThat(outcomes(id, "PAY")).containsExactly("KEPT");
        assertThat(outcomes(id, "STATUS_UPDATE")).as("nothing stays open on a closed claim").containsExactly("CANCELLED");
    }

    @Test
    void aNewQuestionAfterTheAssessmentCancelsDecide() throws Exception {
        UUID id = underReview();
        next(id, "DOCUMENTS_COMPLETE", same());
        next(id, "ASSESSMENT_RECORDED", same());
        next(id, "INFO_REQUESTED", to(ClaimStatus.INFO_REQUESTED));
        assertThat(outcomes(id, "DECIDE")).containsExactly("CANCELLED");
        next(id, "INFO_ANSWERED", to(ClaimStatus.UNDER_REVIEW));
        assertThat(outcomes(id, "ASSESS")).containsExactly("KEPT", "OPEN");
    }

    @Test
    void rejectionKeepsDecideAndCancelsTheRest() throws Exception {
        UUID id = underReview();
        change(id, "DOCUMENTS_COMPLETE", same());
        change(id, "ASSESSMENT_RECORDED", same());
        change(id, "CLAIM_REJECTED", to(ClaimStatus.REJECTED));
        assertThat(outcomes(id, "DECIDE")).containsExactly("KEPT");
        assertThat(outcomes(id, "STATUS_UPDATE")).containsExactly("CANCELLED");
    }

    @Test
    void withdrawalCancelsEverythingOpen() throws Exception {
        UUID id = reported();
        change(id, "CLAIM_WITHDRAWN", to(ClaimStatus.WITHDRAWN));
        assertThat(promiseReader.shown(id)).hasSize(2).extracting(Shown::outcome).containsOnly("CANCELLED");
    }

    @Test
    void aPromiseKeepsItsRuleVersionWhenANewOneIsAdded() throws Exception {
        clock.set("2027-06-01T02:00:00Z");
        UUID id = reported();
        Instant due = promises(id, "STATUS_UPDATE").getFirst().dueAt();
        jdbc.sql("""
                insert into promise_rule (id, version, market, line, type, working_days, effective_from, source)
                values ('MY-MOTOR-STATUS_UPDATE', 2, 'MY', 'MOTOR', 'STATUS_UPDATE', 1, date '2027-06-02', 'Newer rule')
                """).update();
        assertThat(promises(reported(), "STATUS_UPDATE").getFirst().ruleVersion()).as("not effective yet").isEqualTo(1);

        clock.set("2027-06-01T16:00:00Z"); // midnight in Malaysia, so already 2 June there
        assign(id, omar);
        change(id, "STATUS_UPDATE_RECORDED", same());
        Shown old = promises(id, "STATUS_UPDATE").getFirst();
        assertThat(old.ruleVersion()).isEqualTo(1);
        assertThat(old.dueAt()).isEqualTo(due);
        assertThat(old.ruleSource()).startsWith("BNM");
        Shown next = promises(id, "STATUS_UPDATE").getLast();
        assertThat(next.ruleVersion()).isEqualTo(2);
        assertThat(next.ruleSource()).isEqualTo("Newer rule");
        assertThat(next.dueAt()).isEqualTo("2027-06-03T15:59:59Z");
    }

    @Test
    void promisesAndRulesCannotBeRewritten() throws Exception {
        UUID id = reported();
        assertThatThrownBy(() -> jdbc.sql("update promise set due_at = due_at + interval '1 day' where claim_id = ?").param(id).update())
                .hasMessageContaining("never rewritten");
        assertThatThrownBy(() -> jdbc.sql("update promise set rule_version = 9 where claim_id = ?").param(id).update())
                .hasMessageContaining("never rewritten");
        assertThatThrownBy(() -> jdbc.sql("delete from promise where claim_id = ?").param(id).update())
                .hasMessageContaining("never rewritten");
        assertThatThrownBy(() -> jdbc.sql("update promise_rule set working_days = 99").update())
                .hasMessageContaining("append-only");
    }

    /** A second later, so promises of one type have a clear order. */
    private void next(UUID id, String action, UnaryOperator<Claim> change) {
        clock.set(clock.fixed().plus(Duration.ofSeconds(1)));
        change(id, action, change);
    }

    private static UnaryOperator<Claim> same() {
        return c -> c;
    }

    private static UnaryOperator<Claim> to(ClaimStatus status) {
        return c -> c.withStatus(status);
    }
}
