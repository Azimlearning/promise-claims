package com.promise.insights;

import java.time.Instant;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExposureController {

    public record ExposureReport(Instant asOf, List<ClaimViewRepository.ExposureRow> rows) {
    }

    private final ClaimViewRepository views;

    public ExposureController(ClaimViewRepository views) {
        this.views = views;
    }

    @GetMapping("/api/insights/exposure")
    @PreAuthorize("hasRole('MANAGER')")
    ExposureReport exposure(@AuthenticationPrincipal Jwt jwt) {
        String market = jwt.getClaimAsString("market");
        return new ExposureReport(views.newest(market), views.exposure(market));
    }
}
