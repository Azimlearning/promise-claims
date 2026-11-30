package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ClaimReadController {

    private final ClaimReads reads;

    ClaimReadController(ClaimReads reads) {
        this.reads = reads;
    }

    @GetMapping("/claims")
    ClaimReads.Page list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) ClaimStatus status,
                         @RequestParam(defaultValue = "0") @Min(0) int page,
                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return reads.list(CurrentUser.from(jwt), status, page, size);
    }

    @GetMapping("/claims/{claimId}/timeline")
    List<ClaimReads.TimelineEntry> timeline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId) {
        return reads.timeline(claimId, CurrentUser.from(jwt));
    }

    @GetMapping("/policies")
    @PreAuthorize("hasRole('CLAIMANT')")
    List<ClaimReads.PolicyView> policies(@AuthenticationPrincipal Jwt jwt) {
        return reads.policies(CurrentUser.from(jwt));
    }
}
