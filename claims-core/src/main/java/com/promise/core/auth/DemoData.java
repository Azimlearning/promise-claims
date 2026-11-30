package com.promise.core.auth;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeded local users. Runs only with the demo profile, and takes the password from the environment. */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final String password;

    public DemoData(JdbcClient jdbc, PasswordEncoder passwords, @Value("${PROMISE_DEMO_PASSWORD}") String password) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        String hash = passwords.encode(password);
        UUID claimant = user(1, "aina", "Aina (claimant)", "CLAIMANT", null, hash);
        user(2, "omar", "Omar (officer)", "OFFICER", "MY", hash);
        user(3, "mei", "Mei (manager)", "MANAGER", "MY", hash);
        jdbc.sql("""
                        insert into policy (id, policy_number, holder_id, market, line, cover_from, cover_to, limit_amount, currency)
                        values (:id, 'POL-MY-0001', :holder, 'MY', 'MOTOR', date '2026-01-01', date '2027-12-31', 80000.00, 'MYR')
                        on conflict (id) do nothing
                        """)
                .param("id", id(101)).param("holder", claimant).update();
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

    private static UUID id(int n) {
        return new UUID(0L, n);
    }
}
