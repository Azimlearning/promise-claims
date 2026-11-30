package com.promise.core.assignment;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * What an officer may handle and what they are handling now. complexClaims is the part of openClaims with a
 * high reserve. urgentPromises are open insurer promises that are overdue or due soon.
 */
record OfficerWork(UUID id, String username, String market, Set<String> lines, BigDecimal authorityLimit,
                   int openClaims, int complexClaims, int urgentPromises) {

    /** An open claim counts 1, a complex one 2, and each urgent promise 1 more. Demonstration weights. */
    int score() {
        return openClaims + complexClaims + urgentPromises;
    }
}
