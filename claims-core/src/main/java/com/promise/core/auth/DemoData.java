package com.promise.core.auth;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeded local users. Runs only with the demo profile. Each user has their own password, read from
 * {@code PROMISE_DEMO_PASSWORD_<USERNAME>} (D-26), so one leaked password opens one account. Nothing is derived or defaulted:
 * a missing one stops startup with its name.
 */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final Environment env;

    public DemoData(JdbcClient jdbc, PasswordEncoder passwords, Environment env) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.env = env;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Read all three first, so a missing one changes nothing.
        String ainaHash = passwordHashFor("aina");
        String omarHash = passwordHashFor("omar");
        String meiHash = passwordHashFor("mei");
        UUID claimant = user(1, "aina", "Aina (claimant)", "CLAIMANT", null, ainaHash);
        UUID officer = user(2, "omar", "Omar (officer)", "OFFICER", "MY", omarHash);
        UUID manager = user(3, "mei", "Mei (manager)", "MANAGER", "MY", meiHash);
        limit(officer, "10000.00");
        limit(manager, "100000.00");
        line(officer, "MOTOR");
        line(officer, "PROPERTY");
        jdbc.sql("""
                        insert into policy (id, policy_number, holder_id, market, line, cover_from, cover_to, limit_amount, currency)
                        values (:id, 'POL-MY-0001', :holder, 'MY', 'MOTOR', date '2026-01-01', date '2027-12-31', 80000.00, 'MYR')
                        on conflict (id) do nothing
                        """)
                .param("id", id(101)).param("holder", claimant).update();
    }

    private String passwordHashFor(String username) {
        String name = "PROMISE_DEMO_PASSWORD_" + username.toUpperCase(Locale.ROOT);
        String password = env.getProperty(name);
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(name + " is not set; scripts/dev.ps1 generates it (refdocs/guides/env_setup.md)");
        }
        return passwords.encode(password);
    }

    private UUID user(int n, String username, String name, String role, String market, String hash) {
        jdbc.sql("""
                        insert into app_user (id, username, display_name, role, market, password_hash)
                        values (:id, :username, :name, :role, :market, :hash)
                        on conflict (id) do update set password_hash = excluded.password_hash
                        """)
                .param("id", id(n)).param("username", username).param("name", name).param("role", role)
                .param("market", market).param("hash", hash).update();
        return id(n);
    }

    private void limit(UUID staff, String amount) {
        jdbc.sql("""
                        insert into staff_profile (user_id, authority_limit) values (:user, :amount)
                        on conflict (user_id) do update set authority_limit = excluded.authority_limit
                        """)
                .param("user", staff).param("amount", new BigDecimal(amount)).update();
    }

    private void line(UUID staff, String line) {
        jdbc.sql("insert into staff_line (user_id, line) values (:user, :line) on conflict do nothing")
                .param("user", staff).param("line", line).update();
    }

    private static UUID id(int n) {
        return new UUID(0L, n);
    }
}
