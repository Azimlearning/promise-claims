package com.promise.insights;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ClaimEventListener {

    private static final Logger log = LoggerFactory.getLogger(ClaimEventListener.class);

    private final JsonMapper json;
    private final ClaimViewRepository views;

    public ClaimEventListener(JsonMapper json, ClaimViewRepository views) {
        this.json = json;
        this.views = views;
    }

    @KafkaListener(topics = "${promise.topic}")
    void on(String message) {
        ClaimEvent event = json.readValue(message, ClaimEvent.class);
        event.requireUsable();
        MDC.put("correlationId", event.correlationId());
        try {
            if (!views.applyIfNewer(event)) {
                log.info("Ignored claim {} version {}: not newer", event.claim().claimNumber(), event.claim().version());
            }
        } finally {
            MDC.remove("correlationId");
        }
    }
}
