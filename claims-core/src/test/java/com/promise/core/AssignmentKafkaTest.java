package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.promise.core.assignment.AssignmentListener;
import com.promise.core.assignment.AssignmentService;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** The whole path: report over HTTP, outbox, Kafka, listener, suggestion. */
class AssignmentKafkaTest extends AssignmentTestBase {

    @Value("${promise.topic}")
    String topic;
    @Value("${promise.assignment.group}")
    String group;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @MockitoSpyBean
    AssignmentService assignment;
    @MockitoSpyBean
    AssignmentListener listener;

    @BeforeEach
    void mayHandleMotor() {
        profile(mia, "9000.00", "MOTOR");
    }

    @AfterEach
    void behaveNormallyAgain() {
        reset(assignment, listener);
    }

    @Test
    void aReportedClaimIsSuggestedOnceHoweverOftenItsEventArrives() throws Exception {
        UUID id = reported();
        await().atMost(Duration.ofSeconds(20)).until(() -> suggestions(id).equals(List.of("mia SUGGESTED")));

        String event = jdbc.sql("select payload from outbox where claim_id = ?").param(id).query(String.class).single();
        for (int i = 0; i < 3; i++) {
            send(id.toString(), event);
        }
        everythingIsHandled();
        assertThat(suggestions(id)).containsExactly("mia SUGGESTED");
        assertThat(claimColumn(id, "version")).as("a suggestion is not a claim change").isEqualTo("1");
        assertThat(rowsFor(id, "audit_entry")).isEqualTo(1);
    }

    @Test
    void anOldEventAfterAcceptanceDoesNothing() throws Exception {
        UUID id = reported();
        await().atMost(Duration.ofSeconds(20)).until(() -> suggestions(id).equals(List.of("mia SUGGESTED")));
        assertThat(accept(id, login("mia"), 1).statusCode()).isEqualTo(200);

        send(id.toString(), jdbc.sql("select payload from outbox where claim_id = ? and claim_version = 1").param(id).query(String.class).single());
        everythingIsHandled();
        assertThat(suggestions(id)).containsExactly("mia ACCEPTED");
    }

    @Test
    void theContractEventIsUnderstood() throws Exception {
        String example = Files.readString(Path.of("../contracts/examples/claim-event-with-promises.json"));
        send("example", example);
        everythingIsHandled();
        assertThat(deadLettersContaining("5b0f3c10-0f0e-4f7c-9a11-1c2d3e4f5a01", Duration.ofSeconds(3))).isEmpty();
    }

    @Test
    void aPoisonMessageIsTriedThreeTimesThenParkedAndTheNextOneStillWorks() throws Exception {
        for (String poison : List.of("not json " + UUID.randomUUID(), "{\"schemaVersion\":1,\"x\":\"" + UUID.randomUUID() + "\"}",
                "{\"schemaVersion\":2,\"claim\":{\"claimId\":\"" + UUID.randomUUID() + "\"}}")) {
            send("poison", poison);
            List<ConsumerRecord<String, String>> parked = deadLettersContaining(poison, Duration.ofSeconds(20));
            assertThat(parked).hasSize(1);
            verify(listener, times(3)).on(argThat(r -> r != null && poison.equals(r.value())));
        }
        // The same key goes to the same partition, behind the poison.
        UUID id = waitingClaim();
        send("poison", "{\"schemaVersion\":1,\"claim\":{\"claimId\":\"" + id + "\"}}");
        await().atMost(Duration.ofSeconds(20)).until(() -> suggestions(id).equals(List.of("mia SUGGESTED")));
    }

    @Test
    void aMessageWithoutABodyIsParkedToo() throws Exception {
        send("empty-" + group, null);
        everythingIsHandled();
        verify(listener, times(3)).on(argThat(r -> r != null && ("empty-" + group).equals(r.key())));
    }

    @Test
    void aFailingSuggesterNeitherBlocksReportingNorLosesTheClaim() throws Exception {
        doThrow(new IllegalStateException("suggester is broken")).when(assignment).suggestFirst(ArgumentMatchers.any());
        UUID id = reported();
        assertThat(deadLettersContaining(id.toString(), Duration.ofSeconds(20))).hasSize(1);
        assertThat(claimColumn(id, "status")).isEqualTo("REPORTED");
        assertThat(accept(id, login("mia"), 1).statusCode()).as("still in the open queue").isEqualTo(200);
    }

    @Test
    void aSlowSuggesterDoesNotBlockReporting() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch stuck = new CountDownLatch(1);
        doAnswer(call -> {
            stuck.countDown();
            release.await(30, TimeUnit.SECONDS);
            return call.callRealMethod();
        }).when(assignment).suggestFirst(ArgumentMatchers.any());
        List<UUID> ids = new ArrayList<>();
        ids.add(reported());
        assertThat(stuck.await(20, TimeUnit.SECONDS)).isTrue();
        for (int i = 0; i < 5; i++) {
            ids.add(reported());
        }
        assertThat(release.getCount()).as("all were reported while the suggester was stuck").isEqualTo(1);
        release.countDown();
        for (UUID id : ids) {
            await().atMost(Duration.ofSeconds(20)).until(() -> suggestions(id).equals(List.of("mia SUGGESTED")));
        }
    }

    private UUID reported() throws Exception {
        HttpResponse<String> r = report(login("aina"), newKey(), ainaPolicy, INCIDENT);
        assertThat(r.statusCode()).as(r.body()).isEqualTo(201);
        return UUID.fromString(read(r).get("claimId").asString());
    }

    private void send(String key, String value) throws Exception {
        kafka.send(topic, key, value).get(10, TimeUnit.SECONDS);
    }

    /** True when this group has committed every message in the topic. */
    private void everythingIsHandled() throws Exception {
        List<TopicPartition> partitions = List.of(new TopicPartition(topic, 0), new TopicPartition(topic, 1), new TopicPartition(topic, 2));
        try (AdminClient admin = AdminClient.create(Map.of("bootstrap.servers", broker()))) {
            await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).until(() -> {
                var committed = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get();
                for (TopicPartition p : partitions) {
                    long end = admin.listOffsets(Map.of(p, OffsetSpec.latest())).partitionResult(p).get().offset();
                    if (end > 0 && (committed.get(p) == null || committed.get(p).offset() < end)) {
                        return false;
                    }
                }
                return true;
            });
        }
    }

    private List<ConsumerRecord<String, String>> deadLettersContaining(String text, Duration within) {
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (var consumer = new KafkaConsumer<>(Map.<String, Object>of("bootstrap.servers", broker(), "group.id", "t-" + UUID.randomUUID(),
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

    private static String broker() {
        return System.getenv().getOrDefault("PROMISE_KAFKA", "localhost:9092");
    }
}
