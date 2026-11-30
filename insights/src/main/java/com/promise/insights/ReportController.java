package com.promise.insights;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Managers only (see SecurityConfig). The market always comes from the token, never from the request. */
@RestController
@RequestMapping("/api/insights")
public class ReportController {

    private final Reports reports;

    public ReportController(Reports reports) {
        this.reports = reports;
    }

    @GetMapping("/exposure")
    Reports.Exposure exposure(@AuthenticationPrincipal Jwt jwt) {
        return reports.exposure(market(jwt));
    }

    @GetMapping("/workload")
    Reports.Workload workload(@AuthenticationPrincipal Jwt jwt) {
        return reports.workload(market(jwt));
    }

    @GetMapping("/promises-at-risk")
    Reports.Risk promisesAtRisk(@AuthenticationPrincipal Jwt jwt,
                                @RequestParam(defaultValue = "3") @Min(0) @Max(60) int withinDays) {
        return reports.promisesAtRisk(market(jwt), withinDays);
    }

    private static String market(Jwt jwt) {
        return jwt.getClaimAsString("market");
    }
}
