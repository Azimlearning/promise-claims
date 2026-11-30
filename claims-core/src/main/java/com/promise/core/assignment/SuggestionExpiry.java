package com.promise.core.assignment;

import com.promise.core.claims.ClaimCommands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Marks unanswered suggestions EXPIRED. The claim is then open to every qualified officer. */
@Component
public class SuggestionExpiry {

    private static final Logger log = LoggerFactory.getLogger(SuggestionExpiry.class);

    private final AssignmentRepository repository;
    private final ClaimCommands commands;

    SuggestionExpiry(AssignmentRepository repository, ClaimCommands commands) {
        this.repository = repository;
        this.commands = commands;
    }

    @Scheduled(fixedDelayString = "${promise.assignment.expiry-check}", initialDelayString = "${promise.assignment.expiry-check}")
    public int expireOverdue() {
        int expired = repository.expireOverdue(commands.now());
        if (expired > 0) {
            log.info("{} assignment suggestions expired", expired);
        }
        return expired;
    }
}
