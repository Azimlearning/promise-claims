package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Inbox 7: an Idempotency-Key covers the whole report. ReportClaimTest changes only the date;
 * here only the location, or only the description, differs from the first report.
 */
class DuplicateReportTest extends CoreTestBase {

    private static final String YESTERDAY = LocalDate.now().minusDays(1).toString();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Jalan Lain  | Rear bumper hit at a junction",
            "Jalan Test  | Side mirror broken in a car park"})
    void sameKeyWithAnotherLocationOrDescriptionIsRefused(String location, String description) throws Exception {
        String token = login("aina");
        String key = newKey();
        assertThat(report(token, key, ainaPolicy, YESTERDAY).statusCode()).isEqualTo(201);
        long claims = count("claim");

        HttpResponse<String> second = post("/api/claims", token, key, """
                {"policyId":"%s","incidentDate":"%s","location":"%s","description":"%s"}
                """.formatted(ainaPolicy, YESTERDAY, location, description));

        assertThat(second.statusCode()).as(second.body()).isEqualTo(422);
        assertThat(read(second).get("code").asString()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(count("claim")).isEqualTo(claims);
    }
}
