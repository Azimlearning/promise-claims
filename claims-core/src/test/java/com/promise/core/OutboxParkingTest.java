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
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * D-25, inbox 5: a row Kafka refuses is tried a set number of times, then parked, and later rows still go.
 * Adapted from the concurrency reviewer's CrOutboxTest, where one refused row stopped every later event.
 */
@TestPropertySource(properties = "promise.outbox.enabled=false")
@ExtendWith(OutputCaptureExtension.class)
class OutboxParkingTest extends CoreTestBase {

    @Autowired
    OutboxRelay relay;

    @Test
    void aRowKafkaRefusesIsParkedAfterFiveTriesAndLaterRowsStillGo(CapturedOutput output) throws Exception {
        String date = LocalDate.now().minusDays(1).toString();
        UUID claimA = claimOf(report(login("aina"), newKey(), ainaPolicy, date));
        // Above the producer's max.request.size (1 MB by default), so Kafka refuses it every time.
        long refused = insertRow(claimA, 99, "x".repeat(1_100_000));
        String aPayload = jdbc.sql("select payload from outbox where claim_id = ? and claim_version = 1").param(claimA)
                .query(String.class).single();
        long sameClaimLater = insertRow(claimA, 100, aPayload);
        UUID claimB = claimOf(report(login("ben"), newKey(), benPolicy, date));

        List<Integer> sent = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            sent.add(relay.publishPending());
        }

        assertThat(sent).as("everything else goes in the first run").containsExactly(3, 0, 0, 0, 0, 0);
        assertThat(unpublished(claimB)).isZero();
        assertThat(published(sameClaimLater)).as("a later row of the same claim still goes").isTrue();
        assertThat(column(refused, "attempts")).isEqualTo("5");
        assertThat(column(refused, "parked_at")).isNotNull();
        assertThat(column(refused, "last_error")).contains("RecordTooLarge");
        assertThat(published(refused)).isFalse();
        assertThat(output.getOut() + output.getErr()).contains("ERROR").contains("parked");
    }

    /** An unreachable Kafka is not the row's fault: nothing is counted or parked, and it goes once Kafka is back. */
    @Test
    void aKafkaOutageIsWaitedOutNotCounted() throws Exception {
        UUID claim = claimOf(report(login("aina"), newKey(), ainaPolicy, LocalDate.now().minusDays(1).toString()));
        long row = jdbc.sql("select id from outbox where claim_id = ?").param(claim).query(Long.class).single();
        var noBroker = new DefaultKafkaProducerFactory<String, String>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:1", ProducerConfig.MAX_BLOCK_MS_CONFIG, 500),
                new StringSerializer(), new StringSerializer());
        try {
            OutboxRelay cut = new OutboxRelay(jdbc, new KafkaTemplate<>(noBroker), Clock.systemUTC(), "unreachable", 2);
            for (int i = 0; i < 3; i++) {
                assertThat(cut.publishPending()).isZero();
            }
        } finally {
            noBroker.destroy();
        }
        assertThat(column(row, "attempts")).isEqualTo("0");
        assertThat(column(row, "parked_at")).isNull();
        assertThat(relay.publishPending()).isEqualTo(1);
    }

    private UUID claimOf(HttpResponse<String> r) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(201);
        return UUID.fromString(read(r).get("claimId").asString());
    }

    private long insertRow(UUID claim, int version, String payload) {
        jdbc.sql("insert into outbox (event_id, claim_id, claim_version, payload, created_at) values (?, ?, ?, ?, now())")
                .params(UUID.randomUUID(), claim, version, payload).update();
        return jdbc.sql("select id from outbox where claim_id = ? and claim_version = ?").params(claim, version)
                .query(Long.class).single();
    }

    private long unpublished(UUID claim) {
        return jdbc.sql("select count(*) from outbox where claim_id = ? and published_at is null").param(claim)
                .query(Long.class).single();
    }

    private boolean published(long row) {
        return column(row, "published_at") != null;
    }

    private String column(long row, String name) {
        return jdbc.sql("select " + name + "::text from outbox where id = ?").param(row)
                .query((rs, n) -> rs.getString(1)).list().getFirst();
    }
}
