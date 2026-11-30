package com.promise.core;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Shows real time until a test sets it. */
class TestClock extends Clock {

    private volatile Instant fixed;
    private volatile Duration tick = Duration.ZERO;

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

    /** From now on every read moves a set time forward by this much, so a second read shows a later time. */
    void tickOnEveryRead(Duration step) {
        tick = step;
    }

    @Override
    public synchronized Instant instant() {
        if (fixed == null) {
            return Instant.now();
        }
        Instant now = fixed;
        fixed = fixed.plus(tick);
        return now;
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
