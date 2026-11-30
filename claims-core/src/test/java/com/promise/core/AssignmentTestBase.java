package com.promise.core;

import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Staff, claims and a clock the assignment tests control. */
@Import(AssignmentTestBase.TestClockConfig.class)
abstract class AssignmentTestBase extends CoreTestBase {

    static final String INCIDENT = LocalDate.now().minusDays(1).toString();

    final UUID mia = new UUID(1, 10);
    final UUID noah = new UUID(1, 11);
    final UUID mei = new UUID(1, 12);
    final UUID sgManager = new UUID(1, 13);

    @Autowired
    TestClock clock;

    @DynamicPropertySource
    static void ownConsumerGroup(DynamicPropertyRegistry registry) {
        String group = "test-assignment-" + UUID.randomUUID();
        registry.add("promise.assignment.group", () -> group);
    }

    @BeforeEach
    void staff() {
        clock.reset();
        staffMember(mia, "mia", "OFFICER", "MY");
        staffMember(noah, "noah", "OFFICER", "MY");
        staffMember(mei, "mei", "MANAGER", "MY");
        staffMember(sgManager, "sgmanager", "MANAGER", "SG");
    }

    private void staffMember(UUID id, String name, String role, String market) {
        jdbc.sql("insert into app_user (id, username, display_name, role, market, password_hash) values (?, ?, ?, ?, ?, ?) on conflict do nothing")
                .params(id, name, name, role, market, passwords.encode("pw-" + name)).update();
    }

    /** Sets what an officer may handle, replacing any earlier setting. */
    void profile(UUID user, String limit, String... lines) {
        jdbc.sql("insert into staff_profile values (?, ?::numeric) on conflict (user_id) do update set authority_limit = excluded.authority_limit")
                .params(user, limit).update();
        jdbc.sql("delete from staff_line where user_id = ?").param(user).update();
        for (String line : lines) {
            jdbc.sql("insert into staff_line values (?, ?)").params(user, line).update();
        }
    }

    void nobodyHasAProfile() {
        jdbc.sql("delete from staff_line").update();
        jdbc.sql("delete from staff_profile").update();
    }

    UUID waitingClaim(String market, String line, String reserve) {
        return claim(market, line, reserve, "REPORTED", null);
    }

    UUID waitingClaim() {
        return waitingClaim("MY", "MOTOR", "5000.00");
    }

    /** Written straight to the table, so a test can start from any state. */
    UUID claim(String market, String line, String reserve, String status, UUID officer) {
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        boolean offered = List.of("OFFERED", "PENDING_APPROVAL", "ACCEPTED", "SETTLED").contains(status);
        boolean accepted = List.of("ACCEPTED", "SETTLED").contains(status);
        jdbc.sql("""
                        insert into claim (id, claim_number, version, status, policy_id, claimant_id, officer_id, market, line,
                            currency, incident_date, location, description, reserve_amount, offered_amount, accepted_amount,
                            reported_at, stage_started_at)
                        values (:id, :number, 1, :status, :policy, :claimant, :officer, :market, :line,
                            (select currency from market where code = :market), current_date, 'Somewhere', 'A test claim',
                            :reserve::numeric, :offered::numeric, :accepted::numeric, :at, :at)
                        """)
                .param("id", id).param("number", "T-" + id.toString().substring(0, 13)).param("status", status)
                .param("policy", ainaPolicy).param("claimant", aina).param("officer", officer).param("market", market)
                .param("line", line).param("reserve", reserve).param("offered", offered ? "100.00" : null)
                .param("accepted", accepted ? "100.00" : null).param("at", now.atOffset(ZoneOffset.UTC)).update();
        return id;
    }

    /** outcome OPEN or KEPT; due is counted from now and may be negative. */
    void promise(UUID claim, String type, String owedBy, Duration due, String outcome) {
        Instant now = clock.instant();
        Instant opened = now.minus(Duration.ofDays(30));
        jdbc.sql("""
                        insert into promise (id, claim_id, type, owed_by, opened_at, due_at, closed_at, outcome, rule_id, rule_version, rule_source)
                        values (gen_random_uuid(), :claim, :type, :owedBy, :opened, :due, :closed, :outcome, 'TEST', 1, 'Test rule')
                        """)
                .param("claim", claim).param("type", type).param("owedBy", owedBy)
                .param("opened", opened.atOffset(ZoneOffset.UTC)).param("due", now.plus(due).atOffset(ZoneOffset.UTC))
                .param("closed", outcome.equals("OPEN") ? null : now.atOffset(ZoneOffset.UTC)).param("outcome", outcome).update();
    }

    void insurerOwes(UUID claim, String type, Duration due) {
        promise(claim, type, "INSURER", due, "OPEN");
    }

    HttpResponse<String> accept(UUID claim, String token, int version) throws Exception {
        return post("/api/claims/" + claim + "/assignment/acceptance", token, null, "{\"expectedVersion\":" + version + "}");
    }

    HttpResponse<String> decline(UUID claim, String token, int version, String reason) throws Exception {
        return post("/api/claims/" + claim + "/assignment/decline", token, null,
                "{\"expectedVersion\":" + version + ",\"reason\":\"" + reason + "\"}");
    }

    HttpResponse<String> reassign(UUID claim, String token, int version, UUID officer, String reason) throws Exception {
        return post("/api/claims/" + claim + "/reassignment", token, null, "{\"expectedVersion\":" + version
                + ",\"officerId\":\"" + officer + "\",\"reason\":\"" + reason + "\"}");
    }

    /** Suggestions for a claim, oldest first, as "username OUTCOME". */
    List<String> suggestions(UUID claim) {
        return jdbc.sql("""
                        select u.username || ' ' || s.outcome from assignment_suggestion s join app_user u on u.id = s.officer_id
                        where s.claim_id = ? order by s.suggested_at, s.closed_at nulls last
                        """)
                .param(claim).query(String.class).list();
    }

    String claimColumn(UUID claim, String column) {
        return jdbc.sql("select " + column + "::text from claim where id = ?").param(claim).query(String.class).optional().orElse(null);
    }

    long rowsFor(UUID claim, String table) {
        return jdbc.sql("select count(*) from " + table + " where claim_id = ?").param(claim).query(Long.class).single();
    }

    static class TestClock extends Clock {
        private volatile Duration ahead = Duration.ZERO;

        void forward(Duration by) {
            ahead = ahead.plus(by);
        }

        void reset() {
            ahead = Duration.ZERO;
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(ahead);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }
}
