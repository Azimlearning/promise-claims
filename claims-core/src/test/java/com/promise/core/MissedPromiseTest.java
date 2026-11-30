package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.claims.PromiseReader.Shown;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * D-24, inbox 1: a promise that was already overdue when it fell away is MISSED, not CANCELLED.
 * Adapted from the domain reviewer's DomainAttackTest.
 */
class MissedPromiseTest extends LifecycleHttpBase {

    static final String ONE_ITEM = "\"items\":[{\"label\":\"Photo\",\"whyNeeded\":\"To see it\"}]";
    /** A week after ASSESS (due 2026-12-15) and DECIDE (due 2026-12-08) were due. */
    static final String WEEK_LATE = "2026-12-22T02:00:00Z";

    @Test
    void anOverdueAssessClosedByAQuestionIsMissedAndStaysVisible() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "documents-complete"));
        clock.set(WEEK_LATE);
        assertThat(only(id, "ASSESS").overdue()).isTrue();

        ok(act("omar", id, "info-requests", REASON, ONE_ITEM));

        Shown assess = only(id, "ASSESS");
        assertThat(assess.outcome()).isEqualTo("MISSED");
        assertThat(assess.closedAt()).isNotNull();
        assertThat(inEvent(id, "ASSESS")).containsExactly("MISSED");
        assertThat(inView(id, "aina", "ASSESS")).as("the claimant sees it too").containsExactly("MISSED");
        assertThat(inView(id, "omar", "ASSESS")).containsExactly("MISSED");

        ok(act("aina", id, "info-responses", answers(items(id))));
        assertThat(inEvent(id, "ASSESS")).as("a later event still carries it").containsExactly("MISSED", "OPEN");
    }

    @Test
    void anOverdueDecideClosedByAQuestionIsMissed() throws Exception {
        UUID id = assessed();
        clock.set(WEEK_LATE);
        assertThat(only(id, "DECIDE").overdue()).isTrue();
        ok(act("omar", id, "info-requests", REASON, ONE_ITEM));
        assertThat(only(id, "DECIDE").outcome()).isEqualTo("MISSED");
        assertThat(inEvent(id, "DECIDE")).containsExactly("MISSED");
    }

    @Test
    void rejectingMissesWhatIsOverdueAndCancelsWhatIsNotYetDue() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "documents-complete"));
        clock.set(WEEK_LATE);
        ok(act("omar", id, "rejection", REASON));
        assertThat(only(id, "ASSESS").outcome()).isEqualTo("MISSED");
        assertThat(only(id, "STATUS_UPDATE").outcome()).as("due in January, so not missed").isEqualTo("CANCELLED");
    }

    @Test
    void aWithdrawalMissesTheClaimantsOverdueAnswer() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "info-requests", REASON, ONE_ITEM));
        clock.set(WEEK_LATE);
        ok(act("aina", id, "withdrawal", REASON));
        assertThat(only(id, "PROVIDE_INFO").outcome()).isEqualTo("MISSED");
    }

    @Test
    void aPromiseNotYetDueIsStillCancelled() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "documents-complete"));
        ok(act("omar", id, "info-requests", REASON, ONE_ITEM));
        assertThat(only(id, "ASSESS").outcome()).isEqualTo("CANCELLED");
    }

    private Shown only(UUID id, String type) {
        List<Shown> found = promises(id, type);
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private List<String> inEvent(UUID id, String type) {
        return outcomesOf(lastEvent(id).at("/claim/promises"), type);
    }

    private List<String> inView(UUID id, String who, String type) throws Exception {
        return outcomesOf(ok(get("/api/claims/" + id, token(who))).get("promises"), type);
    }

    private static List<String> outcomesOf(JsonNode promises, String type) {
        List<String> out = new ArrayList<>();
        promises.forEach(p -> {
            if (p.get("type").asString().equals(type)) {
                out.add(p.get("outcome").asString());
            }
        });
        return out;
    }
}
