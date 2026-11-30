package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;

/** Compares real answers with contracts/openapi-insights.yaml, so neither can change alone. */
class ContractTest extends InsightsTestBase {

    private final Map<String, Object> contract = load();

    @Test
    void everyReportHasExactlyTheFieldsInTheContract() throws Exception {
        clock.now = Instant.parse("2026-12-11T00:00:00Z");
        send(example("claim-event-with-promises.json"));
        awaitHandled();
        compare("exposure", "ExposureReport");
        compare("workload", "WorkloadReport");
        compare("promises-at-risk", "RiskReport");
    }

    /** Insights matches this outcome by its exact text to count missed promises, so it must stay in the core contract. */
    @Test
    @SuppressWarnings("unchecked")
    void theCoreContractStillCallsAMissedPromiseMissed() throws Exception {
        Map<String, Object> core = new Yaml().load(Files.readString(Path.of("../contracts/openapi-core.yaml")));
        assertThat((List<String>) at(core, "components", "schemas", "PromiseOutcome").get("enum")).contains("MISSED");
    }

    @Test
    void theContractHasNoOtherPaths() {
        assertThat(at(contract, "paths").keySet()).containsExactlyInAnyOrder("/api/insights/exposure",
                "/api/insights/workload", "/api/insights/promises-at-risk");
    }

    private void compare(String path, String schema) throws Exception {
        Map<String, Object> report = at(contract, "components", "schemas", schema);
        JsonNode answer = report(path, "MY");
        assertThat(names(answer)).as(schema).isEqualTo(at(report, "properties").keySet());
        assertThat(answer.get("rows")).as(schema).hasSize(1);
        assertThat(names(answer.at("/rows/0"))).as(schema + " row")
                .isEqualTo(at(report, "properties", "rows", "items", "properties").keySet());
        // Money is a string in the contract, counts are numbers: check each value against its declared type.
        at(report, "properties", "rows", "items", "properties").forEach((name, declared) -> {
            Object type = ((Map<?, ?>) declared).get("type");
            JsonNode value = answer.at("/rows/0/" + name);
            boolean matches = switch (String.valueOf(type)) {
                case "integer" -> value.isInt();
                case "boolean" -> value.isBoolean();
                default -> value.isString();
            };
            assertThat(matches).as(schema + " " + name + " is " + type).isTrue();
        });
    }

    private static Set<String> names(JsonNode node) {
        return new HashSet<>(node.propertyNames());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> at(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            map = (Map<String, Object>) map.get(key);
        }
        return map;
    }

    private static Map<String, Object> load() {
        try {
            return new Yaml().load(Files.readString(Path.of("../contracts/openapi-insights.yaml")));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
