package com.promise.core;

import com.promise.core.auth.CurrentUser;
import com.promise.core.auth.Role;
import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.claims.PromiseReader;
import com.promise.core.claims.PromiseReader.Shown;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;

/** Adds managers, authority limits, a Singapore policy and a clock the test controls. */
@Import(LifecycleTestBase.ClockConfig.class)
abstract class LifecycleTestBase extends CoreTestBase {

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    /** A Tuesday, 10:00 in Malaysia and Singapore. */
    static final String START = "2026-12-01T02:00:00Z";

    @Autowired
    TestClock clock;
    @Autowired
    ClaimCommands commands;
    @Autowired
    PromiseReader promiseReader;

    final UUID olga = new UUID(1, 5);
    final UUID mei = new UUID(1, 6);
    final UUID max = new UUID(1, 7);
    final UUID lim = new UUID(1, 8);
    final UUID sue = new UUID(1, 9);
    final UUID ainaSgPolicy = new UUID(2, 3);
    final CurrentUser officer = new CurrentUser(omar, Role.OFFICER, "MY");
    private final Map<String, String> tokens = new HashMap<>();

    @BeforeEach
    void seedStaff() {
        staff(olga, "olga", "OFFICER", "MY");
        staff(mei, "mei", "MANAGER", "MY");
        staff(max, "max", "MANAGER", "MY");
        staff(lim, "lim", "MANAGER", "MY");
        staff(sue, "sue", "MANAGER", "SG");
        limit(omar, "10000.00");
        limit(olga, "10000.00");
        limit(mei, "100000.00");
        limit(max, "100000.00");
        limit(lim, "20000.00");
        limit(sue, "100000.00");
        jdbc.sql("insert into policy values (?, 'P-SG', ?, 'SG', 'MOTOR', date '2026-01-01', date '2030-12-31', 80000, 'SGD') on conflict do nothing")
                .params(ainaSgPolicy, aina).update();
        clock.set(START);
    }

    @AfterEach
    void realTime() {
        clock.tickOnEveryRead(Duration.ZERO);
        clock.real();
    }

    private void staff(UUID id, String name, String role, String market) {
        jdbc.sql("insert into app_user (id, username, display_name, role, market, password_hash) values (?, ?, ?, ?, ?, ?) on conflict do nothing")
                .params(id, name, name, role, market, passwords.encode("pw-" + name)).update();
    }

    private void limit(UUID id, String amount) {
        jdbc.sql("insert into staff_profile (user_id, authority_limit) values (?, ?) on conflict do nothing")
                .params(id, new BigDecimal(amount)).update();
    }

    /** Signs in at real time, because token expiry is checked against real time. */
    String token(String name) throws Exception {
        if (!tokens.containsKey(name)) {
            Instant test = clock.fixed();
            clock.real();
            tokens.put(name, login(name));
            clock.set(test);
        }
        return tokens.get(name);
    }

    UUID reported() throws Exception {
        return reported(ainaPolicy);
    }

    UUID reported(UUID policy) throws Exception {
        return UUID.fromString(read(report(token("aina"), newKey(), policy, "2026-11-20")).get("claimId").asString());
    }

    /** What lane B's acceptance endpoint does. */
    Claim assign(UUID claimId, UUID officerId) {
        return change(claimId, "ASSIGNMENT_ACCEPTED", c -> c.withOfficer(officerId).withStatus(ClaimStatus.UNDER_REVIEW));
    }

    UUID underReview() throws Exception {
        UUID id = reported();
        assign(id, omar);
        return id;
    }

    /** Runs a change on the latest version, straight on the kernel. */
    Claim change(UUID claimId, String action, UnaryOperator<Claim> change) {
        String market = jdbc.sql("select market from claim where id = ?").param(claimId).query(String.class).single();
        return commands.execute(claimId, new CurrentUser(omar, Role.OFFICER, market), version(claimId), action, "a reason", change);
    }

    int version(UUID claimId) {
        return jdbc.sql("select version from claim where id = ?").param(claimId).query(Integer.class).single();
    }

    String status(UUID claimId) {
        return jdbc.sql("select status from claim where id = ?").param(claimId).query(String.class).single();
    }

    List<Shown> promises(UUID claimId, String type) {
        return promiseReader.shown(claimId).stream().filter(p -> p.type().equals(type)).toList();
    }

    /** The outcomes of every promise of this type. */
    List<String> outcomes(UUID claimId, String type) {
        return promises(claimId, type).stream().map(Shown::outcome).toList();
    }

    JsonNode lastEvent(UUID claimId) {
        return json.readTree(jdbc.sql("select payload from outbox where claim_id = ? order by claim_version desc limit 1")
                .param(claimId).query(String.class).single());
    }
}
