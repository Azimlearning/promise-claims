package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The test takes every database connection, so the service really cannot reach its database, then gives them back.
 */
class DatabaseFailureTest extends InsightsTestBase {

    @Autowired
    DataSource database;

    @Test
    void anEventWaitsForTheDatabaseInsteadOfBeingParked() throws Exception {
        UUID id = UUID.randomUUID();
        List<Connection> taken = new ArrayList<>();
        try {
            for (int i = 0; i < 5; i++) {
                taken.add(database.getConnection());
            }
            send(event(id, 1, "10.00", "MY", "MYR", "REPORTED"));
            // Three tries take about five seconds here (1 s to fail, 1 s pause). Wait well past that.
            Thread.sleep(10_000);
        } finally {
            for (Connection c : taken) {
                c.close();
            }
        }
        awaitHandled();
        assertThat(jdbc.sql("select count(*) from claim_view where claim_id = ?").param(id).query(Integer.class).single()).isEqualTo(1);
        assertThat(parked(id)).isEmpty();
    }
}
