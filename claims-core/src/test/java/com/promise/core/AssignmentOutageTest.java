package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * D-27, inbox 6: the assignment listener waits out a database outage, as Insights does (D-20), instead of parking
 * the event. Adapted from the concurrency reviewer's CrAssignmentOutageTest. The test takes every connection in a
 * pool of five, so the service really cannot reach its database, then gives them back.
 */
@TestPropertySource(properties = {"spring.datasource.hikari.maximum-pool-size=5",
        "spring.datasource.hikari.connection-timeout=1000"})
class AssignmentOutageTest extends AssignmentTestBase {

    @Value("${promise.topic}")
    String topic;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    DataSource database;

    @Test
    void aClaimEventArrivingDuringADatabaseOutageStillGetsItsSuggestion() throws Exception {
        profile(mia, "9000.00", "MOTOR");
        UUID id = waitingClaim();
        List<Connection> taken = new ArrayList<>();
        List<ConsumerRecord<String, String>> parked;
        try {
            for (int i = 0; i < 5; i++) {
                taken.add(database.getConnection());
            }
            kafka.send(topic, id.toString(), "{\"schemaVersion\":1,\"claim\":{\"claimId\":\"" + id + "\"}}").get(10, TimeUnit.SECONDS);
            // Three tries take about five seconds here (1 s to fail, 1 s pause). Wait well past that.
            parked = deadLetters(id.toString(), Duration.ofSeconds(12));
        } finally {
            for (Connection c : taken) {
                c.close();
            }
        }
        assertThat(parked).as("the event waits for the database instead of being parked").isEmpty();
        await().atMost(Duration.ofSeconds(20)).until(() -> suggestions(id).equals(List.of("mia SUGGESTED")));
    }

    private List<ConsumerRecord<String, String>> deadLetters(String text, Duration within) {
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        String broker = System.getenv().getOrDefault("PROMISE_KAFKA", "localhost:9092");
        try (var consumer = new KafkaConsumer<>(Map.<String, Object>of("bootstrap.servers", broker, "group.id", "t-" + UUID.randomUUID(),
                "auto.offset.reset", "earliest"), new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic + ".core.DLT"));
            long end = System.nanoTime() + within.toNanos();
            while (found.isEmpty() && System.nanoTime() < end) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(300))) {
                    if (r.value() != null && r.value().contains(text)) {
                        found.add(r);
                    }
                }
            }
        }
        return found;
    }
}
