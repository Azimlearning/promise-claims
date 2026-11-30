package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class InsightsTest extends InsightsTestBase {

    @Test
    void theContractEventBecomesExposure() throws Exception {
        send(example("claim-event.json"));
        awaitHandled();
        JsonNode report = report("exposure", "MY");
        assertThat(report.get("rows")).hasSize(1);
        assertThat(report.at("/rows/0/exposure").asString()).isEqualTo("5000.00");
        assertThat(report.at("/rows/0/currency").asString()).isEqualTo("MYR");
        assertThat(report.at("/rows/0/openClaims").asInt()).isEqualTo(1);
        assertThat(report.get("asOf").asString()).isEqualTo("2026-11-30T02:00:00Z");
    }

    @Test
    void duplicatesAndOldVersionsChangeNothing() throws Exception {
        UUID id = UUID.randomUUID();
        send(event(id, 3, "900.00", "MY", "MYR", "UNDER_REVIEW"));
        send(event(id, 3, "900.00", "MY", "MYR", "UNDER_REVIEW"));
        send(event(id, 2, "100.00", "MY", "MYR", "REPORTED"));
        awaitHandled();
        assertThat(amount(id)).isEqualTo("900.00");
    }

    @Test
    void aMissedEventIsRepairedByTheNextOne() throws Exception {
        UUID id = UUID.randomUUID();
        send(event(id, 1, "100.00", "MY", "MYR", "REPORTED"));
        send(event(id, 4, "0.00", "MY", "MYR", "SETTLED"));
        awaitHandled();
        assertThat(amount(id)).isEqualTo("0.00");
    }

    @Test
    void aBadMessageIsParkedAndDoesNotBlockOthers() throws Exception {
        UUID id = UUID.randomUUID();
        kafka.send(topic, id.toString(), "not json").get();
        ObjectNode unknown = event(UUID.randomUUID(), 1, "5.00", "MY", "MYR", "REPORTED");
        unknown.put("schemaVersion", 99);
        sendWithKey(id, unknown);
        kafka.send(topic, id.toString(), null).get();
        ObjectNode tooLong = event(UUID.randomUUID(), 1, "5.00", "MALAYSIA", "MYR", "REPORTED");
        sendWithKey(id, tooLong);
        sendWithKey(id, event(id, 1, "77.00", "MY", "MYR", "REPORTED"));
        awaitHandled();
        assertThat(amount(id)).isEqualTo("77.00");
        assertThat(parked(id)).containsExactly("not json", unknown.toString(), null, tooLong.toString());
    }

    @Test
    void managersSeeOnlyTheirMarketAndCurrenciesAreNotMixed() throws Exception {
        send(event(UUID.randomUUID(), 1, "100.00", "MY", "MYR", "REPORTED"));
        send(event(UUID.randomUUID(), 1, "40.00", "MY", "USD", "REPORTED"));
        send(event(UUID.randomUUID(), 1, "999.00", "SG", "SGD", "REPORTED"));
        awaitHandled();
        JsonNode report = report("exposure", "MY");
        assertThat(report.get("rows")).hasSize(2);
        assertThat(report.toString()).doesNotContain("SGD", "999.00").contains("100.00", "40.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"exposure", "workload", "promises-at-risk"})
    void onlyManagersWithAValidTokenAreAllowed(String report) throws Exception {
        assertThat(get(report, token("MANAGER", "MY")).statusCode()).isEqualTo(200);
        assertThat(get(report, null).statusCode()).isEqualTo(401);
        assertThat(get(report, token("OFFICER", "MY")).statusCode()).isEqualTo(403);
        assertThat(get(report, token("CLAIMANT", null)).statusCode()).isEqualTo(403);
        assertThat(get(report, sign(keys(), "promise-core", "MANAGER", "MY", 60)).statusCode()).as("wrong key").isEqualTo(401);
        assertThat(get(report, sign(KEYS, "someone-else", "MANAGER", "MY", 60)).statusCode()).as("wrong issuer").isEqualTo(401);
        assertThat(get(report, sign(KEYS, "promise-core", "MANAGER", "MY", -600)).statusCode()).as("expired").isEqualTo(401);
    }

    /** Metrics show every API path with counts and the state of the pool, so only managers may read them (D-27). */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator/metrics", "/actuator/metrics/jvm.memory.used"})
    void managersReadMetrics(String path) throws Exception {
        assertThat(at(path, token("MANAGER", "MY")).statusCode()).isEqualTo(200);
        assertThat(at("/actuator/health", null).statusCode()).as("health stays open").isEqualTo(200);
    }

    /** The trailing slash is there to prove that another spelling of the path is refused too. */
    @ParameterizedTest
    @ValueSource(strings = {"/actuator/metrics", "/actuator/metrics/", "/actuator/metrics/jvm.memory.used"})
    void nobodyElseReadsMetrics(String path) throws Exception {
        assertThat(at(path, null).statusCode()).isEqualTo(401);
        assertThat(at(path, token("OFFICER", "MY")).statusCode()).isEqualTo(403);
        assertThat(at(path, token("CLAIMANT", null)).statusCode()).isEqualTo(403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"exposure", "workload", "promises-at-risk"})
    void asOfIsTheNewestEventOfThatMarketOnly(String report) throws Exception {
        assertThat(report(report, "MY").get("asOf").isNull()).isTrue();
        send(event(UUID.randomUUID(), 1, "1.00", "MY", "MYR", "REPORTED").put("occurredAt", "2026-12-02T00:00:00Z"));
        send(event(UUID.randomUUID(), 1, "1.00", "MY", "MYR", "REPORTED").put("occurredAt", "2026-12-01T00:00:00Z"));
        send(event(UUID.randomUUID(), 1, "1.00", "SG", "SGD", "REPORTED").put("occurredAt", "2026-12-03T00:00:00Z"));
        awaitHandled();
        assertThat(report(report, "MY").get("asOf").asString()).isEqualTo("2026-12-02T00:00:00Z");
        assertThat(report(report, "SG").get("asOf").asString()).isEqualTo("2026-12-03T00:00:00Z");
    }

    private HttpResponse<String> at(String path, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String amount(UUID id) {
        return jdbc.sql("select exposure::text from claim_view where claim_id = ?").param(id).query(String.class).optional().orElse(null);
    }
}
