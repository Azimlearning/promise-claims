package com.promise.insights;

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
import tools.jackson.core.JacksonException;

@Configuration
class KafkaConfig {

    static final int PARTITIONS = 3;

    /** Declared here too, so the two services can start in any order. */
    @Bean
    NewTopic claimEvents(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic deadLetters(@Value("${promise.topic}") String topic) {
        return TopicBuilder.name(topic + ".DLT").partitions(PARTITIONS).replicas(1).build();
    }

    /** Try three times, one second apart, then park the message. A message that can never work is parked at once. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaOperations<?, ?> kafka) {
        var park = new DeadLetterPublishingRecoverer(kafka,
                (message, error) -> new TopicPartition(message.topic() + ".DLT", message.partition()));
        var handler = new DefaultErrorHandler(park, new FixedBackOff(1000, 2));
        handler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class, NullPointerException.class);
        return handler;
    }
}
