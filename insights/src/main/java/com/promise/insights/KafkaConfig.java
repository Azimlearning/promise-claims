package com.promise.insights;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.TransactionException;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.core.JacksonException;

@Configuration
class KafkaConfig {

    static final int PARTITIONS = 3;

    private static final BackOff THREE_TRIES = new FixedBackOff(1000, 2);
    private static final BackOff UNTIL_IT_WORKS = new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS);

    /** Declared here too, so the two services can start in any order. */
    @Bean
    NewTopic claimEvents(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic deadLetters(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic + ".DLT").partitions(PARTITIONS).replicas(1).build();
    }

    /**
     * Whose fault is it? The message's: park it at once. The database's: every message would fail, so wait until it is
     * back, because parking them all would lose them. Anything else: try three times, one second apart, then park.
     */
    @Bean
    DefaultErrorHandler errorHandler(KafkaOperations<?, ?> kafka) {
        var park = new DeadLetterPublishingRecoverer(kafka,
                (message, error) -> new TopicPartition(message.topic() + ".DLT", message.partition()));
        var handler = new DefaultErrorHandler(park, THREE_TRIES);
        handler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class, NullPointerException.class,
                DataIntegrityViolationException.class);
        handler.setBackOffFunction((message, error) -> isDatabaseFailure(error) ? UNTIL_IT_WORKS : THREE_TRIES);
        return handler;
    }

    /** Values the database refuses are DataIntegrityViolationException, and have already been parked. */
    private static boolean isDatabaseFailure(Exception error) {
        return error instanceof DataAccessException || error instanceof TransactionException;
    }
}
