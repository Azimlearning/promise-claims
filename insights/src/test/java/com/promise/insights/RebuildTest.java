package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Starts with its own topic and schema, because it re-reads the whole topic. */
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class RebuildTest extends InsightsTestBase {

    @Test
    void emptyTablesAreRebuiltFromTheTopicByANewGroup() throws Exception {
        UUID omar = new UUID(0, 2);
        UUID moving = UUID.randomUUID();
        UUID settled = UUID.randomUUID();
        UUID waiting = UUID.randomUUID();
        UUID abroad = UUID.randomUUID();

        send(event(moving, 1, "900.00", "MY", "MYR", "REPORTED"));
        ObjectNode assessing = event(moving, 2, "900.00", "MY", "MYR", "UNDER_REVIEW");
        claim(assessing).put("officerId", omar.toString()).put("stageRestarts", 2);
        promise(assessing, "ASSESS", "INSURER", NOW.minusSeconds(60));
        send(assessing);
        ObjectNode deciding = event(moving, 3, "800.00", "MY", "MYR", "UNDER_REVIEW");
        claim(deciding).put("officerId", omar.toString()).put("stageRestarts", 3);
        promise(deciding, "DECIDE", "INSURER", NOW.plusSeconds(60));
        promise(deciding, "STATUS_UPDATE", "INSURER", NOW.minusSeconds(60));
        miss(promise(deciding, "ASSESS", "INSURER", NOW.minusSeconds(60)));
        send(deciding);
        send(assessing);
        send(deciding);

        ObjectNode paying = event(settled, 1, "300.00", "MY", "MYR", "ACCEPTED");
        promise(paying, "PAY", "INSURER", NOW);
        send(paying);
        ObjectNode closed = event(settled, 2, "0.00", "MY", "MYR", "SETTLED").put("occurredAt", "2026-12-05T00:00:00Z");
        miss(promise(closed, "PAY", "INSURER", NOW));
        send(closed);

        ObjectNode unassigned = event(waiting, 1, "50.00", "MY", "MYR", "REPORTED");
        promise(unassigned, "ACKNOWLEDGE", "INSURER", NOW.minusSeconds(1));
        send(unassigned);
        ObjectNode other = event(abroad, 4, "70.00", "SG", "SGD", "OFFERED");
        promise(other, "PAY", "INSURER", NOW);
        send(other);
        kafka.send(topic, abroad.toString(), "not json").get();

        awaitHandled();
        List<String> before = reports();
        assertThat(report("promises-at-risk", "MY").get("rows")).hasSize(3);
        assertThat(report("workload", "MY").get("rows")).hasSize(2);
        JsonNode workload = report("workload", "MY");
        assertThat(workload.at("/rows/0/missedPromises").asInt() + workload.at("/rows/1/missedPromises").asInt()).isEqualTo(2);
        assertThat(report("exposure", "SG").at("/rows/0/exposure").asString()).isEqualTo("70.00");

        MessageListenerContainer listener = listener();
        listener.stop();
        jdbc.sql("truncate claim_view, promise_view").update();
        assertThat(report("exposure", "MY").get("rows")).isEmpty();

        listener.getContainerProperties().setGroupId("rebuild-" + UUID.randomUUID());
        listener.start();
        awaitHandled();
        assertThat(reports()).isEqualTo(before);
    }

    private List<String> reports() throws Exception {
        return List.of(report("exposure", "MY").toString(), report("workload", "MY").toString(),
                report("promises-at-risk", "MY").toString(), report("exposure", "SG").toString(),
                report("workload", "SG").toString(), report("promises-at-risk", "SG").toString());
    }
}
