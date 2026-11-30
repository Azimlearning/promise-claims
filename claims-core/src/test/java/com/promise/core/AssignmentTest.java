package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.promise.core.assignment.AssignmentService;
import com.promise.core.assignment.SuggestionExpiry;
import com.promise.core.auth.CurrentUser;
import com.promise.core.auth.Role;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimStatus;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/** Endpoints and rules. Suggestions are started by hand here; AssignmentKafkaTest starts them from events. */
@TestPropertySource(properties = {"promise.outbox.enabled=false", "promise.assignment.enabled=false"})
class AssignmentTest extends AssignmentTestBase {

    @Autowired
    AssignmentService assignment;
    @Autowired
    SuggestionExpiry expiry;
    @Autowired
    ClaimCommands commands;
    @Autowired
    TransactionTemplate tx;
    @Autowired
    KafkaListenerEndpointRegistry listeners;

    @BeforeEach
    void clearTheBoard() {
        jdbc.sql("delete from assignment_suggestion").update();
        // Promises are history and may only be closed (V10), so earlier tests' promises are cancelled, not deleted.
        jdbc.sql("update promise set outcome = 'CANCELLED', closed_at = now() where outcome = 'OPEN'").update();
        jdbc.sql("update claim set status = 'WITHDRAWN', officer_id = null").update();
        nobodyHasAProfile();
        profile(omar, "10000.00", "MOTOR", "PROPERTY");
        profile(mia, "5000.00", "MOTOR");
    }

    @Test
    void theSwitchStopsTheListenerAndTheEndpointsStillWork() throws Exception {
        assertThat(listeners.getListenerContainers()).hasSize(1).noneMatch(c -> c.isRunning());
        assertThat(accept(waitingClaim(), login("omar"), 1).statusCode()).isEqualTo(200);
    }

    @Nested
    class Suggesting {

        @Test
        void aWaitingClaimGetsOneSuggestionAndIsNotChanged() {
            claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            UUID id = waitingClaim();
            assignment.suggestFirst(id);

            assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
            assertThat(claimColumn(id, "version")).isEqualTo("1");
            assertThat(claimColumn(id, "status")).isEqualTo("REPORTED");
            assertThat(claimColumn(id, "officer_id")).isNull();
            assertThat(rowsFor(id, "audit_entry")).isZero();
            assertThat(rowsFor(id, "outbox")).isZero();
        }

        @Test
        void askingAgainChangesNothing() {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            assignment.suggestFirst(id);
            assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
        }

        @Test
        void askingFromManyThreadsAtOnceStillMakesOneSuggestion() throws Exception {
            UUID id = waitingClaim();
            try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
                for (Future<?> f : IntStream.range(0, 6).mapToObj(i -> pool.submit(() -> assignment.suggestFirst(id))).toList()) {
                    f.get();
                }
            }
            assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
        }

        @Test
        void theDatabaseItselfRefusesASecondLiveSuggestion() {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            assertThatThrownBy(() -> jdbc.sql("""
                    insert into assignment_suggestion (id, claim_id, officer_id, score, reasons, outcome, suggested_at, expires_at)
                    values (gen_random_uuid(), ?, ?, 0, '{}', 'SUGGESTED', now(), now() + interval '1 hour')
                    """).params(id, omar).update()).isInstanceOf(DuplicateKeyException.class);
        }

        @Test
        void nobodyQualifiesMeansNothingIsStored() {
            UUID tooLarge = waitingClaim("MY", "MOTOR", "10000.01");
            UUID noStaff = waitingClaim("SG", "MOTOR", "100.00");
            assignment.suggestFirst(tooLarge);
            assignment.suggestFirst(noStaff);
            assertThat(suggestions(tooLarge)).isEmpty();
            assertThat(suggestions(noStaff)).isEmpty();
        }

        @ParameterizedTest
        @CsvSource({"5000.00,mia", "5000.01,omar", "10000.00,omar"})
        void authorityExactlyAtTheReserveIsEnough(String reserve, String expected) {
            UUID id = waitingClaim("MY", "MOTOR", reserve);
            assignment.suggestFirst(id);
            assertThat(suggestions(id)).containsExactly(expected + " SUGGESTED");
        }

