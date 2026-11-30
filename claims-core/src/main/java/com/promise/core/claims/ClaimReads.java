package com.promise.core.claims;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimView.Money;
import com.promise.core.web.ApiExceptions.NotFound;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads: the claim list, a claim's timeline and the claimant's policies. */
@Repository
class ClaimReads {

    record Page(List<ClaimView> items, int page, int size, long total) {
    }

    /** actorName is left out of the JSON when there is none, as the contract has it as an optional string. */
    record TimelineEntry(Instant at, String action, @JsonInclude(JsonInclude.Include.NON_NULL) String actorName,
                         String fromStatus, String toStatus, String reason) {
    }

    record PolicyView(UUID policyId, String policyNumber, String line, String market, LocalDate coverFrom,
                      LocalDate coverTo, Money limit) {
    }

    /**
     * What a claimant may see. A list of what is allowed, so a new action stays hidden until someone decides.
     * Reserve changes, requests for approval and refusals are internal.
     */
    private static final Set<String> CLAIMANT_SEES = Set.of("CLAIM_REPORTED", "ASSIGNMENT_ACCEPTED", "REASSIGNED",
            "INFO_REQUESTED", "INFO_ANSWERED", "DOCUMENTS_COMPLETE", "ASSESSMENT_RECORDED", "STATUS_UPDATE_RECORDED",
            "OFFER_MADE", "OFFER_APPROVED", "OFFER_ACCEPTED", "OFFER_DECLINED", "CLAIM_REJECTED", "PAYMENT_RECORDED",
            "CLAIM_WITHDRAWN");
    /** Written by staff for staff, so the claimant sees the step but not the reason. */
    private static final Set<String> REASON_IS_INTERNAL = Set.of("ASSIGNMENT_ACCEPTED", "REASSIGNED", "ASSESSMENT_RECORDED");

    private final JdbcClient jdbc;
    private final ClaimRepository claims;
    private final ClaimViews views;

    ClaimReads(JdbcClient jdbc, ClaimRepository claims, ClaimViews views) {
        this.jdbc = jdbc;
        this.claims = claims;
        this.views = views;
    }

    /** Newest first. Claimants see their own claims; staff see their market. */
    Page list(CurrentUser user, ClaimStatus status, int page, int size) {
        Map<String, Object> params = new HashMap<>();
        String where = user.isClaimant() ? " where claimant_id = :user" : " where market = :market";
        params.put(user.isClaimant() ? "user" : "market", user.isClaimant() ? user.id() : user.market());
        if (status != null) {
            where += " and status = :status";
            params.put("status", status.name());
        }
        long total = jdbc.sql("select count(*) from claim" + where).params(params).query(Long.class).single();
        params.put("size", size);
        params.put("offset", (long) page * size);
        List<UUID> ids = jdbc.sql("select id from claim" + where + " order by reported_at desc, id limit :size offset :offset")
                .params(params).query(UUID.class).list();
        List<ClaimView> items = ids.stream().map(id -> claims.findVisible(id, user)).flatMap(Optional::stream)
                .map(c -> views.view(c, user)).toList();
        return new Page(items, page, size, total);
    }

    List<TimelineEntry> timeline(UUID claimId, CurrentUser user) {
        claims.findVisible(claimId, user).orElseThrow(NotFound::new);
        List<TimelineEntry> all = jdbc.sql("""
                        select a.created_at, a.action, u.display_name, a.from_status, a.to_status, a.reason
                        from audit_entry a left join app_user u on u.id = a.actor_id
                        where a.claim_id = :claim order by a.claim_version
                        """)
                .param("claim", claimId).query(ClaimReads::timelineEntry).list();
        if (!user.isClaimant()) {
            return all;
        }
        return all.stream().filter(e -> CLAIMANT_SEES.contains(e.action())).map(ClaimReads::forClaimant).toList();
    }

    List<PolicyView> policies(CurrentUser user) {
        return jdbc.sql("select * from policy where holder_id = :holder order by policy_number")
                .param("holder", user.id()).query(ClaimReads::policy).list();
    }

    private static TimelineEntry forClaimant(TimelineEntry e) {
        if (e.action().equals("OFFER_APPROVED")) {
            // The approval is internal (D-28): the claimant learns the offer is ready, not who approved it or why.
            return new TimelineEntry(e.at(), "OFFER_READY", null, e.fromStatus(), e.toStatus(), null);
        }
        return REASON_IS_INTERNAL.contains(e.action())
                ? new TimelineEntry(e.at(), e.action(), e.actorName(), e.fromStatus(), e.toStatus(), null) : e;
    }

    private static TimelineEntry timelineEntry(ResultSet rs, int row) throws SQLException {
        return new TimelineEntry(rs.getObject("created_at", OffsetDateTime.class).toInstant(), rs.getString("action"),
                rs.getString("display_name"), rs.getString("from_status"), rs.getString("to_status"), rs.getString("reason"));
    }

    private static PolicyView policy(ResultSet rs, int row) throws SQLException {
        return new PolicyView(rs.getObject("id", UUID.class), rs.getString("policy_number"), rs.getString("line"),
                rs.getString("market"), rs.getObject("cover_from", LocalDate.class), rs.getObject("cover_to", LocalDate.class),
                new Money(ClaimEvent.money(rs.getBigDecimal("limit_amount")), rs.getString("currency")));
    }
}
