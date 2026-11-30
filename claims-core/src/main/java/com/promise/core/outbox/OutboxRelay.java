package com.promise.core.outbox;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.common.errors.RetriableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends saved events to Kafka, oldest first. A row is marked published only after Kafka confirms it.
 * If the process dies in between, the event is sent again, so delivery is at least once.
 *
 * <p>Two kinds of failure (D-25). Kafka unreachable is nobody's row's fault: stop, count nothing, try again next run.
 * Kafka refusing a row, such as one above its size limit, counts against that row and the relay moves on to the next.
 * After the set number of refusals the row is parked with its error, so one bad row never stops the others.
 * Consumers apply only newer versions, so a later row of the same claim may safely go first.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 50;

    private record Row(long id, UUID claimId, int attempts, String payload) {
    }

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;
    private final String topic;
    private final int maxAttempts;

    public OutboxRelay(JdbcClient jdbc, KafkaTemplate<String, String> kafka, Clock clock,
                       @Value("${promise.topic}") String topic, @Value("${promise.outbox.max-attempts}") int maxAttempts) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.clock = clock;
        this.topic = topic;
        this.maxAttempts = maxAttempts;
    }

    /** Returns how many events were published. */
    @Transactional
    public int publishPending() {
        List<Row> rows = jdbc.sql("""
                        select id, claim_id, attempts, payload from outbox where published_at is null and parked_at is null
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
                if (kafkaUnreachable(e)) {
                    log.warn("Kafka is unreachable; outbox row {} and later rows wait: {}", row.id(), e.toString());
                    return sent;
                }
                refused(row, e);
                continue;
            }
            jdbc.sql("update outbox set published_at = :at where id = :id")
                    .param("at", clock.instant().atOffset(ZoneOffset.UTC)).param("id", row.id()).update();
            sent++;
        }
        return sent;
    }

    private void refused(Row row, Exception e) {
        int attempts = row.attempts() + 1;
        boolean park = attempts >= maxAttempts;
        // The outer exception only says the send failed; the innermost one says why, such as RecordTooLargeException.
        String error = NestedExceptionUtils.getMostSpecificCause(e).toString();
        jdbc.sql("update outbox set attempts = :attempts, last_error = :error, parked_at = :parked where id = :id")
                .param("attempts", attempts).param("error", error.substring(0, Math.min(error.length(), 1000)))
                .param("parked", park ? clock.instant().atOffset(ZoneOffset.UTC) : null).param("id", row.id()).update();
        if (park) {
            log.error("Outbox row {} for claim {} parked after {} refusals; it will not be sent: {}",
                    row.id(), row.claimId(), attempts, error);
        } else {
            log.warn("Kafka refused outbox row {} ({} of {} tries): {}", row.id(), attempts, maxAttempts, error);
        }
    }

    /** Kafka marks the errors that may pass on their own, such as its timeouts, as retriable. So is our own wait running out. */
    private static boolean kafkaUnreachable(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof RetriableException || t instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }
}
