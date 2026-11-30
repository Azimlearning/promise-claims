package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.NotFound;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportClaimService {

    private record CoveredPolicy(UUID id, String market, String line, String currency, LocalDate coverFrom,
                                 LocalDate coverTo, String timeZone, BigDecimal defaultReserve) {
    }

    private record KeyUse(String requestHash, UUID claimId) {
    }

    private final JdbcClient jdbc;
    private final ClaimRepository claims;
    private final ClaimChangeRecorder changes;
    private final Clock clock;

    public ReportClaimService(JdbcClient jdbc, ClaimRepository claims, ClaimChangeRecorder changes, Clock clock) {
        this.jdbc = jdbc;
        this.claims = claims;
        this.changes = changes;
        this.clock = clock;
    }

    @Transactional
    public Claim report(CurrentUser user, String key, UUID policyId, LocalDate incidentDate, String location,
                        String description) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        UUID claimId = UUID.randomUUID();
        String hash = sha256(policyId + "\n" + incidentDate + "\n" + location + "\n" + description);

        // A second request with the same key waits here until the first commits, then finds its claim.
        boolean firstUse = jdbc.sql("""
                        insert into idempotency_key (user_id, key, request_hash, claim_id, created_at)
                        values (:user, :key, :hash, :claim, :at) on conflict do nothing
                        """)
                .param("user", user.id()).param("key", key).param("hash", hash).param("claim", claimId)
                .param("at", ClaimRepository.utc(now)).update() == 1;
        if (!firstUse) {
            KeyUse earlier = jdbc.sql("select request_hash, claim_id from idempotency_key where user_id = :user and key = :key")
                    .param("user", user.id()).param("key", key).query(KeyUse.class).single();
            if (!earlier.requestHash().equals(hash)) {
                throw new RuleViolation("IDEMPOTENCY_KEY_REUSED", "This key was already used for a different report");
            }
            return claims.findVisible(earlier.claimId(), user).orElseThrow(NotFound::new);
        }

        CoveredPolicy policy = jdbc.sql("""
                        select p.id, p.market, p.line, p.currency, p.cover_from, p.cover_to, m.time_zone, d.amount as default_reserve
                        from policy p join market m on m.code = p.market
                        join default_reserve d on d.market = p.market and d.line = p.line
                        where p.id = :id and p.holder_id = :holder
                        """)
                .param("id", policyId).param("holder", user.id()).query(CoveredPolicy.class).optional()
                .orElseThrow(NotFound::new);
        LocalDate today = LocalDate.ofInstant(now, ZoneId.of(policy.timeZone()));
        if (incidentDate.isAfter(today)) {
            throw new RuleViolation("INCIDENT_IN_FUTURE", "The incident date is in the future");
        }
        if (incidentDate.isBefore(policy.coverFrom()) || incidentDate.isAfter(policy.coverTo())) {
            throw new RuleViolation("NOT_COVERED_ON_DATE", "The policy did not cover this date");
        }

        Claim claim = new Claim(claimId, claims.nextNumber(policy.market()), 1, ClaimStatus.REPORTED, policy.id(),
                user.id(), null, null, policy.market(), policy.line(), policy.currency(), incidentDate, location,
                description, policy.defaultReserve(), now, now, 0);
        claims.insert(claim);
        jdbc.sql("""
                        insert into reserve_entry (id, claim_id, amount, reason, created_at)
                        values (:id, :claim, :amount, 'Default reserve for market and line', :at)
                        """)
                .param("id", UUID.randomUUID()).param("claim", claimId).param("amount", policy.defaultReserve())
                .param("at", ClaimRepository.utc(now)).update();
        changes.record("CLAIM_REPORTED", null, claim, user.id(), null, now);
        return claim;
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
