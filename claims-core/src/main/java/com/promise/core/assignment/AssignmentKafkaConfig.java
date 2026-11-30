package com.promise.core.assignment;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
class AssignmentKafkaConfig {

    private static final String DEAD_LETTERS = ".core.DLT";

    @Bean
    NewTopic assignmentDeadLetters(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic + DEAD_LETTERS).partitions(3).replicas(1).build();
    }

    /** One try and two retries, a second apart. Then the message is parked and the next one is read. */
    @Bean
    DefaultErrorHandler assignmentErrorHandler(KafkaOperations<?, ?> kafka) {
        var park = new DeadLetterPublishingRecoverer(kafka,
                (message, error) -> new TopicPartition(message.topic() + DEAD_LETTERS, message.partition()));
        return new DefaultErrorHandler(park, new FixedBackOff(1000, 2));
    }
}
