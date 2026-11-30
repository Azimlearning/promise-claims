package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class WorkloadAndRiskTest extends InsightsTestBase {

    private static final Duration DAY = Duration.ofDays(1);
    private static final UUID OMAR = new UUID(0, 2);
    private static final UUID NURUL = new UUID(0, 3);

    @Test
    void theFirstContractExampleIsUnassignedWorkWithNoPromises() throws Exception {
        send(example("claim-event.json"));
        awaitHandled();
        assertThat(workload("MY")).containsExactly("null open=1 overdue=0 missed=0 restarts=0");
        assertThat(report("promises-at-risk?withinDays=60", "MY").get("rows")).isEmpty();
    }

    @Test
    void theSecondContractExampleIsOverdueOnlyAfterItsDueTime() throws Exception {
        send(example("claim-event-with-promises.json"));
        awaitHandled();
        Instant due = Instant.parse("2026-12-10T15:59:59Z");

        clock.now = due.minusSeconds(1);
        assertThat(workload("MY")).containsExactly(OMAR + " open=1 overdue=0 missed=0 restarts=1");
        assertThat(report("promises-at-risk?withinDays=0", "MY").get("rows")).as("not due yet").isEmpty();

        clock.now = due;
        assertThat(workload("MY")).containsExactly(OMAR + " open=1 overdue=0 missed=0 restarts=1");
        assertThat(risk("promises-at-risk?withinDays=0", "MY")).containsExactly("PAY due");

        clock.now = due.plusSeconds(1);
        assertThat(workload("MY")).containsExactly(OMAR + " open=1 overdue=1 missed=0 restarts=1");
        JsonNode row = report("promises-at-risk?withinDays=0", "MY").at("/rows/0");
        assertThat(row.get("claimId").asString()).isEqualTo("0d3f2f53-52f4-4f3b-8f0b-2f7f0c1c9a01");
        assertThat(row.get("claimNumber").asString()).isEqualTo("CLM-MY-000001");
        assertThat(row.get("officerId").asString()).isEqualTo(OMAR.toString());
        assertThat(row.get("type").asString()).isEqualTo("PAY");
        assertThat(row.get("dueAt").asString()).isEqualTo("2026-12-10T15:59:59Z");
        assertThat(row.get("overdue").asBoolean()).isTrue();
    }

    @Test
    void workloadAddsUpPerOfficerAndLeavesOutClosedClaimsAndOtherMarkets() throws Exception {
        Instant past = NOW.minus(DAY);
        ObjectNode one = work(OMAR, "UNDER_REVIEW", "MY", 2);
        promise(one, "ASSESS", "INSURER", past);
        promise(one, "STATUS_UPDATE", "INSURER", past);
        promise(one, "DECIDE", "INSURER", NOW.plus(DAY));
        promise(one, "PROVIDE_INFO", "CLAIMANT", past);
        close(promise(one, "ACKNOWLEDGE", "INSURER", past));
        ObjectNode two = work(OMAR, "ACCEPTED", "MY", 1);
        promise(two, "PAY", "INSURER", past);
        ObjectNode three = work(NURUL, "OFFERED", "MY", 0);
        ObjectNode unassigned = work(null, "REPORTED", "MY", 0);
        promise(unassigned, "ACKNOWLEDGE", "INSURER", past);
        ObjectNode abroad = work(OMAR, "UNDER_REVIEW", "SG", 9);
        promise(abroad, "ASSESS", "INSURER", past);
        for (ObjectNode e : List.of(one, two, three, unassigned, abroad)) {
            send(e);
        }
        for (String closed : List.of("SETTLED", "REJECTED", "WITHDRAWN")) {
            ObjectNode e = work(OMAR, closed, "MY", 5);
            promise(e, "PAY", "INSURER", past);
            send(e);
        }
        awaitHandled();
        assertThat(workload("MY")).containsExactly(
                OMAR + " open=2 overdue=3 missed=0 restarts=3",
                NURUL + " open=1 overdue=0 missed=0 restarts=0",
                "null open=1 overdue=1 missed=0 restarts=0");
        assertThat(workload("SG")).containsExactly(OMAR + " open=1 overdue=1 missed=0 restarts=9");
    }

    /**
     * A missed promise is closed, so it is never overdue or at risk. It still counts against the officer of its claim,
     * even after the claim is closed, so an officer whose claims are all closed keeps a row while anything was missed.
     */
    @Test
    void missedInsurerPromisesCountOnOpenAndClosedClaimsButAreNeverOverdueOrAtRisk() throws Exception {
        UUID aina = new UUID(0, 4);
        Instant past = NOW.minus(DAY);
        ObjectNode open = work(OMAR, "UNDER_REVIEW", "MY", 1);
        miss(promise(open, "ASSESS", "INSURER", past));
        miss(promise(open, "PROVIDE_INFO", "CLAIMANT", past));
        cancel(promise(open, "STATUS_UPDATE", "INSURER", NOW.plus(DAY)));
        close(promise(open, "ACKNOWLEDGE", "INSURER", past));
        promise(open, "DECIDE", "INSURER", past);
        ObjectNode settled = work(OMAR, "SETTLED", "MY", 4);
        miss(promise(settled, "PAY", "INSURER", past));
        ObjectNode withdrawn = work(NURUL, "WITHDRAWN", "MY", 2);
        miss(promise(withdrawn, "DECIDE", "INSURER", past));
        miss(promise(withdrawn, "STATUS_UPDATE", "INSURER", past));
        ObjectNode keptOnly = work(aina, "REJECTED", "MY", 0);
        close(promise(keptOnly, "DECIDE", "INSURER", past));
        ObjectNode claimantOnly = work(aina, "SETTLED", "MY", 0);
        miss(promise(claimantOnly, "PROVIDE_INFO", "CLAIMANT", past));
        ObjectNode abroad = work(OMAR, "SETTLED", "SG", 0);
        miss(promise(abroad, "PAY", "INSURER", past));
        for (ObjectNode e : List.of(open, settled, withdrawn, keptOnly, claimantOnly, abroad)) {
            send(e);
        }
        awaitHandled();
        assertThat(workload("MY")).containsExactly(
                OMAR + " open=1 overdue=1 missed=2 restarts=1",
                NURUL + " open=0 overdue=0 missed=2 restarts=0");
        assertThat(workload("SG")).containsExactly(OMAR + " open=0 overdue=0 missed=1 restarts=0");
        assertThat(risk("promises-at-risk?withinDays=60", "MY")).containsExactly("DECIDE overdue");
    }

    @Test
    void riskIsEarliestFirstForOpenInsurerPromisesOfOpenClaimsInThisMarket() throws Exception {
        ObjectNode one = work(OMAR, "UNDER_REVIEW", "MY", 0);
        promise(one, "DECIDE", "INSURER", NOW.plus(DAY));
        promise(one, "ASSESS", "INSURER", NOW.minus(DAY.multipliedBy(30)));
        promise(one, "PROVIDE_INFO", "CLAIMANT", NOW);
        close(promise(one, "CHASE_INFO", "INSURER", NOW));
        ObjectNode two = work(null, "REPORTED", "MY", 0);
        promise(two, "ACKNOWLEDGE", "INSURER", NOW.minusSeconds(1));
        ObjectNode closed = work(OMAR, "WITHDRAWN", "MY", 0);
        promise(closed, "STATUS_UPDATE", "INSURER", NOW);
        ObjectNode abroad = work(OMAR, "UNDER_REVIEW", "SG", 0);
        promise(abroad, "PAY", "INSURER", NOW);
        for (ObjectNode e : List.of(one, two, closed, abroad)) {
            send(e);
        }
        awaitHandled();
        assertThat(risk("promises-at-risk", "MY")).containsExactly("ASSESS overdue", "ACKNOWLEDGE overdue", "DECIDE due");
        assertThat(report("promises-at-risk", "MY").at("/rows/1/officerId").isNull()).isTrue();
        assertThat(risk("promises-at-risk", "SG")).containsExactly("PAY due");
    }

    @Test
    void withinDaysIncludesItsLastInstantAndDefaultsToThree() throws Exception {
        ObjectNode e = work(OMAR, "UNDER_REVIEW", "MY", 0);
        promise(e, "ACKNOWLEDGE", "INSURER", NOW.minusSeconds(1));
        promise(e, "ASSESS", "INSURER", NOW);
        promise(e, "DECIDE", "INSURER", NOW.plusSeconds(1));
        promise(e, "PAY", "INSURER", NOW.plus(DAY.multipliedBy(3)));
        promise(e, "STATUS_UPDATE", "INSURER", NOW.plus(DAY.multipliedBy(60)));
        promise(e, "CHASE_INFO", "INSURER", NOW.plus(DAY.multipliedBy(60)).plusSeconds(1));
        send(e);
        awaitHandled();
        assertThat(risk("promises-at-risk?withinDays=0", "MY")).containsExactly("ACKNOWLEDGE overdue", "ASSESS due");
        assertThat(risk("promises-at-risk", "MY")).containsExactly("ACKNOWLEDGE overdue", "ASSESS due", "DECIDE due", "PAY due");
        assertThat(risk("promises-at-risk?withinDays=60", "MY")).hasSize(5).doesNotContain("CHASE_INFO due");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "61", "abc", "1.5", "99999999999"})
    void withinDaysOutsideTheContractIsRefused(String days) throws Exception {
        assertThat(get("promises-at-risk?withinDays=" + days, token("MANAGER", "MY")).statusCode()).isEqualTo(400);
        assertThat(get("promises-at-risk?withinDays=" + days, token("OFFICER", "MY")).statusCode()).as("role first").isEqualTo(403);
    }

    private ObjectNode work(UUID officer, String status, String market, int restarts) throws Exception {
        ObjectNode e = event(UUID.randomUUID(), 1, "10.00", market, "MYR", status);
        claim(e).put("officerId", officer == null ? null : officer.toString()).put("stageRestarts", restarts);
        return e;
    }

    private List<String> workload(String market) throws Exception {
        return StreamSupport.stream(report("workload", market).get("rows").spliterator(), false)
                .map(r -> (r.get("officerId").isNull() ? "null" : r.get("officerId").asString()) + " open=" + r.get("openClaims").asInt()
                        + " overdue=" + r.get("overduePromises").asInt() + " missed=" + r.get("missedPromises").asInt()
                        + " restarts=" + r.get("stageRestarts").asInt()).toList();
    }

    private List<String> risk(String path, String market) throws Exception {
        return StreamSupport.stream(report(path, market).get("rows").spliterator(), false)
                .map(r -> r.get("type").asString() + (r.get("overdue").asBoolean() ? " overdue" : " due")).toList();
    }
}
