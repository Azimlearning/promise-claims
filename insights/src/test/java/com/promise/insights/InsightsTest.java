package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InsightsTest {

    private static final KeyPair KEYS = keys();

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    JsonMapper json;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Value("${promise.topic}")
    String topic;

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry registry) throws Exception {
        String run = UUID.randomUUID().toString().substring(0, 8);
        String schema = "insights_" + run;
        String url = System.getenv().getOrDefault("PROMISE_TEST_DB_URL", "jdbc:postgresql://localhost:5433/promise_test");
        String password = System.getenv("PROMISE_TEST_DB_PASSWORD");
        if (password == null) {
            throw new IllegalStateException("PROMISE_TEST_DB_PASSWORD is not set; see refdocs/guides/env_setup.md");
        }
        try (Connection c = DriverManager.getConnection(url, "promise_test", password)) {
            c.createStatement().execute("create schema " + schema);
        }
        Path pem = Files.createTempFile("promise-public", ".pem");
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(KEYS.getPublic().getEncoded());
        Files.writeString(pem, "-----BEGIN PUBLIC KEY-----\n" + body + "\n-----END PUBLIC KEY-----\n");
        registry.add("spring.datasource.url", () -> url + "?currentSchema=" + schema);
        registry.add("spring.datasource.username", () -> "promise_test");
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("spring.kafka.consumer.group-id", () -> "insights-" + run);
        registry.add("promise.topic", () -> "test.insights." + run);
        registry.add("promise.jwt.public-key-file", pem::toString);
        registry.add("logging.structured.format.console", () -> "");
    }

    @BeforeEach
    void empty() {
        jdbc.sql("delete from claim_view").update();
    }

    @Test
    void theContractEventBecomesExposure() throws Exception {
        String contract = Files.readString(Path.of("../contracts/examples/claim-event.json"));
        send(json.readTree(contract));
        awaitRows(1);
        JsonNode report = json.readTree(exposure(token("MANAGER", "MY")).body());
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
        UUID last = UUID.randomUUID();
        // Same key keeps the order, so seeing the marker proves the earlier messages were handled.
        sendWithKey(id, event(last, 1, "1.00", "MY", "MYR", "REPORTED"));
        awaitRows(2);
        assertThat(amount(id)).isEqualTo("900.00");
    }

    @Test
    void aMissedEventIsRepairedByTheNextOne() throws Exception {
        UUID id = UUID.randomUUID();
        send(event(id, 1, "100.00", "MY", "MYR", "REPORTED"));
        send(event(id, 4, "0.00", "MY", "MYR", "SETTLED"));
        await().atMost(Duration.ofSeconds(20)).until(() -> "0.00".equals(amount(id)));
    }

    @Test
    void aBadMessageIsParkedAndDoesNotBlockOthers() throws Exception {
        UUID id = UUID.randomUUID();
        kafka.send(topic, id.toString(), "not json").get();
        ObjectNode unknown = event(UUID.randomUUID(), 1, "5.00", "MY", "MYR", "REPORTED");
        unknown.put("schemaVersion", 99);
        sendWithKey(id, unknown);
        sendWithKey(id, event(id, 1, "77.00", "MY", "MYR", "REPORTED"));
        await().atMost(Duration.ofSeconds(20)).until(() -> "77.00".equals(amount(id)));
        assertThat(parked(id)).containsExactly("not json", unknown.toString());
    }

    @Test
    void managersSeeOnlyTheirMarketAndCurrenciesAreNotMixed() throws Exception {
        send(event(UUID.randomUUID(), 1, "100.00", "MY", "MYR", "REPORTED"));
        send(event(UUID.randomUUID(), 1, "40.00", "MY", "USD", "REPORTED"));
        send(event(UUID.randomUUID(), 1, "999.00", "SG", "SGD", "REPORTED"));
        awaitRows(3);
        String body = exposure(token("MANAGER", "MY")).body();
        JsonNode rows = json.readTree(body).get("rows");
        assertThat(rows).hasSize(2);
        assertThat(body).doesNotContain("SGD", "999.00").contains("100.00", "40.00");
    }

    @Test
    void onlyManagersWithAValidTokenAreAllowed() throws Exception {
        assertThat(exposure(null).statusCode()).isEqualTo(401);
        assertThat(exposure(token("OFFICER", "MY")).statusCode()).isEqualTo(403);
        assertThat(exposure(token("CLAIMANT", null)).statusCode()).isEqualTo(403);
        assertThat(exposure(sign(keys(), "promise-core", "MANAGER", "MY", 60)).statusCode()).as("wrong key").isEqualTo(401);
        assertThat(exposure(sign(KEYS, "someone-else", "MANAGER", "MY", 60)).statusCode()).as("wrong issuer").isEqualTo(401);
        assertThat(exposure(sign(KEYS, "promise-core", "MANAGER", "MY", -600)).statusCode()).as("expired").isEqualTo(401);
    }

    private ObjectNode event(UUID id, int version, String exposure, String market, String currency, String status) throws Exception {
        ObjectNode e = (ObjectNode) json.readTree(Files.readString(Path.of("../contracts/examples/claim-event.json")));
        ((ObjectNode) e.get("claim")).put("claimId", id.toString()).put("version", version).put("exposureAmount", exposure)
                .put("market", market).put("currency", currency).put("status", status);
        return e;
    }

    private void send(JsonNode e) throws Exception {
        kafka.send(topic, e.at("/claim/claimId").asString(), e.toString()).get();
    }

    private void sendWithKey(UUID key, JsonNode e) throws Exception {
        kafka.send(topic, key.toString(), e.toString()).get();
    }

    private void awaitRows(int n) {
        await().atMost(Duration.ofSeconds(20)).until(() -> jdbc.sql("select count(*) from claim_view").query(Integer.class).single() == n);
    }

    private String amount(UUID id) {
        return jdbc.sql("select exposure::text from claim_view where claim_id = ?").param(id).query(String.class).optional().orElse(null);
    }

    private List<String> parked(UUID key) {
        var out = new java.util.ArrayList<String>();
        Map<String, Object> config = Map.of("bootstrap.servers", System.getenv().getOrDefault("PROMISE_KAFKA", "localhost:9092"),
                "group.id", "t-" + UUID.randomUUID(), "auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic + ".DLT"));
            long end = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < end && out.size() < 2) {
                consumer.poll(Duration.ofMillis(300)).forEach(r -> {
                    if (key.toString().equals(r.key())) {
                        out.add(r.value());
                    }
                });
            }
        }
        return out;
    }

    private HttpResponse<String> exposure(String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/insights/exposure"));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token(String role, String market) throws Exception {
        return sign(KEYS, "promise-core", role, market, 60);
    }

    private static String sign(KeyPair keys, String issuer, String role, String market, int seconds) throws Exception {
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(UUID.randomUUID().toString()).claim("role", role)
                .claim("market", market).issueTime(Date.from(Instant.now().minusSeconds(1200)))
                .expirationTime(Date.from(Instant.now().plusSeconds(seconds))).build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(keys.getPrivate()));
        return jwt.serialize();
    }

    private static KeyPair keys() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
