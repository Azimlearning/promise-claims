package com.promise.core;

import static com.promise.core.claims.ClaimStatus.ACCEPTED;
import static com.promise.core.claims.ClaimStatus.INFO_REQUESTED;
import static com.promise.core.claims.ClaimStatus.OFFERED;
import static com.promise.core.claims.ClaimStatus.PENDING_APPROVAL;
import static com.promise.core.claims.ClaimStatus.REJECTED;
import static com.promise.core.claims.ClaimStatus.SETTLED;
import static com.promise.core.claims.ClaimStatus.UNDER_REVIEW;
import static com.promise.core.claims.ClaimStatus.WITHDRAWN;
import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.claims.ClaimStatus;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ClaimLifecycleTest extends LifecycleHttpBase {

    /** The whole story, checking after every command: one audit row, one event and the right exposure. */
    @Test
    void everyCommandWritesOneAuditRowAndOneEventWithTheRightExposure() throws Exception {
        UUID id = reported();
        after(id, 1, "CLAIM_REPORTED", "REPORTED", "5000.00");
        assign(id, omar);
        after(id, 2, "ASSIGNMENT_ACCEPTED", "UNDER_REVIEW", "5000.00");
        ok(act("omar", id, "info-requests", REASON, ITEMS));
        after(id, 3, "INFO_REQUESTED", "INFO_REQUESTED", "5000.00");
        ok(act("omar", id, "status-updates", REASON));
        after(id, 4, "STATUS_UPDATE_RECORDED", "INFO_REQUESTED", "5000.00");
        ok(act("aina", id, "info-responses", answers(items(id)[0])));
        after(id, 5, "INFO_ANSWERED", "INFO_REQUESTED", "5000.00");
        ok(act("aina", id, "info-responses", answers(items(id)[1])));
        after(id, 6, "INFO_ANSWERED", "UNDER_REVIEW", "5000.00");
        ok(act("omar", id, "assessment", amount("4200.00"), REASON));
        after(id, 7, "ASSESSMENT_RECORDED", "UNDER_REVIEW", "5000.00");
        ok(act("omar", id, "reserve", amount("6000.00"), REASON));
        after(id, 8, "RESERVE_CHANGED", "UNDER_REVIEW", "6000.00");
        ok(act("omar", id, "offers", amount("4000.00"), REASON));
        after(id, 9, "OFFER_MADE", "OFFERED", "6000.00");
        ok(act("aina", id, "offer-decision", "\"accepted\":false", REASON));
        after(id, 10, "OFFER_DECLINED", "UNDER_REVIEW", "6000.00");
        ok(act("omar", id, "offers", amount("4200.00"), REASON));
        after(id, 11, "OFFER_MADE", "OFFERED", "6000.00");
        ok(act("aina", id, "offer-decision", "\"accepted\":true"));
        after(id, 12, "OFFER_ACCEPTED", "ACCEPTED", "4200.00");
        ok(act("omar", id, "payment"));
        after(id, 13, "PAYMENT_RECORDED", "SETTLED", "0.00");
        assertThat(jdbc.sql("select amount from offer_entry where claim_id = ? order by created_at").param(id).query(String.class).list())
                .as("a declined offer stays in the history").containsExactly("4000.00", "4200.00");
    }

    @Test
    void documentsCompleteRejectionAndWithdrawalAlsoWriteOneOfEach() throws Exception {
        UUID rejected = underReview();
        ok(act("omar", rejected, "documents-complete"));
        after(rejected, 3, "DOCUMENTS_COMPLETE", "UNDER_REVIEW", "5000.00");
        ok(act("omar", rejected, "rejection", REASON));
        after(rejected, 4, "CLAIM_REJECTED", "REJECTED", "0.00");
        UUID withdrawn = reported();
        ok(act("aina", withdrawn, "withdrawal", REASON));
        after(withdrawn, 2, "CLAIM_WITHDRAWN", "WITHDRAWN", "0.00");
    }

    private void after(UUID id, int version, String action, String status, String exposure) {
        assertThat(version(id)).isEqualTo(version);
        assertThat(status(id)).isEqualTo(status);
        assertThat(rows("audit_entry", id)).isEqualTo(version);
        assertThat(rows("outbox", id)).isEqualTo(version);
        assertThat(jdbc.sql("select action from audit_entry where claim_id = ? order by claim_version desc limit 1").param(id)
                .query(String.class).single()).isEqualTo(action);
        JsonNode event = lastEvent(id);
        assertThat(event.get("eventType").asString()).isEqualTo(action);
        assertThat(event.at("/claim/version").asInt()).isEqualTo(version);
        assertThat(event.at("/claim/status").asString()).isEqualTo(status);
        assertThat(event.at("/claim/exposureAmount").asString()).isEqualTo(exposure);
    }

    private long rows(String table, UUID claimId) {
        return jdbc.sql("select count(*) from " + table + " where claim_id = ?").param(claimId).query(Long.class).single();
    }

    @Test
    void publishedPromisesMatchTheContract() throws Exception {
        UUID id = inState(ACCEPTED);
        JsonNode event = lastEvent(id);
        JsonNode contract = json.readTree(Files.readString(Path.of("../contracts/examples/claim-event-with-promises.json")));
        assertThat(fields(event)).isEqualTo(fields(contract));
        assertThat(fields(event.get("claim"))).isEqualTo(fields(contract.get("claim")));

        JsonNode pay = null;
        for (JsonNode p : event.at("/claim/promises")) {
            pay = p.get("type").asString().equals("PAY") ? p : pay;
        }
        JsonNode expected = contract.at("/claim/promises/0");
        assertThat(fields(pay)).isEqualTo(fields(expected));
        for (String field : new String[]{"type", "owedBy", "dueAt", "outcome", "ruleId", "ruleVersion"}) {
            assertThat(pay.get(field)).as(field).isEqualTo(expected.get(field));
        }
    }

    private static Map<String, String> fields(JsonNode node) {
        Map<String, String> out = new LinkedHashMap<>();
        node.propertyStream().forEach(e -> out.put(e.getKey(), e.getValue().getNodeType().toString()));
        return out;
    }

    private record Command(String who, String path, String... fields) {
    }

    private static final Map<String, Command> COMMANDS = Map.ofEntries(
            Map.entry("withdrawal", new Command("aina", "withdrawal", REASON)),
            Map.entry("offer-decision", new Command("aina", "offer-decision", "\"accepted\":true")),
            Map.entry("info-responses", new Command("aina", "info-responses")),
            Map.entry("info-requests", new Command("omar", "info-requests", REASON, ITEMS)),
            Map.entry("assessment", new Command("omar", "assessment", amount("4200.00"), REASON)),
            Map.entry("status-updates", new Command("omar", "status-updates", REASON)),
            Map.entry("reserve", new Command("omar", "reserve", amount("20000.00"), REASON)),
            Map.entry("offers", new Command("omar", "offers", amount("4200.00"), REASON)),
            Map.entry("rejection", new Command("omar", "rejection", REASON)),
            Map.entry("payment", new Command("omar", "payment")),
            Map.entry("documents-complete", new Command("omar", "documents-complete")));

    /** What each command leads to from each state. Anything not listed must be refused. */
    private static final Map<ClaimStatus, Map<String, ClaimStatus>> LEGAL = Map.of(
            UNDER_REVIEW, Map.of("withdrawal", WITHDRAWN, "info-requests", INFO_REQUESTED, "assessment", UNDER_REVIEW,
                    "status-updates", UNDER_REVIEW, "reserve", UNDER_REVIEW, "offers", OFFERED, "rejection", REJECTED),
            INFO_REQUESTED, Map.of("withdrawal", WITHDRAWN, "info-responses", UNDER_REVIEW, "status-updates", INFO_REQUESTED,
                    "reserve", INFO_REQUESTED),
            PENDING_APPROVAL, Map.of("withdrawal", WITHDRAWN, "status-updates", PENDING_APPROVAL, "reserve", PENDING_APPROVAL),
            OFFERED, Map.of("withdrawal", WITHDRAWN, "offer-decision", ACCEPTED, "status-updates", OFFERED, "reserve", OFFERED),
            ACCEPTED, Map.of("status-updates", ACCEPTED, "payment", SETTLED));

    @ParameterizedTest
    @EnumSource(value = ClaimStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "REPORTED")
    void eachStateAllowsExactlyItsOwnCommands(ClaimStatus from) throws Exception {
        Map<String, ClaimStatus> legal = LEGAL.getOrDefault(from, Map.of());
        UUID shared = inState(from);
        int version = version(shared);
        for (Command c : COMMANDS.values()) {
            if (legal.containsKey(c.path())) {
                UUID fresh = inState(from);
                JsonNode after = ok(send(c, fresh));
                assertThat(after.get("status").asString()).as(from + " " + c.path()).isEqualTo(legal.get(c.path()).name());
            } else if (from == UNDER_REVIEW && c.path().equals("documents-complete")) {
                refused(send(c, shared), 422, "DOCUMENTS_ALREADY_COMPLETE");
            } else {
                refused(send(c, shared), 422, "WRONG_STATE");
            }
        }
        assertThat(version(shared)).as("refused commands change nothing").isEqualTo(version);
        assertThat(rows("audit_entry", shared)).isEqualTo(version);
    }

    @Test
    void aReportedClaimCanOnlyBeWithdrawn() throws Exception {
        UUID id = reported();
        for (Command c : COMMANDS.values()) {
            if (c.who().equals("omar")) {
                refused(send(c, id), 422, "NOT_YOUR_CLAIM");
            } else if (!c.path().equals("withdrawal")) {
                refused(send(c, id), 422, "WRONG_STATE");
            }
        }
        ok(send(COMMANDS.get("withdrawal"), id));
    }

    private HttpResponse<String> send(Command c, UUID id) throws Exception {
        UUID[] waiting = items(id);
        String[] fields = c.path().equals("info-responses")
                ? new String[]{answers(waiting.length == 0 ? new UUID[]{UUID.randomUUID()} : waiting)} : c.fields();
        return act(c.who(), id, c.path(), fields);
    }

    @Test
    void rolesOwnershipMarketAndAssignmentAreEachChecked() throws Exception {
        UUID id = underReview();
        for (Command c : COMMANDS.values()) {
            boolean claimantCommand = c.who().equals("aina");
            String[] fields = c.path().equals("info-responses") ? new String[]{answers(UUID.randomUUID())} : c.fields();
            assertThat(act(claimantCommand ? "omar" : "aina", id, c.path(), fields).statusCode()).as(c.path()).isEqualTo(403);
            assertThat(act("mei", id, c.path(), fields).statusCode()).as(c.path()).isEqualTo(403);
            refused(act(claimantCommand ? "ben" : "sam", id, c.path(), fields), 404, "NOT_FOUND");
            refused(act(c.who(), id, c.path(), version(id) - 1, fields), 409, "CLAIM_CHANGED");
            if (!claimantCommand) {
                refused(act("olga", id, c.path(), fields), 422, "NOT_YOUR_CLAIM");
            }
        }
        assertThat(version(id)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "info-requests|{}",
            "info-requests|{\"expectedVersion\":2,\"reason\":\"a reason\",\"items\":[]}",
            "info-requests|{\"expectedVersion\":2,\"reason\":\"a reason\",\"items\":[{\"label\":\"Photos\"}]}",
            "info-requests|{\"expectedVersion\":2,\"reason\":\"a reason\",\"items\":[null]}",
            "documents-complete|{\"expectedVersion\":0}",
            "documents-complete|{}",
            "status-updates|{\"expectedVersion\":2,\"reason\":\"no\"}",
            "reserve|{\"expectedVersion\":2,\"amount\":\"5000\",\"reason\":\"a reason\"}",
            "reserve|{\"expectedVersion\":2,\"amount\":\"-5.00\",\"reason\":\"a reason\"}",
            "reserve|{\"expectedVersion\":2,\"amount\":\"1e3\",\"reason\":\"a reason\"}",
            "reserve|{\"expectedVersion\":2,\"amount\":\"1234567890123456.00\",\"reason\":\"a reason\"}",
            "offers|{\"expectedVersion\":2,\"amount\":\"5.001\",\"reason\":\"a reason\"}",
            "assessment|{\"expectedVersion\":2,\"amount\":\"5.00\"}"})
    void malformedOfficerCommandsAreRefused(String pathAndBody) throws Exception {
        UUID id = underReview();
        String[] p = pathAndBody.split("\\|");
        assertThat(post("/api/claims/" + id + "/" + p[0], token("omar"), null, p[1]).statusCode()).isEqualTo(400);
        assertThat(version(id)).isEqualTo(2);
    }

    @Test
    void malformedClaimantCommandsAreRefused() throws Exception {
        UUID id = inState(OFFERED);
        assertThat(act("aina", id, "offer-decision").statusCode()).as("accepted is missing").isEqualTo(400);
        assertThat(act("aina", id, "info-responses", "\"answers\":[]").statusCode()).isEqualTo(400);
        assertThat(act("aina", id, "withdrawal").statusCode()).isEqualTo(400);
        assertThat(status(id)).isEqualTo("OFFERED");
    }

    @Test
    void aPartialAnswerKeepsTheStateAndTheLastOneRestartsTheStageClock() throws Exception {
        UUID id = underReview();
        JsonNode asked = ok(act("omar", id, "info-requests", REASON, ITEMS));
        assertThat(asked.get("infoItems").size()).isEqualTo(2);
        assertThat(asked.at("/infoItems/0/label").asString()).isEqualTo("Photos");
        assertThat(asked.at("/infoItems/0/whyNeeded").asString()).isEqualTo("To see the damage");
        UUID[] items = items(id);

        JsonNode partial = ok(act("aina", id, "info-responses", answers(items[0])));
        assertThat(partial.get("status").asString()).isEqualTo("INFO_REQUESTED");
        assertThat(partial.at("/infoItems/0/answer").asString()).isEqualTo("Attached");
        assertThat(partial.at("/infoItems/1/answer").isNull()).isTrue();
        assertThat(partial.at("/clocks/stageRestarts").asInt()).isZero();

        refused(act("aina", id, "info-responses", answers(items[0])), 422, "ITEM_NOT_WAITING");
        refused(act("aina", id, "info-responses", answers(items[1], items[1])), 422, "ITEM_NOT_WAITING");
        refused(act("aina", id, "info-responses", answers(UUID.randomUUID())), 422, "ITEM_NOT_WAITING");

        clock.set("2026-12-08T02:00:00Z");
        JsonNode done = ok(act("aina", id, "info-responses", answers(items[1])));
        assertThat(done.get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(done.at("/clocks/notifiedAt").asString()).isEqualTo(START);
        assertThat(done.at("/clocks/stageStartedAt").asString()).isEqualTo("2026-12-08T02:00:01Z");
        assertThat(done.at("/clocks/stageRestarts").asInt()).isEqualTo(1);
        assertThat(done.at("/clocks/lastRestartReason").asString()).isEqualTo("All requested information arrived");
        assertThat(outcomes(id, "ASSESS")).containsExactly("OPEN");
        assertThat(outcomes(id, "STATUS_UPDATE")).containsExactly("OPEN");
    }

    @Test
    void anotherClaimsItemCannotBeAnswered() throws Exception {
        UUID mine = inState(INFO_REQUESTED);
        UUID other = inState(INFO_REQUESTED);
        refused(act("aina", mine, "info-responses", answers(items(other)[0])), 422, "ITEM_NOT_WAITING");
    }

    @Test
    void assessmentNeedsCompleteDocumentsAndAnOfferNeedsACurrentAssessment() throws Exception {
        UUID id = underReview();
        refused(act("omar", id, "assessment", amount("4200.00"), REASON), 422, "DOCUMENTS_NOT_COMPLETE");
        ok(act("omar", id, "documents-complete"));
        refused(act("omar", id, "offers", amount("4200.00"), REASON), 422, "ASSESSMENT_REQUIRED");
        ok(act("omar", id, "assessment", amount("4200.00"), REASON));

        ok(act("omar", id, "info-requests", REASON, ITEMS));
        ok(act("aina", id, "info-responses", answers(items(id))));
        refused(act("omar", id, "offers", amount("4200.00"), REASON), 422, "ASSESSMENT_REQUIRED");
        ok(act("omar", id, "assessment", amount("4300.00"), REASON));
        ok(act("omar", id, "offers", amount("4300.00"), REASON));
    }

    @Test
    void anOfferMayReachButNotPassTheReserveAndThePolicyLimit() throws Exception {
        UUID id = assessed();
        refused(act("omar", id, "offers", amount("0.00"), REASON), 422, "OFFER_NOT_POSITIVE");
        refused(act("omar", id, "offers", amount("5000.01"), REASON), 422, "OFFER_ABOVE_RESERVE");
        ok(act("omar", id, "offers", amount("5000.00"), REASON));

        UUID large = assessedWithReserve("90000.00");
        refused(act("omar", large, "offers", amount("80000.01"), REASON), 422, "OFFER_ABOVE_POLICY_LIMIT");
        ok(act("omar", large, "offers", amount("80000.00"), REASON));
        assertThat(rows("offer_entry", large)).as("refused offers leave no trace").isEqualTo(1);
    }

    @Test
    void decliningNeedsAReasonAndClearsTheOffer() throws Exception {
        UUID id = inState(OFFERED);
        refused(act("aina", id, "offer-decision", "\"accepted\":false"), 422, "REASON_REQUIRED");
        refused(act("aina", id, "offer-decision", "\"accepted\":false", "\"reason\":\"  \""), 422, "REASON_REQUIRED");
        JsonNode after = ok(act("aina", id, "offer-decision", "\"accepted\":false", REASON));
        assertThat(after.get("status").asString()).isEqualTo("UNDER_REVIEW");
        assertThat(after.get("offer").isNull()).isTrue();
        assertThat(outcomes(id, "DECIDE")).containsExactly("KEPT", "OPEN");
    }

    @Test
    void theReserveCannotGoBelowAnOfferInPlay() throws Exception {
        UUID id = inState(OFFERED);
        refused(act("omar", id, "reserve", amount("4199.99"), REASON), 422, "RESERVE_BELOW_OFFER");
        JsonNode after = ok(act("omar", id, "reserve", amount("4200.00"), REASON));
        assertThat(after.at("/reserve/amount").asString()).isEqualTo("4200.00");
        assertThat(jdbc.sql("select amount from reserve_entry where claim_id = ? order by created_at").param(id).query(String.class).list())
                .containsExactly("5000.00", "4200.00");
    }

    @Test
    void theClaimantNeverSeesTheReserve() throws Exception {
        UUID id = inState(OFFERED);
        assertThat(read(get("/api/claims/" + id, token("aina"))).get("reserve").isNull()).isTrue();
        assertThat(ok(act("aina", id, "offer-decision", "\"accepted\":true")).get("reserve").isNull()).isTrue();
    }

    @Test
    void theAcceptedAmountIsTheOfferedAmount() throws Exception {
        UUID id = inState(ACCEPTED);
        assertThat(jdbc.sql("select accepted_amount from claim where id = ?").param(id).query(BigDecimal.class).single())
                .isEqualByComparingTo("4200.00");
    }
}
