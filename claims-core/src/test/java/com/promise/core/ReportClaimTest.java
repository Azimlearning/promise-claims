package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

class ReportClaimTest extends CoreTestBase {

    private static final String TODAY = LocalDate.now().minusDays(1).toString();

    @Value("${promise.topic}")
    String topic;

    @Test
    void reportSavesClaimHistoryAndEventAndPublishesTheContractShape() throws Exception {
        String token = login("aina");
        HttpResponse<String> response = report(token, newKey(), ainaPolicy, TODAY);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode claim = read(response);
        assertThat(claim.get("status").asString()).isEqualTo("REPORTED");
        assertThat(claim.get("version").asInt()).isEqualTo(1);
        assertThat(claim.get("reserve").isNull()).as("claimants never see the reserve").isTrue();

        UUID id = UUID.fromString(claim.get("claimId").asString());
        assertThat(jdbc.sql("select count(*) from audit_entry where claim_id = ?").param(id).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("select amount from reserve_entry where claim_id = ?").param(id).query(String.class).single()).isEqualTo("5000.00");

        ConsumerRecord<String, String> event = eventFor(id);
        assertThat(event.key()).isEqualTo(id.toString());
        JsonNode actual = json.readTree(event.value());
        JsonNode contract = json.readTree(Files.readString(Path.of("../contracts/examples/claim-event.json")));
        assertThat(shape(actual)).isEqualTo(shape(contract));
        assertThat(actual.at("/claim/exposureAmount").asString()).isEqualTo("5000.00");
        assertThat(event.value()).as("no personal details are published").doesNotContain("Rear bumper", "Jalan Test", "aina");
    }

