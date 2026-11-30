package com.promise.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.promise.core.claims.ClaimStatus;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Sends commands over HTTP the way the web app does. */
abstract class LifecycleHttpBase extends LifecycleTestBase {

    static final String REASON = "\"reason\":\"a good reason\"";
    static final String ITEMS = "\"items\":[{\"label\":\"Photos\",\"whyNeeded\":\"To see the damage\"},"
            + "{\"label\":\"Police report\",\"whyNeeded\":\"To confirm the date\"}]";

    /** Sends the latest version and a little later than the last command. */
    HttpResponse<String> act(String who, UUID claimId, String path, String... fields) throws Exception {
        clock.set(clock.fixed().plus(Duration.ofSeconds(1)));
        return act(who, claimId, path, version(claimId), fields);
    }

    HttpResponse<String> act(String who, UUID claimId, String path, int version, String... fields) throws Exception {
        return post("/api/claims/" + claimId + "/" + path, token(who), null, body(version, fields));
    }

    JsonNode ok(HttpResponse<String> r) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
        return read(r);
    }

    void refused(HttpResponse<String> r, int status, String code) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(status);
        assertThat(read(r).get("code").asString()).isEqualTo(code);
    }

    static String body(int version, String... fields) {
        StringBuilder b = new StringBuilder("{\"expectedVersion\":" + version);
        for (String f : fields) {
            b.append(',').append(f);
        }
        return b.append('}').toString();
    }

    static String amount(String value) {
        return "\"amount\":\"" + value + "\"";
    }

    static String answers(UUID... items) {
        StringBuilder b = new StringBuilder();
        for (UUID item : items) {
            b.append(b.isEmpty() ? "" : ",").append("{\"itemId\":\"").append(item).append("\",\"answer\":\"Attached\"}");
        }
        return "\"answers\":[" + b + "]";
    }

    /** Assessed and ready for an offer. */
    UUID assessed() throws Exception {
        UUID id = underReview();
        ok(act("omar", id, "documents-complete"));
        ok(act("omar", id, "assessment", amount("4200.00"), REASON));
        return id;
    }

    /** Assessed, with a reserve the officer could not set alone. */
    UUID assessedWithReserve(String reserve) throws Exception {
        UUID id = assessed();
        change(id, "RESERVE_CHANGED", c -> c.withReserve(new BigDecimal(reserve)));
        return id;
    }

    /** A claim of Omar's in the given state, with everything a legal command needs. */
    UUID inState(ClaimStatus status) throws Exception {
        if (status == ClaimStatus.REPORTED) {
            return reported();
        }
        UUID id = assessed();
        switch (status) {
            case INFO_REQUESTED -> ok(act("omar", id, "info-requests", REASON, ITEMS));
            case PENDING_APPROVAL -> {
                change(id, "RESERVE_CHANGED", c -> c.withReserve(new BigDecimal("20000.00")));
                ok(act("omar", id, "offers", amount("15000.00"), REASON));
            }
            case OFFERED, ACCEPTED, SETTLED -> {
                ok(act("omar", id, "offers", amount("4200.00"), REASON));
                if (status != ClaimStatus.OFFERED) {
                    ok(act("aina", id, "offer-decision", "\"accepted\":true"));
                }
                if (status == ClaimStatus.SETTLED) {
                    ok(act("omar", id, "payment"));
                }
            }
            case REJECTED -> ok(act("omar", id, "rejection", REASON));
            case WITHDRAWN -> ok(act("aina", id, "withdrawal", REASON));
            default -> { }
        }
        assertThat(status(id)).isEqualTo(status.name());
        return id;
    }

    UUID[] items(UUID claimId) {
        return jdbc.sql("select id from info_item where claim_id = ? order by requested_at, position").param(claimId)
                .query(UUID.class).list().toArray(UUID[]::new);
    }
}
