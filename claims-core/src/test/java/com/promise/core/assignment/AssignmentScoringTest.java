package com.promise.core.assignment;

import static com.promise.core.assignment.AssignmentScoring.choose;
import static com.promise.core.assignment.AssignmentScoring.whyNotQualified;
import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.claims.ClaimStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AssignmentScoringTest {

    private final ClaimToAssign claim = new ClaimToAssign(UUID.randomUUID(), 1, ClaimStatus.REPORTED, null, "MY", "MOTOR",
            "MYR", new BigDecimal("5000.00"));

    @Test
    void anOpenClaimCountsOneAComplexClaimTwoAndEachUrgentPromiseOneMore() {
        assertThat(officer("a", 0, 0, 0).score()).isZero();
        assertThat(officer("a", 3, 0, 0).score()).isEqualTo(3);
        assertThat(officer("a", 3, 2, 0).score()).isEqualTo(5);
        assertThat(officer("a", 3, 2, 4).score()).isEqualTo(9);
    }

    @Test
    void theLowestWeightedWorkloadWinsEvenWithMoreClaims() {
        var fewButHeavy = officer("a", 2, 2, 1);
        var moreButLight = officer("b", 4, 0, 0);
        assertThat(chosen(fewButHeavy, moreButLight)).isEqualTo("b");
    }

    @Test
    void urgentPromisesAloneCanDecideIt() {
        assertThat(chosen(officer("a", 1, 0, 1), officer("b", 1, 0, 0))).isEqualTo("b");
    }

    @Test
    void aTieGoesToFewestOpenClaimsThenToUsername() {
        assertThat(chosen(officer("a", 2, 0, 0), officer("b", 1, 1, 0))).isEqualTo("b");
        assertThat(chosen(officer("b", 1, 0, 0), officer("a", 1, 0, 0))).isEqualTo("a");
    }

    @Test
    void marketLineAndAuthorityAreRequiredHoweverFreeTheOfficerIs() {
        var busy = officer("busy", 9, 9, 9);
        assertThat(chosen(free("SG", Set.of("MOTOR"), "9000.00"), busy)).isEqualTo("busy");
        assertThat(chosen(free("MY", Set.of("PROPERTY"), "9000.00"), busy)).isEqualTo("busy");
        assertThat(chosen(free("MY", Set.of("MOTOR"), "4999.99"), busy)).isEqualTo("busy");
    }

    @Test
    void authorityExactlyAtTheReserveIsEnoughAndOneCentBelowIsNot() {
        assertThat(whyNotQualified(claim, free("MY", Set.of("MOTOR"), "5000.00"))).isEmpty();
        assertThat(whyNotQualified(claim, free("MY", Set.of("MOTOR"), "4999.99"))).hasValueSatisfying(why ->
                assertThat(why).contains("4999.99 MYR", "5000.00 MYR"));
    }

    @Test
    void nobodyQualifiedMeansNoChoice() {
        assertThat(choose(claim, List.of())).isEmpty();
        assertThat(choose(claim, List.of(free("SG", Set.of("MOTOR"), "9000.00")))).isEmpty();
    }

    @Test
    void theReasonsArePlainSentences() {
        var choice = choose(claim, List.of(officer("a", 1, 1, 2), officer("b", 9, 0, 0))).orElseThrow();
        assertThat(choice.score()).isEqualTo(4);
        assertThat(choice.reasons()).containsExactly(
                "Handles motor claims in MY",
                "Authority of 9000.00 MYR covers the reserve of 5000.00 MYR",
                "Workload score 4: 1 open claim, 1 of them above 10000.00, 2 promises overdue or due within 2 days",
                "Lowest workload score of 2 qualified officers");
    }

    @Test
    void theReasonsSayHowATieWasBrokenAndWhenThereWasNoContest() {
        assertThat(lastReason(officer("a", 2, 0, 0), officer("b", 1, 1, 0)))
                .isEqualTo("Tied on the lowest workload score of 2 qualified officers; has the fewest open claims");
        assertThat(lastReason(officer("a", 1, 0, 0), officer("b", 1, 0, 0)))
                .isEqualTo("Tied on workload score and open claims; first by username");
        assertThat(lastReason(officer("a", 1, 0, 0))).isEqualTo("The only qualified officer available");
    }

    private String chosen(OfficerWork... officers) {
        UUID id = choose(claim, List.of(officers)).orElseThrow().officerId();
        return List.of(officers).stream().filter(o -> o.id().equals(id)).findFirst().orElseThrow().username();
    }

    private String lastReason(OfficerWork... officers) {
        return choose(claim, List.of(officers)).orElseThrow().reasons().getLast();
    }

    private static OfficerWork officer(String name, int open, int complex, int urgent) {
        return new OfficerWork(UUID.randomUUID(), name, "MY", Set.of("MOTOR"), new BigDecimal("9000.00"), open, complex, urgent);
    }

    private static OfficerWork free(String market, Set<String> lines, String limit) {
        return new OfficerWork(UUID.randomUUID(), "free", market, lines, new BigDecimal(limit), 0, 0, 0);
    }
}
