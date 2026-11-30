package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.claims.ClaimStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** D-28, inbox 16 and 17: a claimant never sees the approval step, nor any staff member's name on the timeline. */
class ClaimantSeesNoApprovalTest extends LifecycleHttpBase {

    @Test
    void aClaimWaitingForApprovalLooksUnderReviewToTheClaimant() throws Exception {
        UUID id = inState(ClaimStatus.PENDING_APPROVAL);

        assertThat(ok(get("/api/claims/" + id, token("aina"))).get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(statusInList("aina", "", id)).isEqualTo("UNDER_REVIEW");
        assertThat(ids("aina", "&status=UNDER_REVIEW")).contains(id.toString());
        assertThat(ids("aina", "&status=PENDING_APPROVAL")).as("the filter must not give it away").doesNotContain(id.toString());

        assertThat(ok(get("/api/claims/" + id, token("omar"))).get("status").asString()).as("staff").isEqualTo("PENDING_APPROVAL");
        assertThat(statusInList("mei", "&status=PENDING_APPROVAL", id)).as("staff").isEqualTo("PENDING_APPROVAL");
        assertThat(ids("mei", "&status=UNDER_REVIEW")).as("staff").doesNotContain(id.toString());
    }

    @Test
    void aClaimantRefusedWhileItWaitsHearsUnderReview() throws Exception {
        UUID id = inState(ClaimStatus.PENDING_APPROVAL);
        JsonNode refused = read(act("aina", id, "offer-decision", "\"accepted\":true"));
        assertThat(refused.get("code").asString()).isEqualTo("WRONG_STATE");
        assertThat(refused.get("detail").asString()).doesNotContain("PENDING_APPROVAL").contains("UNDER_REVIEW");
        assertThat(read(act("omar", id, "rejection", REASON)).get("detail").asString()).as("staff")
                .contains("PENDING_APPROVAL");

        // The server's own rule still uses the real status: the claimant may withdraw while it waits.
        JsonNode withdrawn = ok(act("aina", id, "withdrawal", REASON));
        assertThat(withdrawn.get("status").asString()).isEqualTo("WITHDRAWN");
        JsonNode last = timeline("aina", id).get(timeline("aina", id).size() - 1);
        assertThat(last.get("action").asString()).isEqualTo("CLAIM_WITHDRAWN");
        assertThat(last.get("fromStatus").asString()).isEqualTo("UNDER_REVIEW");
    }

    @Test
    void theOfferReadyEntryComesFromUnderReview() throws Exception {
        UUID id = inState(ClaimStatus.PENDING_APPROVAL);
        UUID approval = jdbc.sql("select id from approval where claim_id = ? and subject = 'SETTLEMENT'").param(id)
                .query(UUID.class).single();
        ok(post("/api/approvals/" + approval + "/decision", token("mei"), null, body(version(id), "\"approved\":true", REASON)));

        JsonNode timeline = timeline("aina", id);
        JsonNode last = timeline.get(timeline.size() - 1);
        assertThat(last.get("action").asString()).isEqualTo("OFFER_READY");
        assertThat(last.get("fromStatus").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(timeline.toString()).as("claimant timeline").doesNotContain("PENDING_APPROVAL");
        assertThat(timeline("omar", id).toString()).as("staff timeline").contains("PENDING_APPROVAL");
    }

    @Test
    void theClaimantsTimelineNamesNoStaffMember() throws Exception {
        jdbc.sql("insert into staff_line values (?, 'MOTOR') on conflict do nothing").param(olga).update();
        try {
            UUID id = underReview();
            ok(post("/api/claims/" + id + "/reassignment", token("mei"), null,
                    "{\"expectedVersion\":" + version(id) + ",\"officerId\":\"" + olga + "\",\"reason\":\"Omar is on leave\"}"));
            ok(act("olga", id, "status-updates", "\"reason\":\"Photos received\""));

            JsonNode timeline = timeline("aina", id);
            assertThat(timeline.toString()).as("claimant timeline").doesNotContain("\"mei\"", "\"omar\"", "\"olga\"");
            List<String> named = new ArrayList<>();
            for (JsonNode e : timeline) {
                if (e.has("actorName")) {
                    named.add(e.get("action").asString() + " " + e.get("actorName").asString());
                }
            }
            assertThat(named).as("only the claimant's own entries carry a name").containsExactly("CLAIM_REPORTED aina");
            assertThat(timeline("omar", id).toString()).as("staff timeline").contains("\"mei\"", "\"olga\"");
        } finally {
            jdbc.sql("delete from staff_line where user_id = ?").param(olga).update();
        }
    }

    private JsonNode timeline(String who, UUID id) throws Exception {
        return ok(get("/api/claims/" + id + "/timeline", token(who)));
    }

    private List<String> ids(String who, String filter) throws Exception {
        return everyClaim(who, filter).stream().map(c -> c.get("claimId").asString()).toList();
    }

    private String statusInList(String who, String filter, UUID id) throws Exception {
        return everyClaim(who, filter).stream().filter(c -> c.get("claimId").asString().equals(id.toString()))
                .map(c -> c.get("status").asString()).findFirst().orElse("not in the list");
    }

    /** Every page, as other tests leave newer claims behind. */
    private List<JsonNode> everyClaim(String who, String filter) throws Exception {
        List<JsonNode> all = new ArrayList<>();
        for (int page = 0; ; page++) {
            JsonNode items = ok(get("/api/claims?size=100&page=" + page + filter, token(who))).get("items");
            if (items.isEmpty()) {
                return all;
            }
            items.forEach(all::add);
        }
    }
}
