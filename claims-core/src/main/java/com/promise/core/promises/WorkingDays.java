package com.promise.core.promises;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/** Turns "within n working days" into the moment a promise is due. */
final class WorkingDays {

    private WorkingDays() {
    }

    /** Counting starts the day after opening. Due at the last second of the final working day, in the market's time. */
    static Instant dueAt(Instant openedAt, int workingDays, ZoneId zone, Set<LocalDate> holidays) {
        LocalDate day = LocalDate.ofInstant(openedAt, zone);
        int counted = 0;
        while (counted < workingDays) {
            day = day.plusDays(1);
            if (isWorkingDay(day, holidays)) {
                counted++;
            }
        }
        return day.atTime(23, 59, 59).atZone(zone).toInstant();
    }

    private static boolean isWorkingDay(LocalDate day, Set<LocalDate> holidays) {
        return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY && !holidays.contains(day);
    }
}
