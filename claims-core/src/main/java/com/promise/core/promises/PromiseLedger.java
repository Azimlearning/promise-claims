package com.promise.core.promises;

import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimChangeHook;
import com.promise.core.claims.ClaimStatus;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Opens and closes promises when a claim changes, in the same transaction as the change.
 * It reacts to what happened and never decides whether it may happen. PRD section 4.1.
 */
@Component
class PromiseLedger implements ClaimChangeHook {

    /**
     * Kept after the due time is KEPT_LATE. Dropped after the due time is MISSED, whatever dropped it (D-24):
     * only a promise that was not yet due may be CANCELLED, so a missed deadline cannot be erased.
     */
    private static final String CLOSE = """
            update promise set closed_at = :at,
                outcome = case when :at <= due_at then :outcome
                               when :outcome = 'KEPT' then 'KEPT_LATE'
                               else 'MISSED' end
            where claim_id = :claim and outcome = 'OPEN'
            """;

    private final JdbcClient jdbc;
    private final PromiseRules rules;

    PromiseLedger(JdbcClient jdbc, PromiseRules rules) {
        this.jdbc = jdbc;
        this.rules = rules;
    }

    @Override
    public void onChange(Change change) {
        Claim claim = change.after();
        Instant at = change.at();
        if (change.before() == null) {
            open(claim, "ACKNOWLEDGE", at);
            open(claim, "STATUS_UPDATE", at);
            return;
        }
        if (claim.officerId() != null) {
            keep(claim, "ASSIGN_ASSESSOR", at);
        }
        switch (change.action()) {
            case "DOCUMENTS_COMPLETE" -> documentsComplete(claim, at);
            case "ASSESSMENT_RECORDED" -> {
                keep(claim, "ASSESS", at);
                openIfNone(claim, "DECIDE", at);
            }
            case "STATUS_UPDATE_RECORDED" -> {
                keep(claim, "CHASE_INFO", at);
                keep(claim, "STATUS_UPDATE", at);
                open(claim, "STATUS_UPDATE", at);
            }
            default -> { }
        }
        if (claim.status() != change.before().status()) {
            moved(change.before().status(), claim, at);
        }
        if (claim.status().isClosed()) {
            cancelAll(claim, at);
        }
    }

    private void moved(ClaimStatus from, Claim claim, Instant at) {
        switch (claim.status()) {
            case UNDER_REVIEW -> {
                keep(claim, "ACKNOWLEDGE", at);
                if (from == ClaimStatus.INFO_REQUESTED) {
                    keep(claim, "CHASE_INFO", at);
                    keep(claim, "PROVIDE_INFO", at);
                    documentsComplete(claim, at);
                } else if (from == ClaimStatus.OFFERED) {
                    open(claim, "DECIDE", at);
                }
            }
            case INFO_REQUESTED -> {
                // Waiting for the claimant, so the assessment is not final any more.
                close(claim, "ASSESS", "CANCELLED", at);
                close(claim, "DECIDE", "CANCELLED", at);
                open(claim, "CHASE_INFO", at);
                open(claim, "PROVIDE_INFO", at);
            }
            case OFFERED, REJECTED -> keep(claim, "DECIDE", at);
            case ACCEPTED -> open(claim, "PAY", at);
            case SETTLED -> keep(claim, "PAY", at);
            default -> { }
        }
    }

    private void documentsComplete(Claim claim, Instant at) {
        boolean assessorPromisedBefore = exists(claim.id(), "ASSIGN_ASSESSOR", false);
        if (!assessorPromisedBefore) {
            open(claim, "ASSIGN_ASSESSOR", at);
            if (claim.officerId() != null) {
                keep(claim, "ASSIGN_ASSESSOR", at);
            }
        }
        open(claim, "ASSESS", at);
    }

    private void openIfNone(Claim claim, String type, Instant at) {
        if (!exists(claim.id(), type, true)) {
            open(claim, type, at);
        }
    }

    /** The rule version found here is stored on the promise, so a later rule cannot change it. */
    private void open(Claim claim, String type, Instant at) {
        PromiseRules.Terms terms = rules.termsFor(claim.market(), claim.line(), type, at);
        jdbc.sql("""
                        insert into promise (id, claim_id, type, owed_by, opened_at, due_at, outcome, rule_id, rule_version, rule_source)
                        values (:id, :claim, :type, :owedBy, :opened, :due, 'OPEN', :rule, :version, :source)
                        """)
                .param("id", UUID.randomUUID()).param("claim", claim.id()).param("type", type)
                .param("owedBy", type.equals("PROVIDE_INFO") ? "CLAIMANT" : "INSURER")
                .param("opened", at.atOffset(ZoneOffset.UTC)).param("due", terms.dueAt().atOffset(ZoneOffset.UTC))
                .param("rule", terms.ruleId()).param("version", terms.ruleVersion()).param("source", terms.source())
                .update();
    }

    /** Does nothing when no promise of this type is open. */
    private void keep(Claim claim, String type, Instant at) {
        close(claim, type, "KEPT", at);
    }

    private void close(Claim claim, String type, String outcome, Instant at) {
        jdbc.sql(CLOSE + " and type = :type").param("at", at.atOffset(ZoneOffset.UTC)).param("outcome", outcome)
                .param("claim", claim.id()).param("type", type).update();
    }

    private void cancelAll(Claim claim, Instant at) {
        jdbc.sql(CLOSE).param("at", at.atOffset(ZoneOffset.UTC)).param("outcome", "CANCELLED").param("claim", claim.id()).update();
    }

    private boolean exists(UUID claimId, String type, boolean onlyOpen) {
        return jdbc.sql("select exists (select 1 from promise where claim_id = :claim and type = :type and (outcome = 'OPEN' or not :onlyOpen))")
                .param("claim", claimId).param("type", type).param("onlyOpen", onlyOpen).query(Boolean.class).single();
    }
}
