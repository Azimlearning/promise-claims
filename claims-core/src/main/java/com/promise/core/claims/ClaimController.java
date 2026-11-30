package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.NotFound;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    public record ReportClaimRequest(@NotNull UUID policyId, @NotNull LocalDate incidentDate,
                                     @NotBlank @Size(min = 2, max = 200) String location,
                                     @NotBlank @Size(min = 10, max = 4000) String description) {
    }

    private final ReportClaimService reporting;
    private final ClaimRepository claims;
    private final ClaimViews views;

    public ClaimController(ReportClaimService reporting, ClaimRepository claims, ClaimViews views) {
        this.reporting = reporting;
        this.claims = claims;
        this.views = views;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLAIMANT')")
    ClaimView report(@AuthenticationPrincipal Jwt jwt,
                     @RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String key,
                     @Valid @RequestBody ReportClaimRequest r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(reporting.report(user, key, r.policyId(), r.incidentDate(), r.location(), r.description()), user);
    }

    @GetMapping("/{claimId}")
    ClaimView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId) {
        CurrentUser user = CurrentUser.from(jwt);
        return claims.findVisible(claimId, user).map(c -> views.view(c, user)).orElseThrow(NotFound::new);
    }
}
