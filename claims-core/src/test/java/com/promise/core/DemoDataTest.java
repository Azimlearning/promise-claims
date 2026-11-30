package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.auth.DemoData;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("demo")
@TestPropertySource(properties = {"PROMISE_DEMO_PASSWORD=for-this-test-only", "promise.outbox.enabled=false"})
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

    private String limit(String username) {
        return jdbc.sql("select authority_limit from staff_profile p join app_user u on u.id = p.user_id where u.username = ?")
                .param(username).query(String.class).single();
    }
}
