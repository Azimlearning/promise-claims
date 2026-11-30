package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * D-25, inbox 5: an event carries open promises, MISSED ones and those this change closed, so it does not grow
 * with every status update. Adapted from the concurrency reviewer's CrGrowthTest, which measured +261 bytes each.
 */
class EventSizeTest extends LifecycleHttpBase {

    @Test
    void statusUpdatesDoNotMakeEventsGrow() throws Exception {
        UUID id = underReview();
        for (int i = 0; i < 20; i++) {
            ok(act("omar", id, "status-updates", REASON));
        }
        List<Integer> sizes = jdbc.sql("""
                        select length(payload) from outbox where claim_id = ? and payload like '%STATUS_UPDATE_RECORDED%'
                        order by claim_version
                        """)
                .param(id).query(Integer.class).list();
        assertThat(sizes).hasSize(20);
        // Versions 3 to 22: one more digit from version 10 on, and nothing else changes.
        assertThat(sizes.getLast() - sizes.getFirst()).as("sizes " + sizes).isLessThanOrEqualTo(1);

        JsonNode last = lastEvent(id);
        assertThat(promises(last)).as("the one kept now and the one opened now")
                .containsExactly("STATUS_UPDATE KEPT", "STATUS_UPDATE OPEN");
    }

    @Test
    void aKeptPromiseIsInTheEventThatKeptItAndNotLater() throws Exception {
        UUID id = reported();
        assign(id, omar);
        assertThat(promises(lastEvent(id))).contains("ACKNOWLEDGE KEPT");
        ok(act("omar", id, "status-updates", REASON));
        assertThat(promises(lastEvent(id))).noneMatch(p -> p.startsWith("ACKNOWLEDGE"));
    }

    private static List<String> promises(JsonNode event) {
        List<String> out = new ArrayList<>();
        event.at("/claim/promises").forEach(p -> out.add(p.get("type").asString() + " " + p.get("outcome").asString()));
        return out;
    }
}
