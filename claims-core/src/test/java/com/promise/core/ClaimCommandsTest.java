package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promise.core.auth.CurrentUser;
import com.promise.core.auth.Role;
import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.web.ApiExceptions.Conflict;
import com.promise.core.web.ApiExceptions.NotFound;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ClaimCommandsTest extends CoreTestBase {

    @Autowired
    ClaimCommands commands;
    private UUID id;
    private final CurrentUser officer = new CurrentUser(omar, Role.OFFICER, "MY");

    @BeforeEach
    void claim() throws Exception {
        id = UUID.fromString(read(report(login("aina"), newKey(), ainaPolicy, LocalDate.now().minusDays(1).toString())).get("claimId").asString());
    }

    @Test
    void whenTwoOfficersActAtOnceOneWinsAndOneGetsAConflict() throws Exception {
        CyclicBarrier together = new CyclicBarrier(2);
        List<Callable<String>> both = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            both.add(() -> {
                try {
                    // Both have read version 1 before either saves.
                    commands.execute(id, officer, 1, "ASSIGNMENT_ACCEPTED", null, c -> {
                        meet(together);
                        return c.withOfficer(omar).withStatus(ClaimStatus.UNDER_REVIEW);
                    });
                    return "ok";
                } catch (Conflict e) {
                    return "conflict";
                }
            });
        }
        List<String> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (var f : pool.invokeAll(both)) {
                results.add(f.get());
            }
        }
        assertThat(results).containsExactlyInAnyOrder("ok", "conflict");
        assertThat(rows("audit_entry")).isEqualTo(2);
        assertThat(rows("outbox")).isEqualTo(2);
    }

    @Test
    void aStaleVersionIsRefusedAndLeavesNoTrace() {
        assertThatThrownBy(() -> commands.execute(id, officer, 9, "X", null, c -> c)).isInstanceOf(Conflict.class);
        assertThat(rows("audit_entry")).isEqualTo(1);
    }

    @Test
    void anIllegalMoveIsRefused() {
        assertThatThrownBy(() -> commands.execute(id, officer, 1, "X", null, c -> c.withStatus(ClaimStatus.SETTLED)))
                .isInstanceOf(RuleViolation.class);
        assertThat(rows("audit_entry")).isEqualTo(1);
    }

    @Test
    void anotherMarketsOfficerCannotFindTheClaim() {
        assertThatThrownBy(() -> commands.execute(id, new CurrentUser(sam, Role.OFFICER, "SG"), 1, "X", null, c -> c))
                .isInstanceOf(NotFound.class);
    }

    @Test
    void theTotalClockSurvivesARestartAndTheStageClockDoesNot() {
        Claim before = commands.execute(id, officer, 1, "ASSIGNMENT_ACCEPTED", null, c -> c.withOfficer(omar).withStatus(ClaimStatus.UNDER_REVIEW));
        Claim after = commands.execute(id, officer, 2, "X", null, c -> c.withStageRestarted(commands.now(), "Photos arrived"));
        assertThat(after.reportedAt()).isEqualTo(before.reportedAt());
        assertThat(after.stageStartedAt()).isAfter(before.stageStartedAt());
        assertThat(after.stageRestarts()).isEqualTo(1);
        assertThat(after.lastRestartReason()).isEqualTo("Photos arrived");
        assertThat(after.officerName()).isEqualTo("omar");
    }

    @Test
    void theStateTableMatchesThePrd() {
        List<String> legal = new ArrayList<>();
        for (ClaimStatus from : ClaimStatus.values()) {
            for (ClaimStatus to : ClaimStatus.values()) {
                if (from.canMoveTo(to)) {
                    legal.add(from + ">" + to);
                }
            }
        }
        assertThat(legal).containsExactlyInAnyOrder("REPORTED>UNDER_REVIEW", "REPORTED>WITHDRAWN",
                "UNDER_REVIEW>INFO_REQUESTED", "UNDER_REVIEW>PENDING_APPROVAL", "UNDER_REVIEW>OFFERED", "UNDER_REVIEW>REJECTED",
                "UNDER_REVIEW>WITHDRAWN", "INFO_REQUESTED>UNDER_REVIEW", "INFO_REQUESTED>WITHDRAWN",
                "PENDING_APPROVAL>OFFERED", "PENDING_APPROVAL>UNDER_REVIEW", "PENDING_APPROVAL>WITHDRAWN",
                "OFFERED>ACCEPTED", "OFFERED>UNDER_REVIEW", "OFFERED>WITHDRAWN", "ACCEPTED>SETTLED");
    }

    private long rows(String table) {
        return jdbc.sql("select count(*) from " + table + " where claim_id = ?").param(id).query(Long.class).single();
    }

    private static void meet(CyclicBarrier barrier) {
        try {
            barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
