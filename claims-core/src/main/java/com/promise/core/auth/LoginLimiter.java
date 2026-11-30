package com.promise.core.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limits failed sign-ins per username and per client address (D-26, inbox 2). Each password check costs about
 * 120 ms of bcrypt on purpose, so without a limit anyone could keep the server busy and slow everyone down.
 *
 * <p>A fixed window: the first counted attempt starts it; once a key reaches its maximum, further attempts are
 * refused without a password check until the window ends. An attempt is counted before its password is checked,
 * so parallel guesses cannot all slip past while bcrypt runs; a correct password then takes its attempt back.
 *
 * <p>In memory on purpose: one instance, nothing to install, and a restart forgets the counts, which is acceptable
 * for this limit. The address is the TCP peer: this service runs locally with no proxy in front, so a forwarded-for
 * header would only be something an attacker could set.
 */
@Component
public class LoginLimiter {

    /** When this many names and addresses are held, ended windows are forgotten. */
    private static final int MAX_KEYS = 10_000;

    private record Window(Instant start, int count) {
    }

    private final Map<String, Window> windows = new HashMap<>();
    private final Clock clock;
    private final int maxPerUser;
    private final int maxPerAddress;
    private final Duration length;

    LoginLimiter(Clock clock, @Value("${promise.login.max-failures-per-user}") int maxPerUser,
                 @Value("${promise.login.max-failures-per-address}") int maxPerAddress,
                 @Value("${promise.login.window}") Duration length) {
        this.clock = clock;
        this.maxPerUser = maxPerUser;
        this.maxPerAddress = maxPerAddress;
        this.length = length;
    }

    /** Counts one attempt and returns empty, or counts nothing and returns how long the caller must wait. */
    public synchronized Optional<Duration> tryAttempt(String username, String address) {
        Instant now = clock.instant();
        String user = "user:" + username.toLowerCase(Locale.ROOT);
        String from = "address:" + address;
        Duration wait = max(waitFor(user, maxPerUser, now), waitFor(from, maxPerAddress, now));
        if (!wait.isZero()) {
            return Optional.of(wait);
        }
        if (windows.size() > MAX_KEYS) {
            windows.values().removeIf(w -> ended(w, now));
        }
        count(user, now, 1);
        count(from, now, 1);
        return Optional.empty();
    }

    /** The password was right, so this attempt is not a failure. */
    public synchronized void succeeded(String username, String address) {
        Instant now = clock.instant();
        count("user:" + username.toLowerCase(Locale.ROOT), now, -1);
        count("address:" + address, now, -1);
    }

    private Duration waitFor(String key, int max, Instant now) {
        Window w = windows.get(key);
        if (w == null || ended(w, now) || w.count() < max) {
            return Duration.ZERO;
        }
        return Duration.between(now, w.start().plus(length));
    }

    private void count(String key, Instant now, int change) {
        Window w = windows.get(key);
        if (w == null || ended(w, now)) {
            w = new Window(now, 0);
        }
        windows.put(key, new Window(w.start(), Math.max(0, w.count() + change)));
    }

    private boolean ended(Window w, Instant now) {
        return !now.isBefore(w.start().plus(length));
    }

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
