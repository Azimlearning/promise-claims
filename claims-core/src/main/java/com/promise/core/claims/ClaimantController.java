package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimRequests.WithReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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
@PreAuthorize("hasRole('CLAIMANT')")
public class ClaimantController {

    public record InfoAnswers(@NotNull @Min(1) Integer expectedVersion, @NotEmpty List<@NotNull @Valid InfoAnswer> answers) {
    }

    public record InfoAnswer(@NotNull UUID itemId, @NotBlank @Size(max = 2000) String answer) {
    }

    public record OfferDecision(@NotNull @Min(1) Integer expectedVersion, @NotNull Boolean accepted, @Size(max = 1000) String reason) {
    }

    private final ClaimantActions actions;
    private final ClaimViews views;

    ClaimantController(ClaimantActions actions, ClaimViews views) {
        this.actions = actions;
        this.views = views;
    }

    @PostMapping("/withdrawal")
    ClaimView withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody WithReason r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(actions.withdraw(claimId, user, r.expectedVersion(), r.reason()), user);
    }

    @PostMapping("/info-responses")
    ClaimView answer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody InfoAnswers r) {
        CurrentUser user = CurrentUser.from(jwt);
        List<InfoItems.Answer> answers = r.answers().stream().map(a -> new InfoItems.Answer(a.itemId(), a.answer())).toList();
        return views.view(actions.answer(claimId, user, r.expectedVersion(), answers), user);
    }

    @PostMapping("/offer-decision")
    ClaimView decideOffer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody OfferDecision r) {
        CurrentUser user = CurrentUser.from(jwt);
        Claim after = r.accepted()
                ? actions.acceptOffer(claimId, user, r.expectedVersion())
                : actions.declineOffer(claimId, user, r.expectedVersion(), r.reason());
        return views.view(after, user);
    }
}
