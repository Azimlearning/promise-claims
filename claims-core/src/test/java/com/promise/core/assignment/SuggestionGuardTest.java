package com.promise.core.assignment;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.IsolatedCore;
import com.promise.core.assignment.AssignmentScoring.Choice;
import com.promise.core.assignment.Suggestion.Outcome;
import com.promise.core.claims.ReportClaimService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

/**
 * Inbox 15: AssignmentRepository.end changes only a suggestion still waiting for an answer.
 * The claim's row lock normally makes this check unreachable, so it is called directly here.
 */
@SpringBootTest
@TestPropertySource(properties = {"promise.outbox.enabled=false", "promise.assignment.enabled=false"})
class SuggestionGuardTest {

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry registry) throws Exception {
        IsolatedCore.isolate(registry);
    }

    @Autowired
    AssignmentRepository suggestions;
    @Autowired
    ReportClaimService reports;
    @Autowired
    JdbcClient jdbc;

    @Test
    void anEndedSuggestionCannotBeEndedAgain() {
        UUID claim = IsolatedCore.reportedClaim(jdbc, reports);
        UUID officer = IsolatedCore.user(jdbc, "OFFICER", "MY");
        UUID manager = IsolatedCore.user(jdbc, "MANAGER", "MY");
        Instant now = Instant.now();
        suggestions.add(claim, new Choice(officer, 0, List.of("Least work")), now, now.plus(Duration.ofHours(4)));
        Suggestion live = suggestions.live(claim, now).orElseThrow();

        assertThat(suggestions.end(live, Outcome.ACCEPTED, officer, null, now)).isTrue();
        assertThat(suggestions.end(live, Outcome.OVERRIDDEN, manager, "Moved to someone else", now)).isFalse();

        assertThat(column(live, "outcome")).isEqualTo("ACCEPTED");
        assertThat(column(live, "actor_id")).isEqualTo(officer.toString());
        assertThat(column(live, "reason")).isNull();
    }

    private String column(Suggestion s, String name) {
        return jdbc.sql("select " + name + "::text from assignment_suggestion where id = ?").param(s.id())
                .query((rs, n) -> rs.getString(1)).list().getFirst();
    }
}
