package com.promise.core.outbox;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends saved events to Kafka, oldest first. A row is marked published only after Kafka confirms it.
 * If the process dies in between, the event is sent again, so delivery is at least once.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 50;

    private record Row(long id, UUID claimId, String payload) {
    }

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;
    private final String topic;

    public OutboxRelay(JdbcClient jdbc, KafkaTemplate<String, String> kafka, Clock clock,
                       @Value("${promise.topic}") String topic) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.clock = clock;
        this.topic = topic;
    }

    /** Returns how many events were published. Stops at the first failure and leaves the rest for next time. */
    @Transactional
    public int publishPending() {
        List<Row> rows = jdbc.sql("""
                        select id, claim_id, payload from outbox where published_at is null
                        order by id limit :batch for update skip locked
                        """)
                .param("batch", BATCH).query(Row.class).list();
        int sent = 0;
        for (Row row : rows) {
            try {
                kafka.send(topic, row.claimId().toString(), row.payload()).get(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return sent;
            } catch (Exception e) {
                log.warn("Kafka did not accept outbox row {}; will retry: {}", row.id(), e.toString());
                return sent;
            }
            jdbc.sql("update outbox set published_at = :at where id = :id")
                    .param("at", clock.instant().atOffset(ZoneOffset.UTC)).param("id", row.id()).update();
            sent++;
        }
        return sent;
    }
}
