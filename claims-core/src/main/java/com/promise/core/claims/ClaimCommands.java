package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.Conflict;
import com.promise.core.web.ApiExceptions.NotFound;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The only way to change an existing claim. One call makes one version, one audit row and one event. */
@Service
public class ClaimCommands {

    private final ClaimRepository claims;
    private final ClaimChangeRecorder changes;
    private final List<ClaimChangeHook> hooks;
    private final Clock clock;

    public ClaimCommands(ClaimRepository claims, ClaimChangeRecorder changes, List<ClaimChangeHook> hooks, Clock clock) {
        this.claims = claims;
        this.changes = changes;
        this.hooks = hooks;
        this.clock = clock;
    }

    /**
     * One command has one timestamp: a command reads this once, at its start, and passes the same value to every
     * write it makes (claim, promises, audit row, event and its own tables). Events rely on it to find the promises
     * the command closed. Microseconds, because that is what PostgreSQL stores.
     */
    public Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** For a command that writes nothing besides the claim change. */
    @Transactional
    public Claim execute(UUID claimId, CurrentUser user, int expectedVersion, String action, String reason,
                         UnaryOperator<Claim> change) {
        return execute(claimId, user, expectedVersion, action, reason, now(), change);
    }

    /** at is the command's one timestamp, read by the caller with now() so its own writes can use it too. */
    @Transactional
    public Claim execute(UUID claimId, CurrentUser user, int expectedVersion, String action, String reason, Instant at,
                         UnaryOperator<Claim> change) {
        Claim before = claims.findVisible(claimId, user).orElseThrow(NotFound::new);
        if (before.version() != expectedVersion) {
            throw new Conflict("This claim changed since you opened it. Reload it and try again.");
        }
        Claim after = change.apply(before).nextVersion();
        if (after.status() != before.status() && !before.status().canMoveTo(after.status())) {
            throw new RuleViolation("ILLEGAL_TRANSITION", "A claim cannot go from " + before.status() + " to " + after.status());
        }
        // The check above is for a clear message. This one decides when two people act at the same moment.
        if (!claims.updateIfVersion(after, expectedVersion)) {
            throw new Conflict("This claim changed since you opened it. Reload it and try again.");
        }
        return finish(action, before, after, user.id(), reason, at);
    }

    Claim finish(String action, Claim before, Claim after, UUID actorId, String reason, Instant at) {
        var made = new ClaimChangeHook.Change(action, before, after, actorId, reason, at);
        hooks.forEach(h -> h.onChange(made));
        changes.record(action, before == null ? null : before.status(), after, actorId, reason, at);
        return claims.findById(after.id()).orElseThrow();
    }
}
