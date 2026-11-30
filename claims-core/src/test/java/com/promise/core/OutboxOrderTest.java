package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.outbox.OutboxRelay;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.TestPropertySource;

/**
 * Inbox 10 and 11, against the D-25 relay: rows go oldest first; a row Kafka refuses does not stop later rows;
 * an unreachable Kafka stops the run and counts nothing. The relay sends to a fake that records each send in
 * order and fails the ones a test chooses, so the order and the number of tries can be seen exactly.
 * OutboxParkingTest covers the same failures against the real broker.
 */
@TestPropertySource(properties = "promise.outbox.enabled=false")
class OutboxOrderTest extends CoreTestBase {

    /** Records every send in order. Nothing reaches Kafka. */
    static class FakeKafka extends KafkaTemplate<String, String> {
        final List<String> tried = new ArrayList<>();
        private final Function<String, Exception> failure;

        /** failure gives the error for a payload, or null to accept it. */
        FakeKafka(Function<String, Exception> failure) {
            super(new DefaultKafkaProducerFactory<>(Map.of()));
            this.failure = failure;
        }

        @Override
        public CompletableFuture<SendResult<String, String>> send(String topic, String key, String payload) {
            tried.add(payload);
            Exception error = failure.apply(payload);
            return error == null ? CompletableFuture.completedFuture(null) : CompletableFuture.failedFuture(error);
        }
    }

    private static final String YESTERDAY = LocalDate.now().minusDays(1).toString();

    /** Each test sees only its own rows. */
    @BeforeEach
    void earlierRowsAreSent() {
        jdbc.sql("update outbox set published_at = now() where published_at is null").update();
    }

    @Test
    void severalRowsOfOneClaimGoOldestFirst() throws Exception {
        UUID claim = reported("aina", ainaPolicy);
        long first = rowOf(claim, 1);
        insertRow(claim, 2, "second");
        insertRow(claim, 3, "third");
        // An update writes a new copy of the row at the end of the table, as the relay itself does when it counts
        // a refusal. Fresh statistics, as autovacuum would gather, make PostgreSQL read this small table in that
        // physical order instead of through the index on id. So without "order by id" the oldest row would go last.
        jdbc.sql("update outbox set attempts = 1 where id = ?").param(first).update();
        jdbc.sql("analyze outbox").update();
        assertThat(jdbc.sql("select payload from outbox where published_at is null order by ctid").query(String.class).list())
                .as("on disk the oldest row is now last").containsExactly("second", "third", payload(first));

        FakeKafka kafka = new FakeKafka(payload -> null);
        assertThat(relay(kafka).publishPending()).isEqualTo(3);

        assertThat(kafka.tried).containsExactly(payload(first), "second", "third");
    }

    @Test
    void aRefusedRowDoesNotStopLaterRows() throws Exception {
        UUID claimA = reported("aina", ainaPolicy);
        long refused = insertRow(claimA, 2, "refuse me");
        long sameClaimLater = insertRow(claimA, 3, "after");
        UUID claimB = reported("ben", benPolicy);

        FakeKafka kafka = new FakeKafka(payload -> payload.equals("refuse me") ? new RecordTooLargeException("too big") : null);
        assertThat(relay(kafka).publishPending()).isEqualTo(3);

        assertThat(kafka.tried).hasSize(4);
        assertThat(published(rowOf(claimA, 1))).isTrue();
        assertThat(published(sameClaimLater)).isTrue();
        assertThat(published(rowOf(claimB, 1))).isTrue();
        assertThat(published(refused)).isFalse();
        assertThat(column(refused, "attempts")).as("counted once").isEqualTo("1");
        assertThat(column(refused, "parked_at")).as("not parked before five refusals").isNull();
    }

    @Test
    void anOutageStopsTheRunAndCountsNothing() throws Exception {
        long a = rowOf(reported("aina", ainaPolicy), 1);
        long b = rowOf(reported("ben", benPolicy), 1);

        FakeKafka down = new FakeKafka(payload -> new TimeoutException("Kafka is down"));
        assertThat(relay(down).publishPending()).isZero();

        assertThat(down.tried).as("the run stops at the first row").hasSize(1);
        for (long row : List.of(a, b)) {
            assertThat(column(row, "attempts")).isEqualTo("0");
            assertThat(column(row, "parked_at")).isNull();
            assertThat(published(row)).isFalse();
        }

        FakeKafka back = new FakeKafka(payload -> null);
        assertThat(relay(back).publishPending()).isEqualTo(2);
    }

    private OutboxRelay relay(FakeKafka kafka) {
        return new OutboxRelay(jdbc, kafka, Clock.systemUTC(), "fake", 5);
    }

    private UUID reported(String user, UUID policy) throws Exception {
        HttpResponse<String> r = report(login(user), newKey(), policy, YESTERDAY);
        assertThat(r.statusCode()).as(r.body()).isEqualTo(201);
        return UUID.fromString(read(r).get("claimId").asString());
    }

    private long insertRow(UUID claim, int version, String payload) {
        jdbc.sql("insert into outbox (event_id, claim_id, claim_version, payload, created_at) values (?, ?, ?, ?, now())")
                .params(UUID.randomUUID(), claim, version, payload).update();
        return rowOf(claim, version);
    }

    private long rowOf(UUID claim, int version) {
        return jdbc.sql("select id from outbox where claim_id = ? and claim_version = ?").params(claim, version)
                .query(Long.class).single();
    }

    private String payload(long row) {
        return column(row, "payload");
    }

    private boolean published(long row) {
        return column(row, "published_at") != null;
    }

    private String column(long row, String name) {
        return jdbc.sql("select " + name + "::text from outbox where id = ?").param(row)
                .query((rs, n) -> rs.getString(1)).list().getFirst();
    }
}
