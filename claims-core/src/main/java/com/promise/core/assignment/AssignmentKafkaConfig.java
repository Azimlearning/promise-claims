package com.promise.core.assignment;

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

@Configuration
class AssignmentKafkaConfig {

    private static final String DEAD_LETTERS = ".core.DLT";
    private static final BackOff THREE_TRIES = new FixedBackOff(1000, 2);
    private static final BackOff UNTIL_IT_WORKS = new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS);

    @Bean
    NewTopic assignmentDeadLetters(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic + DEAD_LETTERS).partitions(3).replicas(1).build();
    }

    /**
     * Whose fault is it? The database's: every message would fail, so wait until it is back, because parking them
     * all would leave those claims without a suggestion (D-27, as Insights does under D-20). Anything else: one try
     * and two retries, a second apart, then the message is parked and the next one is read.
     */
    @Bean
    DefaultErrorHandler assignmentErrorHandler(KafkaOperations<?, ?> kafka) {
        var park = new DeadLetterPublishingRecoverer(kafka,
                (message, error) -> new TopicPartition(message.topic() + DEAD_LETTERS, message.partition()));
        var handler = new DefaultErrorHandler(park, THREE_TRIES);
        handler.setBackOffFunction((message, error) -> isDatabaseFailure(error) ? UNTIL_IT_WORKS : THREE_TRIES);
        return handler;
    }

    /** A rule the database refuses, such as a constraint, is the message's problem and is not waited for. */
    private static boolean isDatabaseFailure(Exception error) {
        return (error instanceof DataAccessException && !(error instanceof DataIntegrityViolationException))
                || error instanceof TransactionException;
    }
}
