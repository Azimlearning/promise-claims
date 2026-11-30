package com.promise.core.assignment;

import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suggests an officer after a claim event. The event only says which claim to look at; what happens depends on
 * the claim in the database. It runs on its own thread after reporting has finished, so it cannot hold it up.
 */
@Component
public class AssignmentListener {

    private record Event(int schemaVersion, String correlationId, ClaimRef claim) {
    }

    private record ClaimRef(UUID claimId) {
    }

    private final JsonMapper json;
    private final AssignmentService assignment;

    AssignmentListener(JsonMapper json, AssignmentService assignment) {
        this.json = json;
        this.assignment = assignment;
    }

    @KafkaListener(topics = "${promise.topic}", groupId = "${promise.assignment.group}", autoStartup = "${promise.assignment.enabled}")
    public void on(ConsumerRecord<String, String> message) {
        Event event = message.value() == null ? null : json.readValue(message.value(), Event.class);
        if (event == null || event.schemaVersion() != 1 || event.claim() == null || event.claim().claimId() == null) {
            throw new IllegalArgumentException("Not a claim event this service understands");
        }
        MDC.put("correlationId", event.correlationId());
        try {
            assignment.suggestFirst(event.claim().claimId());
        } finally {
            MDC.remove("correlationId");
        }
    }
}
