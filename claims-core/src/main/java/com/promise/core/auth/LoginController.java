package com.promise.core.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoginController {

    public record LoginRequest(@NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 200) String password) {
    }

    public record LoginResponse(String accessToken, Instant expiresAt, UUID userId, String displayName, Role role,
                                String market) {
    }

    private record Account(UUID id, String displayName, String role, String market, String passwordHash) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final JwtEncoder tokens;
    private final JwtSettings settings;
    private final Clock clock;
    private final LoginLimiter limiter;
    private final String unusedHash;

    public LoginController(JdbcClient jdbc, PasswordEncoder passwords, JwtEncoder tokens, JwtSettings settings, Clock clock,
                           LoginLimiter limiter) {
        this.jdbc = jdbc;
        this.limiter = limiter;
        this.passwords = passwords;
        this.tokens = tokens;
        this.settings = settings;
        this.clock = clock;
        this.unusedHash = passwords.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/api/auth/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) throws InterruptedException {
        String address = http.getRemoteAddr();
        Optional<Duration> wait = limiter.beforeCheck(request.username(), address);
        if (wait.isPresent()) {
            long seconds = Math.max(1, (wait.get().toMillis() + 999) / 1000);
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed sign-ins. Try again in " + seconds + " seconds.");
            problem.setProperty("code", "TOO_MANY_LOGIN_ATTEMPTS");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                    .body(problem);
        }
        Optional<Account> account;
        boolean failed = true;
        try {
            account = jdbc.sql("""
                            select id, display_name, role, market, password_hash from app_user where username = :username
                            """)
                    .param("username", request.username()).query(Account.class).optional();
            // Always check a hash, so an unknown username takes as long as a wrong password.
            boolean matches = passwords.matches(request.password(), account.map(Account::passwordHash).orElse(unusedHash));
            failed = account.isEmpty() || !matches;
        } finally {
            // Also when the check throws, so no sign-in is left waiting for it. An error counts as a failure,
            // so an attempt cannot dodge the limit by making the check throw.
            limiter.finished(request.username(), address, failed);
        }
        if (failed) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Wrong username or password"));
        }
        Account user = account.get();
        Instant now = clock.instant();
        Instant expires = now.plus(settings.lifetime());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder().issuer(settings.issuer()).subject(user.id().toString())
                .issuedAt(now).expiresAt(expires).claim("role", user.role());
        if (user.market() != null) {
            claims.claim("market", user.market());
        }
        String token = tokens.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
        return ResponseEntity.ok(new LoginResponse(token, expires, user.id(), user.displayName(),
                Role.valueOf(user.role()), user.market()));
    }
}
