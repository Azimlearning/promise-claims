package com.promise.core.promises;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WorkingDaysTest {

    private static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");
    private static final Set<LocalDate> HOLIDAYS = Set.of(LocalDate.parse("2026-12-25"), LocalDate.parse("2027-01-01"));

    /** Malaysia is 8 hours ahead of UTC, so a day there ends at 15:59:59Z. */
    @ParameterizedTest(name = "{0}: opened {1}, {2} working days, due {3}")
    @CsvSource({
            "the contract example,        2026-12-01T02:00:00Z, 7,  2026-12-10T15:59:59Z",
            "counting starts next day,    2026-12-07T02:00:00Z, 1,  2026-12-08T15:59:59Z",
            "opened a second to midnight, 2026-12-07T15:59:59Z, 1,  2026-12-08T15:59:59Z",
            "opened at local midnight,    2026-12-07T16:00:00Z, 1,  2026-12-09T15:59:59Z",
            "over a weekend,              2026-12-04T02:00:00Z, 1,  2026-12-07T15:59:59Z",
            "opened on a Saturday,        2026-12-05T02:00:00Z, 1,  2026-12-07T15:59:59Z",
            "opened on a Sunday,          2026-12-06T02:00:00Z, 2,  2026-12-08T15:59:59Z",
            "over a holiday and weekend,  2026-12-24T02:00:00Z, 1,  2026-12-28T15:59:59Z",
            "opened on a holiday,         2026-12-25T02:00:00Z, 1,  2026-12-28T15:59:59Z",
            "over a month end,            2026-11-30T02:00:00Z, 3,  2026-12-03T15:59:59Z",
            "over a year end holiday,     2026-12-31T02:00:00Z, 1,  2027-01-04T15:59:59Z",
            "leap day counts,             2028-02-28T02:00:00Z, 1,  2028-02-29T15:59:59Z",
            "two holidays in one count,   2026-12-18T02:00:00Z, 14, 2027-01-11T15:59:59Z"})
    void dueAtTheEndOfTheLastWorkingDay(String name, Instant opened, int days, Instant due) {
        assertThat(WorkingDays.dueAt(opened, days, MALAYSIA, HOLIDAYS)).isEqualTo(due);
    }
}
