package com.promise.core;

import static com.promise.core.claims.ClaimStatus.PENDING_APPROVAL;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ClaimReadsTest extends LifecycleHttpBase {

    @Test
    void theListIsPagedNewestFirst() throws Exception {
        clock.set("2029-06-01T00:00:00Z"); // later than any other test's claims
        List<String> expected = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            clock.set(clock.fixed().plus(Duration.ofSeconds(1)));
            expected.addFirst(reported().toString());
        }
        JsonNode first = ok(get("/api/claims?page=0&size=2", token("aina")));
        JsonNode second = ok(get("/api/claims?page=1&size=2", token("aina")));
        assertThat(ids(first)).containsExactly(expected.get(0), expected.get(1));
        assertThat(ids(second).getFirst()).isEqualTo(expected.get(2));
        assertThat(first.get("total").asLong()).isEqualTo(
                jdbc.sql("select count(*) from claim where claimant_id = ?").param(aina).query(Long.class).single());
        assertThat(first.get("page").asInt()).isZero();
        assertThat(second.get("page").asInt()).isEqualTo(1);
        assertThat(first.get("size").asInt()).isEqualTo(2);
        assertThat(ok(get("/api/claims?page=2147483647&size=100", token("aina"))).get("items").size()).isZero();
    }

    @Test
    void theListIsFilteredByStatus() throws Exception {
        clock.set("2029-02-01T00:00:00Z");
        UUID withdrawn = reported();
        ok(act("aina", withdrawn, "withdrawal", REASON));
        clock.set("2029-02-01T00:01:00Z");
        reported();
        JsonNode page = ok(get("/api/claims?status=WITHDRAWN&size=100", token("aina")));
        assertThat(ids(page)).contains(withdrawn.toString());
        for (JsonNode c : page.get("items")) {
            assertThat(c.get("status").asString()).isEqualTo("WITHDRAWN");
        }
        assertThat(page.get("total").asLong()).isEqualTo(page.get("items").size());
    }

    @Test
    void claimantsSeeTheirOwnAndStaffSeeTheirMarket() throws Exception {
        clock.set("2029-03-01T00:00:00Z");
        String my = reported().toString();
        String sg = reported(ainaSgPolicy).toString();
        assertThat(ids(list("aina"))).contains(my, sg);
        assertThat(ids(list("ben"))).doesNotContain(my, sg);
        assertThat(ids(list("omar"))).contains(my).doesNotContain(sg);
        assertThat(ids(list("mei"))).contains(my).doesNotContain(sg);
        assertThat(ids(list("sam"))).contains(sg).doesNotContain(my);
        assertThat(list("aina").at("/items/0/reserve").isNull()).isTrue();
        assertThat(list("omar").at("/items/0/reserve/amount").asString()).isEqualTo("5000.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101", "status=NONSENSE", "page=x"})
    void badListParametersAreRefused(String query) throws Exception {
        assertThat(get("/api/claims?" + query, token("aina")).statusCode()).isEqualTo(400);
    }

    @Test
    void theClaimantsTimelineHidesReserveAndApprovalEntries() throws Exception {
        UUID id = inState(PENDING_APPROVAL);
        ok(act("omar", id, "reserve", amount("30000.00"), "\"reason\":\"secret reserve reason\""));
        UUID settlement = jdbc.sql("select id from approval where claim_id = ? and subject = 'SETTLEMENT'").param(id).query(UUID.class).single();
        ok(post("/api/approvals/" + settlement + "/decision", token("mei"), null,
                body(version(id), "\"approved\":true", "\"reason\":\"secret approval reason\"")));

        JsonNode staff = timeline("omar", id);
        assertThat(actions(staff)).containsExactly("CLAIM_REPORTED", "ASSIGNMENT_ACCEPTED", "DOCUMENTS_COMPLETE", "ASSESSMENT_RECORDED",
                "RESERVE_CHANGED", "OFFER_APPROVAL_REQUESTED", "RESERVE_APPROVAL_REQUESTED", "OFFER_APPROVED");
        JsonNode claimant = timeline("aina", id);
        assertThat(actions(claimant)).containsExactly("CLAIM_REPORTED", "ASSIGNMENT_ACCEPTED", "DOCUMENTS_COMPLETE",
                "ASSESSMENT_RECORDED", "OFFER_READY");
        assertThat(claimant.toString()).doesNotContain("secret", "RESERVE", "30000", "20000", "APPROVED", "mei");

        // D-28, inbox 3: the claimant learns the offer is ready, not who approved it or why.
        JsonNode last = claimant.get(claimant.size() - 1);
        assertThat(last.has("actorName")).isFalse();
        assertThat(last.get("reason").isNull()).isTrue();
        assertThat(last.get("toStatus").asString()).isEqualTo("OFFERED");
        JsonNode staffLast = staff.get(staff.size() - 1);
        assertThat(staffLast.get("actorName").asString()).as("staff still see the manager").isEqualTo("mei");
        assertThat(staffLast.get("reason").asString()).isEqualTo("secret approval reason");
        assertThat(claimant.get(0).get("actorName").asString()).isEqualTo("aina");
        assertThat(claimant.get(0).get("fromStatus").isNull()).isTrue();
        assertThat(claimant.get(0).get("at").asString()).startsWith("2026-12-01T02:0");
    }

    @Test
    void anActionNobodyClassifiedStaysHiddenFromTheClaimant() throws Exception {
        UUID id = underReview();
        change(id, "SOMETHING_NEW", c -> c);
        assertThat(actions(timeline("omar", id))).contains("SOMETHING_NEW");
        assertThat(actions(timeline("aina", id))).doesNotContain("SOMETHING_NEW");
    }

    @Test
    void theClaimantReadsTheStatusUpdateAndTheTimelineIsScoped() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "status-updates", "\"reason\":\"The workshop report is expected on Friday\""));
        assertThat(timeline("aina", id).toString()).contains("The workshop report is expected on Friday");
        assertThat(get("/api/claims/" + id + "/timeline", token("ben")).statusCode()).isEqualTo(404);
        assertThat(get("/api/claims/" + id + "/timeline", token("sam")).statusCode()).isEqualTo(404);
        assertThat(get("/api/claims/" + id + "/timeline", null).statusCode()).isEqualTo(401);
    }

    @Test
    void claimantsListTheirOwnPolicies() throws Exception {
        JsonNode mine = ok(get("/api/policies", token("ben")));
        assertThat(mine.size()).isEqualTo(1);
        JsonNode p = mine.get(0);
        assertThat(p.get("policyId").asString()).isEqualTo(benPolicy.toString());
        assertThat(p.get("policyNumber").asString()).isEqualTo("P-2");
        assertThat(p.get("line").asString()).isEqualTo("MOTOR");
        assertThat(p.get("market").asString()).isEqualTo("MY");
        assertThat(p.get("coverFrom").asString()).isEqualTo("2026-01-01");
        assertThat(p.get("coverTo").asString()).isEqualTo("2030-12-31");
        assertThat(p.at("/limit/amount").asString()).isEqualTo("80000.00");
        assertThat(p.at("/limit/currency").asString()).isEqualTo("MYR");
        assertThat(get("/api/policies", token("omar")).statusCode()).isEqualTo(403);
    }

    private JsonNode list(String who) throws Exception {
        return ok(get("/api/claims?size=100", token(who)));
    }

    private JsonNode timeline(String who, UUID id) throws Exception {
        return ok(get("/api/claims/" + id + "/timeline", token(who)));
    }

    private static List<String> ids(JsonNode page) {
        List<String> out = new ArrayList<>();
        page.get("items").forEach(c -> out.add(c.get("claimId").asString()));
        return out;
    }

    private static List<String> actions(JsonNode timeline) {
        List<String> out = new ArrayList<>();
        timeline.forEach(e -> out.add(e.get("action").asString()));
        return out;
    }
}
