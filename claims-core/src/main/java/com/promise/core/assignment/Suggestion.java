package com.promise.core.assignment;

import java.util.UUID;

/** A stored suggestion, as far as the code needs to read it back. */
record Suggestion(UUID id, UUID officerId) {

    enum Outcome { SUGGESTED, ACCEPTED, DECLINED, EXPIRED, OVERRIDDEN }
}
