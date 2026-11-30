package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** D-26, inbox 2: failed sign-ins are limited per username and per client address. */
@TestPropertySource(properties = {"promise.login.max-failures-per-user=3", "promise.login.max-failures-per-address=6",
        "promise.login.window=15m"})
class LoginLimitTest extends LifecycleTestBase {

    private static final AtomicInteger DAY = new AtomicInteger();

    /** Every test starts on its own day, so it never meets an earlier test's window. */
    @BeforeEach
    void ownWindow() {
        clock.set(Instant.parse(START).plus(Duration.ofDays(DAY.incrementAndGet())));
    }

    @Test
    void afterThreeWrongPasswordsTheUserWaitsUntilTheWindowEnds() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(attempt("omar", "wrong").statusCode()).isEqualTo(401);
        }
        HttpResponse<String> limited = attempt("omar", "pw-omar");
        assertThat(limited.statusCode()).isEqualTo(429);
        assertThat(limited.headers().firstValue("Retry-After")).hasValue("900");
        assertThat(limited.headers().firstValue("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        assertThat(read(limited).get("status").asInt()).isEqualTo(429);
        assertThat(read(limited).get("code").asString()).isEqualTo("TOO_MANY_LOGIN_ATTEMPTS");

        assertThat(attempt("olga", "pw-olga").statusCode()).as("another user from the same address").isEqualTo(200);
        clock.set(clock.fixed().plus(Duration.ofMinutes(10)));
        assertThat(attempt("omar", "pw-omar").headers().firstValue("Retry-After")).hasValue("300");
        clock.set(clock.fixed().plus(Duration.ofMinutes(5)));
        assertThat(attempt("omar", "pw-omar").statusCode()).as("the window has ended").isEqualTo(200);
    }

    @Test
    void oneAddressTryingManyUsernamesIsLimitedToo() throws Exception {
        for (int i = 0; i < 6; i++) {
            assertThat(attempt("nobody" + i, "wrong").statusCode()).isEqualTo(401);
        }
        assertThat(attempt("olga", "pw-olga").statusCode()).isEqualTo(429);
    }

    @Test
    void parallelGuessesCannotSlipPastTheLimitWhilePasswordsAreChecked() throws Exception {
        List<CompletableFuture<HttpResponse<String>>> all = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            all.add(http.sendAsync(loginRequest("ben", "wrong" + i), HttpResponse.BodyHandlers.ofString()));
        }
        List<Integer> statuses = new ArrayList<>();
        for (var f : all) {
            statuses.add(f.join().statusCode());
        }
        assertThat(statuses).filteredOn(s -> s == 401).hasSize(3);
        assertThat(statuses).filteredOn(s -> s == 429).hasSize(9);
    }

    /** Inbox 18: the right password sent several times at once (double clicks, several tabs) is never refused. */
    @Test
    void correctPasswordsSentTogetherAreNeverRefused() throws Exception {
        List<CompletableFuture<HttpResponse<String>>> all = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            all.add(http.sendAsync(loginRequest("aina", "pw-aina"), HttpResponse.BodyHandlers.ofString()));
        }
        List<Integer> statuses = new ArrayList<>();
        for (var f : all) {
            statuses.add(f.join().statusCode());
        }
        assertThat(statuses).as("8 correct sign-ins at once, no failure ever").containsOnly(200);
    }

    @Test
    void aCorrectPasswordIsNeitherCountedNorSlowed() throws Exception {
        assertThat(attempt("mei", "wrong").statusCode()).isEqualTo(401);
        assertThat(attempt("mei", "wrong").statusCode()).isEqualTo(401);
        for (int i = 0; i < 5; i++) {
            assertThat(attempt("mei", "pw-mei").statusCode()).isEqualTo(200);
        }
        assertThat(attempt("mei", "wrong").statusCode()).as("the third failure").isEqualTo(401);
        assertThat(attempt("mei", "pw-mei").statusCode()).isEqualTo(429);
    }

    private HttpResponse<String> attempt(String username, String password) throws Exception {
        return http.send(loginRequest(username, password), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest loginRequest(String username, String password) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .build();
    }
}
