package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** D-27, inbox 4: metrics are for staff. And the officer list a manager picks from when reassigning. */
class StaffOnlyTest extends LifecycleHttpBase {

    @Test
    void onlyStaffReadMetrics() throws Exception {
        assertThat(get("/actuator/metrics", token("aina")).statusCode()).isEqualTo(403);
        assertThat(get("/actuator/metrics/jvm.memory.used", token("aina")).statusCode()).isEqualTo(403);
        assertThat(get("/actuator/metrics", null).statusCode()).isEqualTo(401);
        assertThat(get("/actuator/metrics", token("omar")).statusCode()).isEqualTo(200);
        assertThat(get("/actuator/metrics", token("mei")).statusCode()).isEqualTo(200);
        assertThat(get("/actuator/health/readiness", null).statusCode()).as("health stays open").isEqualTo(200);
    }

    @Test
    void aManagerListsTheOfficersOfTheirOwnMarket() throws Exception {
        jdbc.sql("insert into staff_line values (?, 'MOTOR'), (?, 'PROPERTY'), (?, 'MOTOR') on conflict do nothing")
                .params(omar, omar, olga).update();
        jdbc.sql("insert into staff_profile values (?, 7000) on conflict do nothing").param(sam).update();
        try {
            listOfficers();
        } finally {
            // Other tests share this database and expect these officers to have no lines.
            jdbc.sql("delete from staff_line where user_id in (?, ?)").params(omar, olga).update();
            jdbc.sql("delete from staff_profile where user_id = ?").param(sam).update();
        }
    }

    private void listOfficers() throws Exception {
        JsonNode officers = ok(get("/api/officers", token("mei")));
        assertThat(names(officers)).containsExactly("olga", "omar");
        JsonNode omarRow = officers.get(1);
        assertThat(omarRow.get("officerId").asString()).isEqualTo(omar.toString());
        assertThat(omarRow.get("displayName").asString()).isEqualTo("omar");
        assertThat(omarRow.get("lines").toString()).isEqualTo("[\"MOTOR\",\"PROPERTY\"]");
        assertThat(omarRow.at("/authorityLimit/amount").asString()).isEqualTo("10000.00");
        assertThat(omarRow.at("/authorityLimit/currency").asString()).isEqualTo("MYR");

        assertThat(names(ok(get("/api/officers", token("sue"))))).as("Singapore's manager").containsExactly("sam");
        assertThat(get("/api/officers", token("omar")).statusCode()).isEqualTo(403);
        assertThat(get("/api/officers", token("aina")).statusCode()).isEqualTo(403);
    }

    private static List<String> names(JsonNode officers) {
        List<String> out = new ArrayList<>();
        officers.forEach(o -> out.add(o.get("displayName").asString()));
        return out;
    }
}
