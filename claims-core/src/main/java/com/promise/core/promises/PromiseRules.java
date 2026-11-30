package com.promise.core.promises;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Finds the rule in force when a promise opens, and works out the due time from it. */
@Component
class PromiseRules {

    record Terms(String ruleId, int ruleVersion, String source, Instant dueAt) {
    }

    private record Rule(String id, int version, int workingDays, String source) {
    }

    private final JdbcClient jdbc;

    PromiseRules(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Terms termsFor(String market, String line, String type, Instant openedAt) {
        ZoneId zone = ZoneId.of(jdbc.sql("select time_zone from market where code = :market")
                .param("market", market).query(String.class).single());
        LocalDate today = LocalDate.ofInstant(openedAt, zone);
        Rule rule = jdbc.sql("""
                        select id, version, working_days, source from promise_rule
                        where market = :market and line = :line and type = :type and effective_from <= :today
                        order by effective_from desc, version desc limit 1
                        """)
                .param("market", market).param("line", line).param("type", type).param("today", today)
                .query(Rule.class).optional()
                .orElseThrow(() -> new IllegalStateException("No " + type + " rule for " + market + " " + line + " on " + today));
        Set<LocalDate> holidays = new HashSet<>(jdbc.sql("select day from market_holiday where market = :market and day > :today")
                .param("market", market).param("today", today).query(LocalDate.class).list());
        return new Terms(rule.id(), rule.version(), rule.source(),
                WorkingDays.dueAt(openedAt, rule.workingDays(), zone, holidays));
    }
}
