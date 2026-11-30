package com.promise.insights;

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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Runs on the real PostgreSQL and Kafka, in its own schema and topic. Topics are never deleted (D-16). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(InsightsTestBase.TestTime.class)
abstract class InsightsTestBase {

    static final KeyPair KEYS = keys();
    static final Instant NOW = Instant.parse("2026-12-10T08:00:00Z");
    private static final String KAFKA = System.getenv().getOrDefault("PROMISE_KAFKA", "localhost:9092");

    /** A clock the tests can set. */
    static class SettableClock extends Clock {
        volatile Instant now = NOW;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @TestConfiguration
    static class TestTime {
        @Bean
        @Primary
        SettableClock settableClock() {
            return new SettableClock();
        }
    }

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    JsonMapper json;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    SettableClock clock;
    @Value("${promise.topic}")
    String topic;
    @Autowired
    KafkaListenerEndpointRegistry listeners;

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
        // Few connections and little patience, so that DatabaseFailureTest can take them all and fail fast.
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> 5);
        registry.add("spring.datasource.hikari.connection-timeout", () -> 1000);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("spring.kafka.consumer.group-id", () -> "insights-" + run);
        registry.add("promise.topic", () -> "test.insights." + run);
        registry.add("promise.jwt.public-key-file", pem::toString);
        registry.add("logging.structured.format.console", () -> "");
    }

    @BeforeEach
    void empty() {
        jdbc.sql("delete from claim_view").update();
        clock.now = NOW;
    }

    // ---- events

    ObjectNode example(String file) throws Exception {
        return (ObjectNode) json.readTree(Files.readString(Path.of("../contracts/examples/" + file)));
    }

    ObjectNode event(UUID id, int version, String exposure, String market, String currency, String status) throws Exception {
        ObjectNode e = example("claim-event.json");
        claim(e).put("claimId", id.toString()).put("version", version).put("exposureAmount", exposure)
                .put("market", market).put("currency", currency).put("status", status);
        return e;
    }

    static ObjectNode claim(ObjectNode event) {
        return (ObjectNode) event.get("claim");
    }

    /** Adds one open promise to the event and returns it, so a test can change it further. */
    static ObjectNode promise(ObjectNode event, String type, String owedBy, Instant dueAt) {
        return claim(event).withArray("promises").addObject().put("promiseId", UUID.randomUUID().toString()).put("type", type)
                .put("owedBy", owedBy).put("openedAt", "2026-12-01T00:00:00Z").put("dueAt", dueAt.toString())
                .putNull("closedAt").put("outcome", "OPEN").put("ruleId", "R").put("ruleVersion", 1);
    }

    static ObjectNode close(ObjectNode promise) {
        return promise.put("closedAt", "2026-12-09T00:00:00Z").put("outcome", "KEPT");
    }

    /** Closes the promise as core does when it falls away after its due time (D-24). */
    static ObjectNode miss(ObjectNode promise) {
        return promise.put("closedAt", "2026-12-09T00:00:00Z").put("outcome", "MISSED");
    }

    static ObjectNode cancel(ObjectNode promise) {
        return promise.put("closedAt", "2026-12-09T00:00:00Z").put("outcome", "CANCELLED");
    }

    // ---- Kafka

    void send(JsonNode e) throws Exception {
        kafka.send(topic, e.at("/claim/claimId").asString(), e.toString()).get();
    }

    void sendWithKey(UUID key, JsonNode e) throws Exception {
        kafka.send(topic, key.toString(), e.toString()).get();
    }

    MessageListenerContainer listener() {
        return listeners.getListenerContainers().iterator().next();
    }

    /** Waits until the listener has finished with every message on the topic: applied, ignored or parked. */
    void awaitHandled() {
        String group = listener().getGroupId();
        try (Admin admin = Admin.create(Map.<String, Object>of("bootstrap.servers", KAFKA))) {
            await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).until(() -> {
                long done = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get().values().stream()
                        .mapToLong(OffsetAndMetadata::offset).sum();
                return done == messagesOnTopic();
            });
        }
    }

    private long messagesOnTopic() {
        try (var consumer = consumer()) {
            return consumer.endOffsets(partitions(consumer, topic)).values().stream().mapToLong(Long::longValue).sum();
        }
    }

    /** Every message parked under this key. Reads the dead-letter topic to its end, so it can also prove there is none. */
    List<String> parked(UUID key) {
        var found = new ArrayList<String>();
        try (var consumer = consumer()) {
            var partitions = partitions(consumer, topic + ".DLT");
            consumer.assign(partitions);
            consumer.seekToBeginning(partitions);
            var end = consumer.endOffsets(partitions);
            while (partitions.stream().anyMatch(p -> consumer.position(p) < end.get(p))) {
                consumer.poll(Duration.ofMillis(200)).forEach(r -> {
                    if (key.toString().equals(r.key())) {
                        found.add(r.value());
                    }
                });
            }
        }
        return found;
    }

    private static List<TopicPartition> partitions(KafkaConsumer<?, ?> consumer, String topic) {
        return consumer.partitionsFor(topic).stream().map(p -> new TopicPartition(topic, p.partition())).toList();
    }

    private static KafkaConsumer<String, String> consumer() {
        Map<String, Object> config = Map.of("bootstrap.servers", KAFKA, "enable.auto.commit", false);
        return new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer());
    }

    // ---- HTTP

    HttpResponse<String> get(String report, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/insights/" + report));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** The report as a manager of this market sees it. */
    JsonNode report(String report, String market) throws Exception {
        HttpResponse<String> r = get(report, token("MANAGER", market));
        if (r.statusCode() != 200) {
            throw new AssertionError(report + " answered " + r.statusCode() + ": " + r.body());
        }
        return json.readTree(r.body());
    }

    static String token(String role, String market) throws Exception {
        return sign(KEYS, "promise-core", role, market, 60);
    }

    static String sign(KeyPair keys, String issuer, String role, String market, int seconds) throws Exception {
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(UUID.randomUUID().toString()).claim("role", role)
                .claim("market", market).issueTime(Date.from(Instant.now().minusSeconds(1200)))
                .expirationTime(Date.from(Instant.now().plusSeconds(seconds))).build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(keys.getPrivate()));
        return jwt.serialize();
    }

    static KeyPair keys() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
