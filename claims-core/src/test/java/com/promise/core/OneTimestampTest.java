package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Panel question 15: one command has one timestamp. The clock here moves a second forward every time it is read,
 * so any write that reads the clock a second time shows up as a different time.
 */
class OneTimestampTest extends LifecycleHttpBase {

    @Test
    void askingAnsweringAndAssessingEachWriteOneTime() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "documents-complete"));
        signInFirst("omar", "aina");
        clock.tickOnEveryRead(Duration.ofSeconds(1));

        ok(act("omar", id, "info-requests", REASON, ITEMS));
        assertThat(writtenAt(id, "select requested_at from info_item where claim_id = :claim",
                "select opened_at from promise where claim_id = :claim and type in ('CHASE_INFO', 'PROVIDE_INFO')",
                "select closed_at from promise where claim_id = :claim and type = 'ASSESS'")).hasSize(1);

        ok(act("aina", id, "info-responses", answers(items(id))));
        assertThat(writtenAt(id, "select answered_at from info_item where claim_id = :claim",
                "select stage_started_at from claim where id = :claim",
                "select max(opened_at) from promise where claim_id = :claim and type = 'ASSESS'")).hasSize(1);

        ok(act("omar", id, "assessment", amount("4200.00"), REASON));
        assertThat(writtenAt(id, "select created_at from assessment where claim_id = :claim",
                "select opened_at from promise where claim_id = :claim and type = 'DECIDE'")).hasSize(1);
    }

    @Test
    void anOfferAReserveAndTheirApprovalsEachWriteOneTime() throws Exception {
        UUID id = assessedWithReserve("20000.00");
        signInFirst("omar", "mei");
        clock.tickOnEveryRead(Duration.ofSeconds(1));

        ok(act("omar", id, "offers", amount("15000.00"), REASON));
        assertThat(writtenAt(id, "select created_at from offer_entry where claim_id = :claim",
                "select requested_at from approval where claim_id = :claim and subject = 'SETTLEMENT'")).hasSize(1);

        ok(act("omar", id, "reserve", amount("30000.00"), REASON));
        assertThat(writtenAt(id, "select requested_at from approval where claim_id = :claim and subject = 'RESERVE'")).hasSize(1);

        UUID approval = jdbc.sql("select id from approval where claim_id = ? and subject = 'RESERVE'").param(id).query(UUID.class).single();
        ok(post("/api/approvals/" + approval + "/decision", token("mei"), null, body(version(id), "\"approved\":true", REASON)));
        assertThat(writtenAt(id, "select decided_at from approval where claim_id = :claim and subject = 'RESERVE'",
                "select max(created_at) from reserve_entry where claim_id = :claim")).hasSize(1);
    }

    private void signInFirst(String... names) throws Exception {
        for (String name : names) {
            token(name);
        }
    }

    /** Every time written by the claim's latest command: its audit row, its event and the given columns. */
    private Set<Instant> writtenAt(UUID claimId, String... queries) {
        int version = version(claimId);
        Set<Instant> times = new TreeSet<>();
        times.addAll(read("select created_at from audit_entry where claim_id = :claim and claim_version = " + version, claimId));
        times.addAll(read("select created_at from outbox where claim_id = :claim and claim_version = " + version, claimId));
        for (String query : queries) {
            times.addAll(read(query, claimId));
        }
        return times;
    }

    private Set<Instant> read(String query, UUID claimId) {
        Set<Instant> found = new TreeSet<>(jdbc.sql(query).param("claim", claimId)
                .query((rs, n) -> rs.getObject(1, OffsetDateTime.class).toInstant()).list());
        assertThat(found).as(query).isNotEmpty();
        return found;
    }
}
