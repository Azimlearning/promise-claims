package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promise.core.auth.DemoData;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("demo")
@TestPropertySource(properties = {"PROMISE_DEMO_PASSWORD_AINA=aina-test-only", "PROMISE_DEMO_PASSWORD_OMAR=omar-test-only",
        "PROMISE_DEMO_PASSWORD_MEI=mei-test-only", "promise.outbox.enabled=false"})
class DemoDataTest extends CoreTestBase {

    @Autowired
    DemoData demo;

    /** The demo profile has its own users with the same names. */
    @Override
    @BeforeEach
    void seed() {
    }

    @Test
    void staffHaveTheirLimitsAndLinesEvenAfterASecondStart() {
        demo.run(null);
        assertThat(limit("omar")).isEqualTo("10000.00");
        assertThat(limit("mei")).isEqualTo("100000.00");
        List<String> lines = jdbc.sql("select line from staff_line l join app_user u on u.id = l.user_id where u.username = 'omar' order by line")
                .query(String.class).list();
        assertThat(lines).containsExactly("MOTOR", "PROPERTY");
    }

    /** D-26: one leaked password opens one account, not all three. */
    @Test
    void eachDemoUserHasTheirOwnPassword() {
        demo.run(null);
        assertThat(passwords.matches("aina-test-only", hash("aina"))).isTrue();
        assertThat(passwords.matches("omar-test-only", hash("omar"))).isTrue();
        assertThat(passwords.matches("mei-test-only", hash("mei"))).isTrue();
        assertThat(passwords.matches("aina-test-only", hash("mei"))).isFalse();
    }

    @Test
    void aMissingPasswordStopsStartupAndNamesTheVariable() {
        var env = new MockEnvironment().withProperty("PROMISE_DEMO_PASSWORD_AINA", "a").withProperty("PROMISE_DEMO_PASSWORD_OMAR", "b");
        assertThatThrownBy(() -> new DemoData(jdbc, passwords, env).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("PROMISE_DEMO_PASSWORD_MEI");
    }

    private String hash(String username) {
        return jdbc.sql("select password_hash from app_user where username = ?").param(username).query(String.class).single();
    }

    private String limit(String username) {
        return jdbc.sql("select authority_limit from staff_profile p join app_user u on u.id = p.user_id where u.username = ?")
                .param(username).query(String.class).single();
    }
}
