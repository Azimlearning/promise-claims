package com.promise.core;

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
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs on the real PostgreSQL and Kafka started by scripts/dev.ps1.
 * Each test class gets its own database schema and its own topic, and topics are never deleted (D-16).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class CoreTestBase {

    static final String TEST_DB = System.getenv().getOrDefault("PROMISE_TEST_DB_URL", "jdbc:postgresql://localhost:5433/promise_test");

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    JsonMapper json;
    @Autowired
    PasswordEncoder passwords;

    final HttpClient http = HttpClient.newHttpClient();
    final UUID aina = new UUID(1, 1);
    final UUID ben = new UUID(1, 2);
    final UUID omar = new UUID(1, 3);
    final UUID sam = new UUID(1, 4);
    final UUID ainaPolicy = new UUID(2, 1);
    final UUID benPolicy = new UUID(2, 2);

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry registry) throws Exception {
        String run = UUID.randomUUID().toString().substring(0, 8);
        String schema = "core_" + run;
        String password = System.getenv("PROMISE_TEST_DB_PASSWORD");
        if (password == null) {
            throw new IllegalStateException("PROMISE_TEST_DB_PASSWORD is not set; see refdocs/guides/env_setup.md");
        }
        try (Connection c = DriverManager.getConnection(TEST_DB, "promise_test", password)) {
            c.createStatement().execute("create schema " + schema);
        }
        Path dir = Files.createTempDirectory("promise-keys");
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        Path signing = pem(dir, "PRIVATE", pair.getPrivate().getEncoded());
        Path verify = pem(dir, "PUBLIC", pair.getPublic().getEncoded());

        registry.add("spring.datasource.url", () -> TEST_DB + "?currentSchema=" + schema);
        registry.add("spring.datasource.username", () -> "promise_test");
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("promise.topic", () -> "test.core." + run);
        registry.add("promise.outbox.delay-ms", () -> "200");
        registry.add("promise.jwt.signing-key-file", signing::toString);
        registry.add("promise.jwt.public-key-file", verify::toString);
        registry.add("logging.structured.format.console", () -> "");
    }

    private static Path pem(Path dir, String kind, byte[] der) throws Exception {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        return Files.writeString(dir.resolve(kind + ".pem"), "-----BEGIN " + kind + " KEY-----\n" + body + "\n-----END " + kind + " KEY-----\n");
    }

    @BeforeEach
    void seed() {
        user(aina, "aina", "CLAIMANT", null);
        user(ben, "ben", "CLAIMANT", null);
        user(omar, "omar", "OFFICER", "MY");
        user(sam, "sam", "OFFICER", "SG");
        policy(ainaPolicy, "P-1", aina);
        policy(benPolicy, "P-2", ben);
    }

    private void user(UUID id, String name, String role, String market) {
        jdbc.sql("insert into app_user (id, username, display_name, role, market, password_hash) values (?, ?, ?, ?, ?, ?) on conflict do nothing")
                .params(id, name, name, role, market, passwords.encode("pw-" + name)).update();
    }

    private void policy(UUID id, String number, UUID holder) {
        jdbc.sql("insert into policy values (?, ?, ?, 'MY', 'MOTOR', date '2026-01-01', date '2030-12-31', 80000, 'MYR') on conflict do nothing")
                .params(id, number, holder).update();
    }

    String login(String name) throws Exception {
        HttpResponse<String> r = post("/api/auth/login", null, null, "{\"username\":\"" + name + "\",\"password\":\"pw-" + name + "\"}");
        return read(r).get("accessToken").asString();
    }

    HttpResponse<String> report(String token, String key, UUID policy, String date) throws Exception {
        return post("/api/claims", token, key, """
                {"policyId":"%s","incidentDate":"%s","location":"Jalan Test","description":"Rear bumper hit at a junction"}
                """.formatted(policy, date));
    }

    HttpResponse<String> post(String path, String token, String key, String body) throws Exception {
        HttpRequest.Builder b = request(path, token).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        if (key != null) {
            b.header("Idempotency-Key", key);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> get(String path, String token) throws Exception {
        return http.send(request(path, token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path, String token) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    JsonNode read(HttpResponse<String> r) {
        return json.readTree(r.body());
    }

    long count(String table) {
        return jdbc.sql("select count(*) from " + table).query(Long.class).single();
    }

    static String newKey() {
        return UUID.randomUUID().toString();
    }
}
