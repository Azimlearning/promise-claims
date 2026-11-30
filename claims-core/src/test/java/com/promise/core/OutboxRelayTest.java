package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.outbox.OutboxRelay;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "promise.outbox.enabled=false")
class OutboxRelayTest extends CoreTestBase {

    @Autowired
    OutboxRelay relay;

    @Test
    void whenKafkaIsDownTheEventWaitsAndIsSentLater() throws Exception {
        assertThat(report(login("aina"), newKey(), ainaPolicy, LocalDate.now().minusDays(1).toString()).statusCode()).isEqualTo(201);
        assertThat(waiting()).isEqualTo(1);

        var noBroker = new DefaultKafkaProducerFactory<String, String>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:1", ProducerConfig.MAX_BLOCK_MS_CONFIG, 1000),
                new StringSerializer(), new StringSerializer());
        try {
            int sent = new OutboxRelay(jdbc, new KafkaTemplate<>(noBroker), Clock.systemUTC(), "unreachable", 5).publishPending();
            assertThat(sent).isZero();
            assertThat(waiting()).as("the claim is safe and its event still waits").isEqualTo(1);
        } finally {
            noBroker.destroy();
        }

        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(waiting()).isZero();
        assertThat(relay.publishPending()).as("a published event is not sent again").isZero();
    }

    private long waiting() {
        return jdbc.sql("select count(*) from outbox where published_at is null and parked_at is null").query(Long.class).single();
    }
}