        @Test
        void anOfficerFromAnotherMarketOrLineIsNeverSuggested() {
            profile(sam, "90000.00", "MOTOR", "PROPERTY");
            claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            UUID id = waitingClaim("MY", "PROPERTY", "100.00");
            assignment.suggestFirst(id);
            assertThat(suggestions(id)).containsExactly("omar SUGGESTED");
        }

        @Test
        void aManagerIsNeverSuggested() {
            profile(mei, "90000.00", "MOTOR", "PROPERTY");
            UUID id = waitingClaim("MY", "MOTOR", "50000.00");
            assignment.suggestFirst(id);
            assertThat(suggestions(id)).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"UNDER_REVIEW", "WITHDRAWN", "SETTLED", "REJECTED"})
        void aClaimThatIsNoLongerWaitingGetsNoSuggestion(String status) {
            UUID id = claim("MY", "MOTOR", "100.00", status, null);
            assignment.suggestFirst(id);
            assertThat(suggestions(id)).isEmpty();
        }

        @Test
        void anUnknownClaimIsIgnored() {
            assignment.suggestFirst(UUID.randomUUID());
            assertThat(count("assignment_suggestion")).isZero();
        }

        @Test
        void aLateEventDoesNotStartOverAfterADeclineOrAnExpiry() throws Exception {
            profile(omar, "1.00", "MOTOR");
            UUID declined = waitingClaim();
            assignment.suggestFirst(declined);
            assertThat(decline(declined, login("mia"), 1, "On leave").statusCode()).isEqualTo(200);
            assignment.suggestFirst(declined);
            assertThat(suggestions(declined)).containsExactly("mia DECLINED");

            UUID expired = waitingClaim();
            assignment.suggestFirst(expired);
            clock.forward(Duration.ofHours(5));
            assignment.suggestFirst(expired);
            assertThat(suggestions(expired)).as("it stays in the open queue").hasSize(1);
        }
    }

    @Nested
    class Workload {

        @Test
        void aReserveAboveTheLimitIsComplexAndOneAtTheLimitIsNot() {
            claim("MY", "MOTOR", "10000.00", "UNDER_REVIEW", omar);
            assertThat(scoreWhenOnly(omar)).isEqualTo(1);
            claim("MY", "MOTOR", "10000.01", "UNDER_REVIEW", omar);
            assertThat(scoreWhenOnly(omar)).isEqualTo(3);
        }

        @Test
        void closedClaimsDoNotCountAndAcceptedOnesStillDo() {
            for (String closed : List.of("SETTLED", "REJECTED", "WITHDRAWN")) {
                UUID id = claim("MY", "MOTOR", "20000.00", closed, omar);
                insurerOwes(id, "PAY", Duration.ofDays(-1));
            }
            assertThat(scoreWhenOnly(omar)).isZero();
            claim("MY", "MOTOR", "100.00", "ACCEPTED", omar);
            assertThat(scoreWhenOnly(omar)).isEqualTo(1);
        }

        @Test
        void onlyOpenInsurerPromisesThatAreOverdueOrDueWithinTwoDaysCount() {
            UUID id = claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            insurerOwes(id, "ASSESS", Duration.ofDays(-3));
            insurerOwes(id, "DECIDE", Duration.ofDays(2).minusMinutes(1));
            insurerOwes(id, "PAY", Duration.ofDays(2).plusMinutes(1));
            promise(id, "PROVIDE_INFO", "CLAIMANT", Duration.ofDays(-1), "OPEN");
            promise(id, "ACKNOWLEDGE", "INSURER", Duration.ofDays(-1), "KEPT");
            assertThat(scoreWhenOnly(omar)).isEqualTo(3);
        }

        private int scoreWhenOnly(UUID officer) {
            nobodyHasAProfile();
            profile(officer, "99999.00", "MOTOR");
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            return jdbc.sql("select score from assignment_suggestion where claim_id = ?").param(id).query(Integer.class).single();
        }
    }

    @Nested
    class Accepting {

        @Test
        void theSuggestedOfficerAcceptsAndEverythingIsRecordedOnce() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            HttpResponse<String> r = accept(id, login("mia"), 1);

            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            assertThat(read(r).get("status").asString()).isEqualTo("UNDER_REVIEW");
            assertThat(read(r).get("version").asInt()).isEqualTo(2);
            assertThat(read(r).get("officerName").asString()).isEqualTo("mia");
            assertThat(suggestions(id)).containsExactly("mia ACCEPTED");
            assertThat(jdbc.sql("select actor_id from assignment_suggestion where claim_id = ?").param(id).query(UUID.class).single()).isEqualTo(mia);
            assertThat(actions(id)).containsExactly("ASSIGNMENT_ACCEPTED");
            assertThat(rowsFor(id, "outbox")).isEqualTo(1);
        }

        @Test
        void anotherOfficerMayNotTakeASuggestedClaim() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            refused(accept(id, login("omar"), 1), 422, "NOT_SUGGESTED_TO_YOU");
            assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
            assertThat(claimColumn(id, "version")).isEqualTo("1");
        }

        @Test
        void anyQualifiedOfficerMayTakeAClaimWithNoLiveSuggestion() throws Exception {
            UUID id = waitingClaim();
            assertThat(accept(id, login("omar"), 1).statusCode()).isEqualTo(200);
            assertThat(claimColumn(id, "officer_id")).isEqualTo(omar.toString());
        }

        @Test
        void anUnqualifiedOfficerMayNot() throws Exception {
            refused(accept(waitingClaim("MY", "MOTOR", "5000.01"), login("mia"), 1), 422, "NOT_QUALIFIED");
            refused(accept(waitingClaim("MY", "PROPERTY", "100.00"), login("mia"), 1), 422, "NOT_QUALIFIED");
            refused(accept(waitingClaim(), login("noah"), 1), 422, "NOT_QUALIFIED");
            assertThat(accept(waitingClaim("MY", "MOTOR", "5000.00"), login("mia"), 1).statusCode()).isEqualTo(200);
        }

        @Test
        void aSuggestedOfficerWhoNoLongerQualifiesMayNotAccept() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            profile(mia, "4999.99", "MOTOR");
            refused(accept(id, login("mia"), 1), 422, "NOT_QUALIFIED");
        }

        @Test
        void aStaleVersionIsAConflict() throws Exception {
            UUID id = waitingClaim();
            refused(accept(id, login("omar"), 2), 409, "CLAIM_CHANGED");
            assertThat(accept(id, login("omar"), 1).statusCode()).isEqualTo(200);
            refused(accept(id, login("mia"), 1), 409, "CLAIM_CHANGED");
            refused(accept(id, login("mia"), 2), 422, "NOT_WAITING_FOR_AN_OFFICER");
        }

        @Test
        void rolesMarketsAndMalformedRequests() throws Exception {
            UUID id = waitingClaim();
            refused(accept(id, login("sam"), 1), 404, "NOT_FOUND");
            refused(accept(UUID.randomUUID(), login("omar"), 1), 404, "NOT_FOUND");
            assertThat(accept(id, login("mei"), 1).statusCode()).isEqualTo(403);
            assertThat(accept(id, login("aina"), 1).statusCode()).isEqualTo(403);
            assertThat(accept(id, null, 1).statusCode()).isEqualTo(401);
            assertThat(accept(id, login("omar"), 0).statusCode()).isEqualTo(400);
            assertThat(post("/api/claims/" + id + "/assignment/acceptance", login("omar"), null, "{}").statusCode()).isEqualTo(400);
            assertThat(claimColumn(id, "status")).isEqualTo("REPORTED");
        }

        /**
         * The test holds the claim's row until both requests are waiting for it inside the database, so both have
         * read version 1 before either can save. Without that, most rounds would just run one after the other.
         */
        @RepeatedTest(25)
        void twoOfficersAcceptingAtOnce() throws Exception {
            UUID id = waitingClaim();
            List<String> tokens = List.of(login("omar"), login("mia"));
            List<HttpResponse<String>> answers = new ArrayList<>();
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                List<Future<HttpResponse<String>>> sent = new ArrayList<>();
                tx.executeWithoutResult(t -> {
                    jdbc.sql("select id from claim where id = ? for update").param(id).query(UUID.class).single();
                    tokens.forEach(token -> sent.add(pool.submit(() -> accept(id, token, 1))));
                    await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(10)).until(() -> waitingOnLocks() == 2);
                });
                for (Future<HttpResponse<String>> f : sent) {
                    answers.add(f.get());
                }
            }
            assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
            int winner = answers.get(0).statusCode() == 200 ? 0 : 1;
            assertThat(claimColumn(id, "officer_id")).isEqualTo(List.of(omar, mia).get(winner).toString());
            assertThat(claimColumn(id, "version")).isEqualTo("2");
            assertThat(actions(id)).containsExactly("ASSIGNMENT_ACCEPTED");
            assertThat(rowsFor(id, "outbox")).isEqualTo(1);
        }

        /** A suggestion and an acceptance at the same moment must never leave an assigned claim with a live suggestion. */
        @RepeatedTest(10)
        void anAcceptanceRacingTheSuggesterLeavesNothingLive() throws Exception {
            UUID id = waitingClaim();
            String token = login("omar");
            Future<HttpResponse<String>> answer;
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<?> suggesting = pool.submit(() -> assignment.suggestFirst(id));
                answer = pool.submit(() -> accept(id, token, 1));
                suggesting.get();
            }
            if (answer.get().statusCode() == 200) {
                assertThat(suggestions(id)).isEmpty();
            } else {
                refused(answer.get(), 422, "NOT_SUGGESTED_TO_YOU");
                assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
            }
        }

        private int waitingOnLocks() {
            return jdbc.sql("""
                    select count(*) from pg_stat_activity
                    where usename = current_user and wait_event_type = 'Lock' and query like '%from claim%for update%'
                    """).query(Integer.class).single();
        }
    }

    @Nested
    class Declining {

        @Test
        void theNextQualifiedOfficerIsSuggestedAndTheClaimIsNotChanged() throws Exception {
            profile(noah, "9000.00", "MOTOR");
            claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            HttpResponse<String> r = decline(id, login("mia"), 1, "Conflict of interest");

            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            assertThat(read(r).get("version").asInt()).isEqualTo(1);
            assertThat(suggestions(id)).containsExactly("mia DECLINED", "noah SUGGESTED");
            assertThat(jdbc.sql("select reason from assignment_suggestion where claim_id = ? and outcome = 'DECLINED'").param(id)
                    .query(String.class).single()).isEqualTo("Conflict of interest");
            assertThat(rowsFor(id, "outbox")).isZero();

            assertThat(decline(id, login("noah"), 1, "Too busy").statusCode()).isEqualTo(200);
            assertThat(decline(id, login("omar"), 1, "Too busy").statusCode()).isEqualTo(200);
            assertThat(suggestions(id)).containsExactly("mia DECLINED", "noah DECLINED", "omar DECLINED");
            assertThat(accept(id, login("noah"), 1).statusCode()).as("back in the open queue").isEqualTo(200);
        }

        @Test
        void aRepeatedDeclineIsRefusedAndAddsNothing() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            String mia = login("mia");
            assertThat(decline(id, mia, 1, "On leave").statusCode()).isEqualTo(200);
            refused(decline(id, mia, 1, "On leave"), 422, "NOT_SUGGESTED_TO_YOU");
            assertThat(suggestions(id)).containsExactly("mia DECLINED", "omar SUGGESTED");
        }

        @Test
        void twoDeclinesAtOnceCountOnce() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            String mia = login("mia");
            List<Integer> codes = new ArrayList<>();
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                for (Future<HttpResponse<String>> f : IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> decline(id, mia, 1, "On leave"))).toList()) {
                    codes.add(f.get().statusCode());
                }
            }
            assertThat(codes).containsExactlyInAnyOrder(200, 422);
            assertThat(suggestions(id)).containsExactly("mia DECLINED", "omar SUGGESTED");
        }

        @Test
        void onlyTheSuggestedOfficerMayDecline() throws Exception {
            UUID id = waitingClaim();
            refused(decline(id, login("mia"), 1, "On leave"), 422, "NOT_SUGGESTED_TO_YOU");
            assignment.suggestFirst(id);
            refused(decline(id, login("omar"), 1, "On leave"), 422, "NOT_SUGGESTED_TO_YOU");
            refused(decline(id, login("sam"), 1, "On leave"), 404, "NOT_FOUND");
            assertThat(decline(id, login("mei"), 1, "On leave").statusCode()).isEqualTo(403);
            assertThat(decline(id, login("mia"), 1, "").statusCode()).isEqualTo(400);
            assertThat(decline(id, login("mia"), 1, "    ").statusCode()).isEqualTo(400);
            assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
        }

        @Test
        void theVersionIsCheckedThoughItDoesNotChange() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            refused(decline(id, login("mia"), 2, "On leave"), 409, "CLAIM_CHANGED");
            assertThat(accept(id, login("mia"), 1).statusCode()).isEqualTo(200);
            refused(decline(id, login("mia"), 1, "On leave"), 409, "CLAIM_CHANGED");
            refused(decline(id, login("mia"), 2, "On leave"), 422, "NOT_WAITING_FOR_AN_OFFICER");
        }
    }

    @Nested
    class Expiring {

        @Test
        void afterTheLimitTheClaimIsOpenToAnyQualifiedOfficer() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            clock.forward(Duration.ofHours(4).minusMinutes(1));
            assertThat(expiry.expireOverdue()).isZero();
            refused(accept(id, login("omar"), 1), 422, "NOT_SUGGESTED_TO_YOU");

            clock.forward(Duration.ofMinutes(1));
            assertThat(expiry.expireOverdue()).isEqualTo(1);
            assertThat(suggestions(id)).containsExactly("mia EXPIRED");
            assertThat(claimColumn(id, "version")).isEqualTo("1");
            assertThat(accept(id, login("omar"), 1).statusCode()).isEqualTo(200);
        }

        @Test
        void aSuggestionPastItsTimeIsNotLiveEvenBeforeItIsMarked() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            clock.forward(Duration.ofHours(5));
            refused(decline(id, login("mia"), 1, "On leave"), 422, "NOT_SUGGESTED_TO_YOU");
            assertThat(accept(id, login("omar"), 1).statusCode()).isEqualTo(200);
            assertThat(suggestions(id)).as("omar was never suggested, so nothing was accepted").containsExactly("mia EXPIRED");
        }

        @Test
        void aWithdrawnClaimEndsItsSuggestion() {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            commands.execute(id, new CurrentUser(aina, Role.CLAIMANT, null), 1, "CLAIM_WITHDRAWN", "Changed my mind",
                    c -> c.withStatus(ClaimStatus.WITHDRAWN));
            assertThat(suggestions(id)).containsExactly("mia EXPIRED");
        }
    }

    @Nested
    class Reassigning {

        @Test
        void aReportedClaimMovesToReviewAndTheLiveSuggestionIsOverridden() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            HttpResponse<String> r = reassign(id, login("mei"), 1, omar, "Knows this customer");

            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            assertThat(read(r).get("status").asString()).isEqualTo("UNDER_REVIEW");
            assertThat(read(r).get("officerName").asString()).isEqualTo("omar");
            assertThat(suggestions(id)).containsExactly("mia OVERRIDDEN");
            assertThat(jdbc.sql("select actor_id::text || ' ' || reason from assignment_suggestion where claim_id = ?").param(id)
                    .query(String.class).single()).isEqualTo(mei + " Knows this customer");
            assertThat(actions(id)).containsExactly("REASSIGNED");
            assertThat(jdbc.sql("select reason from audit_entry where claim_id = ?").param(id).query(String.class).single())
                    .isEqualTo("Knows this customer");
        }

        @Test
        void aSuggestionOverriddenInFavourOfTheSameOfficerIsStillAnOverride() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            assertThat(reassign(id, login("mei"), 1, mia, "Cannot wait").statusCode()).isEqualTo(200);
            assertThat(suggestions(id)).containsExactly("mia OVERRIDDEN");
        }

        @ParameterizedTest
        @ValueSource(strings = {"UNDER_REVIEW", "INFO_REQUESTED", "PENDING_APPROVAL", "OFFERED", "ACCEPTED"})
        void otherOpenStatesStayAsTheyAre(String status) throws Exception {
            UUID id = claim("MY", "MOTOR", "100.00", status, omar);
            HttpResponse<String> r = reassign(id, login("mei"), 1, mia, "Omar is on leave");
            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            assertThat(claimColumn(id, "status")).isEqualTo(status);
            assertThat(claimColumn(id, "officer_id")).isEqualTo(mia.toString());
            assertThat(claimColumn(id, "version")).isEqualTo("2");
        }

        @ParameterizedTest
        @ValueSource(strings = {"SETTLED", "REJECTED", "WITHDRAWN"})
        void aClosedClaimCannotBeReassigned(String status) throws Exception {
            refused(reassign(claim("MY", "MOTOR", "100.00", status, omar), login("mei"), 1, mia, "Omar is on leave"), 422, "CLAIM_CLOSED");
        }

        @Test
        void theNewOfficerMustQualify() throws Exception {
            profile(sam, "90000.00", "MOTOR");
            profile(mei, "90000.00", "MOTOR");
            String manager = login("mei");
            UUID id = claim("MY", "MOTOR", "5000.01", "UNDER_REVIEW", omar);
            refused(reassign(id, manager, 1, mia, "Omar is on leave"), 422, "NOT_QUALIFIED");
            refused(reassign(id, manager, 1, sam, "Omar is on leave"), 422, "NOT_QUALIFIED");
            refused(reassign(id, manager, 1, mei, "Omar is on leave"), 422, "NOT_QUALIFIED");
            refused(reassign(id, manager, 1, aina, "Omar is on leave"), 422, "NOT_QUALIFIED");
            refused(reassign(id, manager, 1, UUID.randomUUID(), "Omar is on leave"), 422, "NOT_QUALIFIED");
            refused(reassign(id, manager, 1, omar, "No change at all"), 422, "ALREADY_ASSIGNED");
            profile(mia, "5000.01", "MOTOR");
            assertThat(reassign(id, manager, 1, mia, "Omar is on leave").statusCode()).isEqualTo(200);
        }

        @Test
        void rolesMarketsVersionsAndReasons() throws Exception {
            UUID id = claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            assertThat(reassign(id, login("omar"), 1, mia, "Too busy").statusCode()).isEqualTo(403);
            refused(reassign(id, login("sgmanager"), 1, mia, "Too busy"), 404, "NOT_FOUND");
            refused(reassign(id, login("mei"), 7, mia, "Too busy"), 409, "CLAIM_CHANGED");
            assertThat(reassign(id, login("mei"), 1, mia, "x").statusCode()).isEqualTo(400);
            assertThat(claimColumn(id, "officer_id")).isEqualTo(omar.toString());
        }
    }

    @Nested
    class Queue {

        @Test
        void showsSuggestedOpenAndMineInOrderOfTheNextInsurerPromise() throws Exception {
            UUID mine = claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", mia);
            insurerOwes(mine, "ASSESS", Duration.ofDays(5));
            insurerOwes(mine, "STATUS_UPDATE", Duration.ofDays(3));
            promise(mine, "PROVIDE_INFO", "CLAIMANT", Duration.ofDays(-9), "OPEN");
            promise(mine, "ACKNOWLEDGE", "INSURER", Duration.ofDays(-9), "KEPT");
            UUID open = waitingClaim("MY", "MOTOR", "200.00");
            insurerOwes(open, "ACKNOWLEDGE", Duration.ofDays(-1));
            UUID noPromise = waitingClaim("MY", "MOTOR", "200.00");
            profile(omar, "1.00", "MOTOR");
            UUID suggested = waitingClaim();
            insurerOwes(suggested, "ACKNOWLEDGE", Duration.ofDays(2));
            assignment.suggestFirst(suggested);

            JsonNode queue = queue("mia");
            assertThat(ids(queue)).containsExactly(open.toString(), suggested.toString(), mine.toString(), noPromise.toString());
            assertThat(kinds(queue)).containsExactly("OPEN", "SUGGESTED", "MINE", "OPEN");
            assertThat(queue.at("/0/nextPromise/overdue").asBoolean()).isTrue();
            assertThat(queue.at("/2/nextPromise/type").asString()).isEqualTo("STATUS_UPDATE");
            assertThat(queue.at("/2/nextPromise/ruleSource").asString()).isEqualTo("Test rule");
            assertThat(queue.at("/3/nextPromise").isNull()).isTrue();
            assertThat(queue.at("/1/reasons").toString()).contains("The only qualified officer available");
            assertThat(queue.at("/0/reasons/1").asString()).isEqualTo("Authority of 5000.00 MYR covers the reserve of 200.00 MYR");
            assertThat(queue.at("/2/reasons/0").asString()).isEqualTo("You are handling this claim");
            assertThat(queue.at("/1/version").asInt()).isEqualTo(1);
            assertThat(queue.at("/1/line").asString()).isEqualTo("MOTOR");
        }

        @Test
        void hidesWhatTheOfficerMayNotTake() throws Exception {
            UUID suggestedToMia = waitingClaim();
            assignment.suggestFirst(suggestedToMia);
            waitingClaim("SG", "MOTOR", "100.00");
            UUID property = waitingClaim("MY", "PROPERTY", "100.00");
            UUID tooLarge = waitingClaim("MY", "MOTOR", "5000.01");
            UUID atLimit = waitingClaim("MY", "MOTOR", "5000.00");
            claim("MY", "MOTOR", "100.00", "UNDER_REVIEW", omar);
            claim("MY", "MOTOR", "100.00", "REJECTED", mia);

            assertThat(ids(queue("mia"))).containsExactlyInAnyOrder(suggestedToMia.toString(), atLimit.toString());
            assertThat(ids(queue("omar"))).contains(property.toString(), tooLarge.toString(), atLimit.toString())
                    .doesNotContain(suggestedToMia.toString());
            assertThat(ids(queue("noah"))).as("no profile, so nothing to take").isEmpty();
            assertThat(ids(queue("sam"))).isEmpty();
        }

        @Test
        void anExpiredSuggestionBecomesOpenForEveryoneAtOnce() throws Exception {
            UUID id = waitingClaim();
            assignment.suggestFirst(id);
            clock.forward(Duration.ofHours(4));
            assertThat(kinds(queue("omar"))).containsExactly("OPEN");
            assertThat(kinds(queue("mia"))).containsExactly("OPEN");
            assertThat(ids(queue("omar"))).containsExactly(id.toString());
        }

        @Test
        void onlyOfficersHaveAQueue() throws Exception {
            assertThat(get("/api/queue", login("mei")).statusCode()).isEqualTo(403);
            assertThat(get("/api/queue", login("aina")).statusCode()).isEqualTo(403);
            assertThat(get("/api/queue", null).statusCode()).isEqualTo(401);
        }

        private JsonNode queue(String name) throws Exception {
            HttpResponse<String> r = get("/api/queue", login(name));
            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            return read(r);
        }

        private List<String> ids(JsonNode queue) {
            return queue.valueStream().map(i -> i.get("claimId").asString()).toList();
        }

        private List<String> kinds(JsonNode queue) {
            return queue.valueStream().map(i -> i.get("kind").asString()).toList();
        }
    }

    private void refused(HttpResponse<String> r, int status, String code) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(status);
        assertThat(read(r).get("code").asString()).isEqualTo(code);
    }

    private List<String> actions(UUID claim) {
        return jdbc.sql("select action from audit_entry where claim_id = ? order by claim_version").param(claim).query(String.class).list();
    }
}
