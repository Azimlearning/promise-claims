package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** Inbox 13: claim versions start at 1. An event with version 0 or below is parked, and the next message still applies. */
class ClaimVersionCheckTest extends InsightsTestBase {

    @Test
    void anEventWithVersionZeroOrBelowIsParked() throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode zero = event(id, 0, "10.00", "MY", "MYR", "REPORTED");
        ObjectNode negative = event(id, -1, "20.00", "MY", "MYR", "REPORTED");
        send(zero);
        send(negative);
        send(event(id, 1, "77.00", "MY", "MYR", "REPORTED"));
        awaitHandled();

        assertThat(parked(id)).containsExactly(zero.toString(), negative.toString());
        assertThat(jdbc.sql("select version || ' ' || exposure from claim_view where claim_id = ?").param(id)
                .query(String.class).single()).isEqualTo("1 77.00");
    }
}
