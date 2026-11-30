package com.promise.core.assignment;

import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.ClaimView;
import com.promise.core.claims.ClaimView.Money;
import com.promise.core.claims.ClaimViews;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AssignmentController {

    record Acceptance(@NotNull @Min(1) Integer expectedVersion) {
    }

    record Decline(@NotNull @Min(1) Integer expectedVersion, @NotBlank @Size(min = 3, max = 1000) String reason) {
    }

    record Reassignment(@NotNull @Min(1) Integer expectedVersion, @NotNull UUID officerId,
                        @NotBlank @Size(min = 3, max = 1000) String reason) {
    }

    record Officer(UUID officerId, String displayName, List<String> lines, Money authorityLimit) {
    }

    private final AssignmentService assignment;
    private final QueueReader queue;
    private final ClaimViews views;
    private final AssignmentRepository repository;

    AssignmentController(AssignmentService assignment, QueueReader queue, ClaimViews views, AssignmentRepository repository) {
        this.assignment = assignment;
        this.queue = queue;
        this.views = views;
        this.repository = repository;
    }

    /** Only the manager's own market, the same rule the reassignment itself enforces. */
    @GetMapping("/api/officers")
    @PreAuthorize("hasRole('MANAGER')")
    List<Officer> officers(@AuthenticationPrincipal Jwt jwt) {
        return repository.officersFor(CurrentUser.from(jwt).market());
    }

    @GetMapping("/api/queue")
    @PreAuthorize("hasRole('OFFICER')")
    List<QueueReader.QueueItem> queue(@AuthenticationPrincipal Jwt jwt) {
        return queue.queueOf(CurrentUser.from(jwt));
    }

    @PostMapping("/api/claims/{claimId}/assignment/acceptance")
    @PreAuthorize("hasRole('OFFICER')")
    ClaimView accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody Acceptance r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(assignment.accept(claimId, user, r.expectedVersion()), user);
    }

    @PostMapping("/api/claims/{claimId}/assignment/decline")
    @PreAuthorize("hasRole('OFFICER')")
    ClaimView decline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody Decline r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(assignment.decline(claimId, user, r.expectedVersion(), r.reason()), user);
    }

    @PostMapping("/api/claims/{claimId}/reassignment")
    @PreAuthorize("hasRole('MANAGER')")
    ClaimView reassign(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID claimId, @Valid @RequestBody Reassignment r) {
        CurrentUser user = CurrentUser.from(jwt);
        return views.view(assignment.reassign(claimId, user, r.expectedVersion(), r.officerId(), r.reason()), user);
    }
}
