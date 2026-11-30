package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimRequests.AmountWithReason;
import com.promise.core.claims.ClaimRequests.VersionOnly;
import com.promise.core.claims.ClaimRequests.WithReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims/{claimId}")
@PreAuthorize("hasRole('OFFICER')")
public class OfficerController {

    public record InfoRequest(@NotNull @Min(1) Integer expectedVersion, @NotBlank @Size(min = 3, max = 1000) String reason,
                              @NotNull @Size(min = 1, max = 20) List<@NotNull @Valid Item> items) {
    }

    public record Item(@NotBlank @Size(min = 2, max = 200) String label, @NotBlank @Size(min = 3, max = 500) String whyNeeded) {
    }

    private final OfficerActions actions;
    private final ClaimViews views;

    OfficerController(OfficerActions actions, ClaimViews views) {
        this.actions = actions;
        this.views = views;
    }

    @PostMapping("/info-requests")
    ClaimView requestInfo(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody InfoRequest r) {
        CurrentUser user = CurrentUser.from(jwt);
        List<InfoItems.Asked> asked = r.items().stream().map(i -> new InfoItems.Asked(i.label(), i.whyNeeded())).toList();
        return views.view(actions.requestInfo(claimId, user, r.expectedVersion(), r.reason(), asked), user);
    }

    @PostMapping("/documents-complete")
    ClaimView documentsComplete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody VersionOnly r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.documentsComplete(claimId, user, r.expectedVersion()), user);
    }

    @PostMapping("/assessment")
    ClaimView assess(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody AmountWithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.assess(claimId, user, r.expectedVersion(), r.money(), r.reason()), user);
    }

    @PostMapping("/status-updates")
    ClaimView updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody WithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.updateStatus(claimId, user, r.expectedVersion(), r.reason()), user);
    }

    @PostMapping("/rejection")
    ClaimView reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody WithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.reject(claimId, user, r.expectedVersion(), r.reason()), user);
    }

    @PostMapping("/payment")
    ClaimView pay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody VersionOnly r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.pay(claimId, user, r.expectedVersion()), user);
    }
}
