package com.promise.core;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Shows real time until a test sets it. */
class TestClock extends Clock {

    private volatile Instant fixed;

    void set(String instant) {
        fixed = Instant.parse(instant);
    }

    void set(Instant instant) {
        fixed = instant;
    }

    void real() {
        fixed = null;
    }

    Instant fixed() {
        return fixed;
    }

    @Override
    public Instant instant() {
        return fixed == null ? Instant.now() : fixed;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException();
    }
}
