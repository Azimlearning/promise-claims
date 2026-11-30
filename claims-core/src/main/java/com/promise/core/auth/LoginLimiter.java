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
 * Limits failed sign-ins per username and per client address (D-26, inbox 2 and 18). Each password check costs about
 * 120 ms of bcrypt on purpose, so without a limit anyone could keep the server busy and slow everyone down.
 *
 * <p>Only failures count. The limit is checked before the password and a failure is recorded after a wrong one, so
 * correct passwords sent at the same moment are never refused. A fixed window: the first failure starts it; once a
 * key reaches its maximum, further attempts are refused without a password check until the window ends.
 *
 * <p>Parallel guesses: a check in progress might still fail, so it is held as "checking". An attempt that could take
 * a key past its maximum, counting the checks in progress, waits for one of them to finish and then looks again.
 * So the cap holds exactly, even in parallel, and a correct password waits at most a few password checks.
 *
 * <p>In memory on purpose: one instance, nothing to install, and a restart forgets the counts, which is acceptable
 * for this limit. The address is the TCP peer, as a forwarded-for header would be something an attacker could set.
 * Behind the Angular dev proxy every web user arrives from the proxy's one address, so the address limit then
 * counts the failures of all web users together; the per-username limit still applies to each user.
 */
@Component
public class LoginLimiter {

    /** When this many names and addresses are held, ended windows are forgotten. */
    private static final int MAX_KEYS = 10_000;

    private record Window(Instant start, int failures) {
    }

    private final Map<String, Window> windows = new HashMap<>();
    /** Password checks in progress per key. A key is removed when its last check ends. */
    private final Map<String, Integer> checking = new HashMap<>();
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

    /**
     * Returns empty when the password may be checked; the caller must then call {@link #finished} whatever happens.
     * Otherwise returns how long the caller must wait.
     */
    public synchronized Optional<Duration> beforeCheck(String username, String address) throws InterruptedException {
        String user = userKey(username);
        String from = addressKey(address);
        while (true) {
            Instant now = clock.instant();
            Duration wait = max(waitFor(user, maxPerUser, now), waitFor(from, maxPerAddress, now));
            if (!wait.isZero()) {
                return Optional.of(wait);
            }
            if (roomFor(user, maxPerUser, now) && roomFor(from, maxPerAddress, now)) {
                checking.merge(user, 1, Integer::sum);
                checking.merge(from, 1, Integer::sum);
                return Optional.empty();
            }
            // The checks in progress could still reach the maximum: wait until one finishes, then look again.
            wait();
        }
    }

    /** Ends a check that beforeCheck allowed, and counts it if the password was wrong. */
    public synchronized void finished(String username, String address, boolean failed) {
        Instant now = clock.instant();
        if (windows.size() > MAX_KEYS) {
            windows.values().removeIf(w -> ended(w, now));
        }
        for (String key : new String[]{userKey(username), addressKey(address)}) {
            checking.computeIfPresent(key, (k, n) -> n > 1 ? n - 1 : null);
            if (failed) {
                Window w = windows.get(key);
                windows.put(key, w == null || ended(w, now) ? new Window(now, 1) : new Window(w.start(), w.failures() + 1));
            }
        }
        notifyAll();
    }

    private Duration waitFor(String key, int max, Instant now) {
        Window w = windows.get(key);
        if (w == null || ended(w, now) || w.failures() < max) {
            return Duration.ZERO;
        }
        return Duration.between(now, w.start().plus(length));
    }

    private boolean roomFor(String key, int max, Instant now) {
        Window w = windows.get(key);
        int failures = w == null || ended(w, now) ? 0 : w.failures();
        return failures + checking.getOrDefault(key, 0) < max;
    }

    private boolean ended(Window w, Instant now) {
        return !now.isBefore(w.start().plus(length));
    }

    private static String userKey(String username) {
        return "user:" + username.toLowerCase(Locale.ROOT);
    }

    private static String addressKey(String address) {
        return "address:" + address;
    }

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
