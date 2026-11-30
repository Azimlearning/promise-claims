package com.promise.core.approvals;

import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimRequests.AmountWithReason;
import com.promise.core.claims.ClaimView;
import com.promise.core.claims.ClaimViews;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Reserve and offer, and the manager's decision when they are above the officer's limit. */
@RestController
@RequestMapping("/api")
public class ApprovalController {

    public record ApprovalDecision(@NotNull @Min(1) Integer expectedVersion, @NotNull Boolean approved, @Size(max = 1000) String reason) {
    }

    private final MoneyActions money;
    private final ApprovalDecisions decisions;
    private final Approvals approvals;
    private final ClaimViews views;

    ApprovalController(MoneyActions money, ApprovalDecisions decisions, Approvals approvals, ClaimViews views) {
        this.money = money;
        this.decisions = decisions;
        this.approvals = approvals;
        this.views = views;
    }

    @PostMapping("/claims/{claimId}/reserve")
    @PreAuthorize("hasRole('OFFICER')")
    ClaimView changeReserve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody AmountWithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(money.changeReserve(claimId, user, r.expectedVersion(), r.money(), r.reason()), user);
    }

    @PostMapping("/claims/{claimId}/offers")
    @PreAuthorize("hasRole('OFFICER')")
    ClaimView makeOffer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody AmountWithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(money.makeOffer(claimId, user, r.expectedVersion(), r.money(), r.reason()), user);
    }

    @GetMapping("/approvals")
    @PreAuthorize("hasRole('MANAGER')")
    List<Approvals.ApprovalView> pending(@AuthenticationPrincipal Jwt jwt) {
        return approvals.pendingIn(CurrentUser.from(jwt).market());
    }

    @PostMapping("/approvals/{approvalId}/decision")
    @PreAuthorize("hasRole('MANAGER')")
    ClaimView decide(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID approvalId, @Valid @RequestBody ApprovalDecision r) {
        CurrentUser manager = CurrentUser.from(jwt);
        return views.view(decisions.decide(approvalId, manager, r.expectedVersion(), r.approved(), r.reason()), manager);
    }
}
