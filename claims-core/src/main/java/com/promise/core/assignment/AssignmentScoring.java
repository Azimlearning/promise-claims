package com.promise.core.assignment;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Chooses an officer and says why. No database and no clock: the same input always gives the same answer. */
final class AssignmentScoring {

    /** Above this, in the claim's own currency, a claim is complex. Demonstration value. */
    static final BigDecimal COMPLEX_ABOVE = new BigDecimal("10000.00");
    /** A promise due within this time counts as urgent. */
    static final Duration URGENT_WITHIN = Duration.ofDays(2);

    record Choice(UUID officerId, int score, List<String> reasons) {
    }

    private static final Comparator<OfficerWork> LEAST_LOADED_FIRST = Comparator.comparingInt(OfficerWork::score)
            .thenComparingInt(OfficerWork::openClaims).thenComparing(OfficerWork::username);

    private AssignmentScoring() {
    }

    /** Empty means the officer qualifies. */
    static Optional<String> whyNotQualified(ClaimToAssign claim, OfficerWork officer) {
        if (!officer.market().equals(claim.market())) {
            return Optional.of("The officer works in another market");
        }
        if (!officer.lines().contains(claim.line())) {
            return Optional.of("The officer does not handle " + claim.line().toLowerCase(Locale.ROOT) + " claims");
        }
        if (officer.authorityLimit().compareTo(claim.reserveAmount()) < 0) {
            return Optional.of("Authority of " + money(officer.authorityLimit(), claim) + " does not cover the reserve of "
                    + money(claim.reserveAmount(), claim));
        }
        return Optional.empty();
    }

    static Optional<Choice> choose(ClaimToAssign claim, List<OfficerWork> officers) {
        List<OfficerWork> ranked = officers.stream().filter(o -> whyNotQualified(claim, o).isEmpty())
                .sorted(LEAST_LOADED_FIRST).toList();
        if (ranked.isEmpty()) {
            return Optional.empty();
        }
        OfficerWork best = ranked.getFirst();
        List<String> reasons = new ArrayList<>(whyQualified(claim, best));
        reasons.add(workload(best));
        reasons.add(whyFirst(ranked));
        return Optional.of(new Choice(best.id(), best.score(), reasons));
    }

    static List<String> whyQualified(ClaimToAssign claim, OfficerWork officer) {
        return List.of("Handles " + claim.line().toLowerCase(Locale.ROOT) + " claims in " + claim.market(),
                "Authority of " + money(officer.authorityLimit(), claim) + " covers the reserve of "
                        + money(claim.reserveAmount(), claim));
    }

    private static String workload(OfficerWork o) {
        return "Workload score %d: %s, %d of them above %s, %s overdue or due within %d days".formatted(o.score(),
                count(o.openClaims(), "open claim"), o.complexClaims(), COMPLEX_ABOVE, count(o.urgentPromises(), "promise"),
                URGENT_WITHIN.toDays());
    }

    private static String whyFirst(List<OfficerWork> ranked) {
        if (ranked.size() == 1) {
            return "The only qualified officer available";
        }
        OfficerWork best = ranked.get(0);
        OfficerWork next = ranked.get(1);
        if (best.score() < next.score()) {
            return "Lowest workload score of " + ranked.size() + " qualified officers";
        }
        if (best.openClaims() < next.openClaims()) {
            return "Tied on the lowest workload score of " + ranked.size() + " qualified officers; has the fewest open claims";
        }
        return "Tied on workload score and open claims; first by username";
    }

    private static String count(int n, String thing) {
        return n + " " + thing + (n == 1 ? "" : "s");
    }

    private static String money(BigDecimal amount, ClaimToAssign claim) {
        return amount.setScale(2) + " " + claim.currency();
    }
}
