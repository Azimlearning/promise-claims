package com.promise.core;

import static com.promise.core.claims.ClaimStatus.OFFERED;
import static com.promise.core.claims.ClaimStatus.PENDING_APPROVAL;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class ApprovalTest extends LifecycleHttpBase {

    private static final String APPROVE = "\"approved\":true";
    private static final String REFUSE = "\"approved\":false";

    @ParameterizedTest
    @CsvSource({"10000.00,OFFERED", "10000.01,PENDING_APPROVAL"})
    void anOfferAboveTheOfficersLimitWaits(String offer, String status) throws Exception {
        UUID id = assessedWithReserve("20000.00");
        assertThat(ok(act("omar", id, "offers", amount(offer), REASON)).get("status").asString()).isEqualTo(status);
        assertThat(pendingApprovals(id)).hasSize(status.equals("OFFERED") ? 0 : 1);
        assertThat(outcomes(id, "DECIDE")).containsExactly(status.equals("OFFERED") ? "KEPT" : "OPEN");
    }

    @Test
    void aReserveAtTheLimitTakesEffectAndOneCentAboveWaits() throws Exception {
        UUID id = underReview();
        assertThat(ok(act("omar", id, "reserve", amount("10000.00"), REASON)).at("/reserve/amount").asString()).isEqualTo("10000.00");

        JsonNode waiting = ok(act("omar", id, "reserve", amount("10000.01"), REASON));
        assertThat(waiting.get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(waiting.at("/reserve/amount").asString()).as("the old reserve stays effective").isEqualTo("10000.00");
        assertThat(lastEvent(id).at("/claim/exposureAmount").asString()).isEqualTo("10000.00");
        refused(act("omar", id, "reserve", amount("9000.00"), REASON), 422, "APPROVAL_PENDING");

        JsonNode approved = ok(decide("mei", id, APPROVE));
        assertThat(approved.at("/reserve/amount").asString()).isEqualTo("10000.01");
        assertThat(approved.get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(lastEvent(id).at("/claim/exposureAmount").asString()).isEqualTo("10000.01");
        assertThat(jdbc.sql("select amount from reserve_entry where claim_id = ? order by created_at").param(id).query(String.class).list())
                .containsExactly("5000.00", "10000.00", "10000.01");
        assertThat(version(id)).isEqualTo(5);
        assertThat(audits(id)).containsExactly("CLAIM_REPORTED", "ASSIGNMENT_ACCEPTED", "RESERVE_CHANGED",
                "RESERVE_APPROVAL_REQUESTED", "RESERVE_APPROVED");
        assertThat(jdbc.sql("select count(*) from outbox where claim_id = ?").param(id).query(Integer.class).single()).isEqualTo(5);
    }

    @Test
    void aRefusedReserveChangesNothingAndNeedsAReason() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        refused(decide("mei", id, REFUSE), 422, "REASON_REQUIRED");
        JsonNode after = ok(decide("mei", id, REFUSE, REASON));
        assertThat(after.at("/reserve/amount").asString()).isEqualTo("5000.00");
        assertThat(audits(id)).last().isEqualTo("RESERVE_REFUSED");
        ok(act("omar", id, "reserve", amount("9000.00"), REASON));
    }

    @Test
    void anApprovedOfferReachesTheClaimantAndARefusedOneGoesBack() throws Exception {
        UUID id = inState(PENDING_APPROVAL);
        assertThat(read(get("/api/claims/" + id, token("aina"))).get("offer").isNull()).as("not offered yet").isTrue();
        JsonNode refusedOffer = ok(decide("mei", id, REFUSE, REASON));
        assertThat(refusedOffer.get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(refusedOffer.get("offer").isNull()).isTrue();
        assertThat(outcomes(id, "DECIDE")).containsExactly("OPEN");

        ok(act("omar", id, "offers", amount("14000.00"), REASON));
        assertThat(ok(decide("mei", id, APPROVE)).get("status").asString()).isEqualTo("OFFERED");
        assertThat(outcomes(id, "DECIDE")).containsExactly("KEPT");
        assertThat(read(get("/api/claims/" + id, token("aina"))).at("/offer/amount").asString()).isEqualTo("14000.00");
        assertThat(lastEvent(id).at("/claim/exposureAmount").asString()).as("still the reserve").isEqualTo("20000.00");
        ok(act("aina", id, "offer-decision", "\"accepted\":true"));
        assertThat(lastEvent(id).at("/claim/exposureAmount").asString()).isEqualTo("14000.00");
    }

    @ParameterizedTest
    @CsvSource({"20000.00,true", "20000.01,false"})
    void theManagersOwnLimitMustCoverTheAmount(String reserve, boolean allowed) throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "reserve", amount(reserve), REASON));
        if (allowed) {
            ok(decide("lim", id, APPROVE));
        } else {
            refused(decide("lim", id, APPROVE), 422, "ABOVE_YOUR_AUTHORITY");
            refused(decide("lim", id, REFUSE, REASON), 422, "ABOVE_YOUR_AUTHORITY");
            ok(decide("mei", id, APPROVE));
        }
    }

    /** Only officers can ask today, so the request is made to look like the manager asked. */
    @Test
    void nobodyDecidesTheirOwnRequest() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        UUID approval = pendingApprovals(id).getFirst();
        int asked = version(id);
        jdbc.sql("update approval set requested_by = ? where id = ?").params(mei, approval).update();
        refused(decide("mei", id, APPROVE), 422, "SELF_APPROVAL");
        refused(decide("mei", id, REFUSE, REASON), 422, "SELF_APPROVAL");
        assertThat(version(id)).isEqualTo(asked);
        ok(decide("max", id, APPROVE));
    }

    @Test
    void anotherMarketsManagerCannotSeeOrDecide() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        refused(decide("sue", id, APPROVE), 404, "NOT_FOUND");
        assertThat(listed("sue", id)).isNull();
        assertThat(listed("mei", id)).isNotNull();
    }

    @Test
    void onlyManagersListAndDecide() throws Exception {
        UUID id = inState(PENDING_APPROVAL);
        for (String who : List.of("omar", "aina")) {
            assertThat(get("/api/approvals", token(who)).statusCode()).isEqualTo(403);
            assertThat(decide(who, id, APPROVE).statusCode()).isEqualTo(403);
        }
        refused(post("/api/approvals/" + UUID.randomUUID() + "/decision", token("mei"), null, body(1, APPROVE)), 404, "NOT_FOUND");
        assertThat(decide("mei", id).statusCode()).as("approved is missing").isEqualTo(400);
    }

    @Test
    void theListShowsWhatTheManagerNeedsToDecide() throws Exception {
        UUID id = inState(PENDING_APPROVAL);
        JsonNode a = listed("mei", id);
        assertThat(a.get("subject").asString()).isEqualTo("SETTLEMENT");
        assertThat(a.at("/amount/amount").asString()).isEqualTo("15000.00");
        assertThat(a.at("/amount/currency").asString()).isEqualTo("MYR");
        assertThat(a.get("requestedBy").asString()).isEqualTo("omar");
        assertThat(a.get("reason").asString()).isEqualTo("a good reason");
        assertThat(a.get("claimVersion").asInt()).isEqualTo(version(id));
        ok(decide("mei", id, APPROVE));
        assertThat(listed("mei", id)).as("decided").isNull();
    }

    @Test
    void anOfficerWithoutALimitMayDecideNothingAlone() throws Exception {
        UUID id = reported(ainaSgPolicy);
        assign(id, sam);
        JsonNode after = ok(act("sam", id, "reserve", amount("0.01"), REASON));
        assertThat(after.at("/reserve/amount").asString()).isEqualTo("3000.00");
        assertThat(ok(decide("sue", id, APPROVE)).at("/reserve/amount").asString()).isEqualTo("0.01");
    }

    @Test
    void withdrawalCancelsPendingApprovals() throws Exception {
        UUID id = inState(PENDING_APPROVAL);
        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        List<UUID> pending = pendingApprovals(id);
        assertThat(pending).hasSize(2);
        int before = version(id);
        ok(act("aina", id, "withdrawal", REASON));
        assertThat(pendingApprovals(id)).isEmpty();
        for (UUID approval : pending) {
            String path = "/api/approvals/" + approval + "/decision";
            refused(post(path, token("mei"), null, body(before, APPROVE)), 409, "CLAIM_CHANGED");
            refused(post(path, token("mei"), null, body(version(id), APPROVE)), 422, "APPROVAL_NOT_PENDING");
        }
        assertThat(status(id)).isEqualTo("WITHDRAWN");
    }

    @Test
    void acceptingTheOfferCancelsAReserveRequest() throws Exception {
        UUID id = inState(OFFERED);
        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        ok(act("aina", id, "offer-decision", "\"accepted\":true"));
        assertThat(pendingApprovals(id)).isEmpty();
        assertThat(lastEvent(id).at("/claim/exposureAmount").asString()).isEqualTo("4200.00");
    }

    @Test
    void anApprovedReserveMayNotFallBelowAnOfferMadeMeanwhile() throws Exception {
        UUID id = assessedWithReserve("50000.00");
        ok(act("omar", id, "reserve", amount("12000.00"), REASON));
        ok(act("omar", id, "offers", amount("20000.00"), REASON));
        UUID reserveRequest = jdbc.sql("select id from approval where claim_id = ? and subject = 'RESERVE'").param(id).query(UUID.class).single();
        String path = "/api/approvals/" + reserveRequest + "/decision";
        refused(post(path, token("mei"), null, body(version(id), APPROVE)), 422, "RESERVE_BELOW_OFFER");
        ok(post(path, token("mei"), null, body(version(id), REFUSE, REASON)));
        assertThat(status(id)).isEqualTo("PENDING_APPROVAL");
    }

    @Test
    void whenTwoManagersDecideAtOnceOneWins() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID id = inState(PENDING_APPROVAL);
            String path = "/api/approvals/" + pendingApprovals(id).getFirst() + "/decision";
            int version = version(id);
            List<Integer> codes = together(
                    () -> post(path, token("mei"), null, body(version, APPROVE)),
                    () -> post(path, token("max"), null, body(version, REFUSE, REASON)));
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
            assertThat(version(id)).isEqualTo(version + 1);
            String recorded = jdbc.sql("select status from approval where claim_id = ?").param(id).query(String.class).single();
            assertThat(status(id)).isEqualTo(recorded.equals("APPROVED") ? "OFFERED" : "UNDER_REVIEW");
            assertThat(audits(id)).last().isEqualTo("OFFER_" + recorded);
        }
    }

    /** Both callers guess the next version, so only the approval row itself can stop the second. */
    @Test
    void oneReserveRequestIsNeverAppliedTwice() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID id = underReview();
            ok(act("omar", id, "reserve", amount("30000.00"), REASON));
            String path = "/api/approvals/" + pendingApprovals(id).getFirst() + "/decision";
            int version = version(id);
            List<Integer> codes = together(
                    () -> post(path, token("mei"), null, body(version, APPROVE)),
                    () -> post(path, token("max"), null, body(version + 1, APPROVE)));
            assertThat(codes).contains(200).doesNotContain(500);
            assertThat(codes.stream().filter(c -> c == 200)).hasSize(1);
            assertThat(jdbc.sql("select count(*) from reserve_entry where claim_id = ? and amount = 30000").param(id)
                    .query(Integer.class).single()).isEqualTo(1);
        }
    }

    @Test
    void whenWithdrawalAndApprovalRaceOneWins() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID id = inState(PENDING_APPROVAL);
            String path = "/api/approvals/" + pendingApprovals(id).getFirst() + "/decision";
            int version = version(id);
            List<Integer> codes = together(
                    () -> post(path, token("mei"), null, body(version, APPROVE)),
                    () -> act("aina", id, "withdrawal", version, REASON));
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
            String recorded = jdbc.sql("select status from approval where claim_id = ?").param(id).query(String.class).single();
            assertThat(recorded).isEqualTo(status(id).equals("WITHDRAWN") ? "CANCELLED" : "APPROVED");
        }
    }

    private List<Integer> together(Callable<HttpResponse<String>> first, Callable<HttpResponse<String>> second) throws Exception {
        for (String who : List.of("mei", "max", "aina")) {
            token(who);
        }
        CyclicBarrier start = new CyclicBarrier(2);
        List<Callable<Integer>> calls = new ArrayList<>();
        for (Callable<HttpResponse<String>> call : List.of(first, second)) {
            calls.add(() -> {
                start.await();
                return call.call().statusCode();
            });
        }
        List<Integer> codes = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (var f : pool.invokeAll(calls)) {
                codes.add(f.get());
            }
        }
        return codes;
    }

    private HttpResponse<String> decide(String who, UUID claimId, String... fields) throws Exception {
        return post("/api/approvals/" + pendingApprovals(claimId).getFirst() + "/decision", token(who), null, body(version(claimId), fields));
    }

    private JsonNode listed(String who, UUID claimId) throws Exception {
        for (JsonNode a : ok(get("/api/approvals", token(who)))) {
            if (a.get("claimId").asString().equals(claimId.toString())) {
                return a;
            }
        }
        return null;
    }

    private List<UUID> pendingApprovals(UUID claimId) {
        return jdbc.sql("select id from approval where claim_id = ? and status = 'PENDING' order by requested_at").param(claimId)
                .query(UUID.class).list();
    }

    private List<String> audits(UUID claimId) {
        return jdbc.sql("select action from audit_entry where claim_id = ? order by claim_version").param(claimId).query(String.class).list();
    }
}
