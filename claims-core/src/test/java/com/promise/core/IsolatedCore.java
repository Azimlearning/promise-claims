package com.promise.core;

import com.promise.core.auth.CurrentUser;
import com.promise.core.auth.Role;
import com.promise.core.claims.ReportClaimService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * For tests that sit in a main package so they can reach a package-private repository directly.
 * They get the same own schema, topic and keys as CoreTestBase, and a claim reported through the real service.
 */
public final class IsolatedCore {

    private IsolatedCore() {
    }

    public static void isolate(DynamicPropertyRegistry registry) throws Exception {
        CoreTestBase.isolate(registry);
    }

    /** These tests never sign in, so the password is not a usable hash. */
    public static UUID user(JdbcClient jdbc, String role, String market) {
        UUID id = UUID.randomUUID();
        String name = "u-" + id.toString().substring(0, 8);
        jdbc.sql("insert into app_user (id, username, display_name, role, market, password_hash) values (?, ?, ?, ?, ?, 'x')")
                .params(id, name, name, role, market).update();
        return id;
    }

    /** A new claimant with a Malaysian motor policy reports yesterday's incident. Returns the claim's id. */
    public static UUID reportedClaim(JdbcClient jdbc, ReportClaimService reports) {
        UUID claimant = user(jdbc, "CLAIMANT", null);
        UUID policy = UUID.randomUUID();
        jdbc.sql("insert into policy values (?, ?, ?, 'MY', 'MOTOR', date '2026-01-01', date '2030-12-31', 80000, 'MYR')")
                .params(policy, "P-" + policy.toString().substring(0, 8), claimant).update();
        return reports.report(new CurrentUser(claimant, Role.CLAIMANT, null), UUID.randomUUID().toString(), policy,
                LocalDate.now().minusDays(1), "Jalan Test", "Rear bumper hit at a junction").id();
    }
}