    @Test
    void sameKeyCreatesOneClaimEvenWhenSentAtTheSameTime() throws Exception {
        String token = login("aina");
        String key = newKey();
        long before = count("claim");
        List<Callable<HttpResponse<String>>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> report(token, key, ainaPolicy, TODAY));
        }
        TreeSet<String> ids = new TreeSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (Future<HttpResponse<String>> f : pool.invokeAll(calls)) {
                assertThat(f.get().statusCode()).isEqualTo(201);
                ids.add(read(f.get()).get("claimId").asString());
            }
        }
        assertThat(ids).hasSize(1);
        assertThat(count("claim")).isEqualTo(before + 1);
    }

    @Test
    void sameKeyWithADifferentReportIsRefused() throws Exception {
        String token = login("aina");
        String key = newKey();
        report(token, key, ainaPolicy, TODAY);
        HttpResponse<String> second = report(token, key, ainaPolicy, LocalDate.now().minusDays(5).toString());
        assertThat(second.statusCode()).isEqualTo(422);
        assertThat(read(second).get("code").asString()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void twoPeopleMayUseTheSameKey() throws Exception {
        String key = newKey();
        assertThat(report(login("aina"), key, ainaPolicy, TODAY).statusCode()).isEqualTo(201);
        assertThat(report(login("ben"), key, benPolicy, TODAY).statusCode()).isEqualTo(201);
    }

    @Test
    void ifTheEventCannotBeSavedNothingIsSaved() throws Exception {
        String token = login("aina");
        long claims = count("claim");
        long audits = count("audit_entry");
        long keys = count("idempotency_key");
        jdbc.sql("alter table outbox add constraint boom check (false) not valid").update();
        try {
            assertThat(report(token, newKey(), ainaPolicy, TODAY).statusCode()).isEqualTo(500);
        } finally {
            jdbc.sql("alter table outbox drop constraint boom").update();
        }
        assertThat(count("claim")).isEqualTo(claims);
        assertThat(count("audit_entry")).isEqualTo(audits);
        assertThat(count("idempotency_key")).isEqualTo(keys);
    }

    @Test
    void historyCannotBeChanged() throws Exception {
        report(login("aina"), newKey(), ainaPolicy, TODAY);
        assertThatThrownBy(() -> jdbc.sql("update audit_entry set action = 'X'").update()).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("delete from audit_entry").update()).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("delete from reserve_entry").update()).hasMessageContaining("append-only");
    }

    @Test
    void anotherPersonsPolicyAndClaimLookMissing() throws Exception {
        String ben = login("ben");
        assertThat(report(ben, newKey(), ainaPolicy, TODAY).statusCode()).isEqualTo(404);
        String id = read(report(login("aina"), newKey(), ainaPolicy, TODAY)).get("claimId").asString();
        assertThat(get("/api/claims/" + id, login("aina")).statusCode()).isEqualTo(200);
        assertThat(get("/api/claims/" + id, ben).statusCode()).isEqualTo(404);
    }

    @Test
    void staffSeeOnlyTheirMarketAndSeeTheReserve() throws Exception {
        String id = read(report(login("aina"), newKey(), ainaPolicy, TODAY)).get("claimId").asString();
        HttpResponse<String> my = get("/api/claims/" + id, login("omar"));
        assertThat(my.statusCode()).isEqualTo(200);
        assertThat(read(my).at("/reserve/amount").asString()).isEqualTo("5000.00");
        assertThat(get("/api/claims/" + id, login("sam")).statusCode()).isEqualTo(404);
    }

    @Test
    void onlySignedInClaimantsMayReport() throws Exception {
        assertThat(report(null, newKey(), ainaPolicy, TODAY).statusCode()).isEqualTo(401);
        assertThat(report("not-a-token", newKey(), ainaPolicy, TODAY).statusCode()).isEqualTo(401);
        assertThat(report(login("omar"), newKey(), ainaPolicy, TODAY).statusCode()).isEqualTo(403);
    }

    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        HttpResponse<String> wrong = post("/api/auth/login", null, null, "{\"username\":\"aina\",\"password\":\"nope\"}");
        HttpResponse<String> unknown = post("/api/auth/login", null, null, "{\"username\":\"nobody\",\"password\":\"nope\"}");
        assertThat(wrong.statusCode()).isEqualTo(401);
        assertThat(unknown.statusCode()).isEqualTo(401);
        assertThat(unknown.body()).isEqualTo(wrong.body());
    }

    @ParameterizedTest
    @CsvSource({"2025-12-31,NOT_COVERED_ON_DATE", "2030-06-01,INCIDENT_IN_FUTURE"})
    void dateRules(String date, String code) throws Exception {
        HttpResponse<String> r = report(login("aina"), newKey(), ainaPolicy, date);
        assertThat(r.statusCode()).isEqualTo(422);
        assertThat(read(r).get("code").asString()).isEqualTo(code);
    }

    @Test
    void malformedRequestsAreRefused() throws Exception {
        String token = login("aina");
        assertThat(post("/api/claims", token, newKey(), "{}").statusCode()).isEqualTo(400);
        assertThat(post("/api/claims", token, newKey(), "not json").statusCode()).isEqualTo(400);
        assertThat(report(token, "short", ainaPolicy, TODAY).statusCode()).isEqualTo(400);
        assertThat(report(token, null, ainaPolicy, TODAY).statusCode()).isEqualTo(400);
    }

    private ConsumerRecord<String, String> eventFor(UUID id) {
        Map<String, Object> config = Map.of("bootstrap.servers", System.getenv().getOrDefault("PROMISE_KAFKA", "localhost:9092"),
                "group.id", "t-" + UUID.randomUUID(), "auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic));
            long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (System.nanoTime() < end) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(300))) {
                    if (id.toString().equals(r.key())) {
                        return r;
                    }
                }
            }
        }
        throw new AssertionError("No event for claim " + id);
    }

    /** Field names and value kinds, ignoring the values. */
    private static TreeSet<String> shape(JsonNode node) {
        TreeSet<String> out = new TreeSet<>();
        collect("", node, out);
        return out;
    }

    private static void collect(String path, JsonNode node, TreeSet<String> out) {
        out.add(path + ":" + node.getNodeType());
        node.propertyStream().forEach(e -> collect(path + "/" + e.getKey(), e.getValue(), out));
    }
}
