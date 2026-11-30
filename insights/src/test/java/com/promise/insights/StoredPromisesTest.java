package com.promise.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.node.ObjectNode;

class StoredPromisesTest extends InsightsTestBase {

    @Autowired
    ClaimViewRepository views;
    @Autowired
    TransactionTemplate transaction;

    @Test
    void aNewerEventReplacesAllPromisesAndOnlyOpenOnesAreKept() throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode first = claimEvent(id, 1);
        ObjectNode acknowledge = promise(first, "ACKNOWLEDGE", "INSURER", NOW);
        ObjectNode assess = promise(first, "ASSESS", "INSURER", NOW);
        send(first);
        ObjectNode second = claimEvent(id, 2);
        claim(second).withArray("promises").add(close(acknowledge.deepCopy())).add(assess.deepCopy());
        promise(second, "DECIDE", "INSURER", NOW);
        send(second);
        awaitHandled();
        assertThat(stored(id)).containsExactly("ASSESS", "DECIDE");
    }

    @Test
    void missedPromisesAreKeptAsMissedAndOtherClosedOnesAreDropped() throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode e = claimEvent(id, 1);
        promise(e, "ASSESS", "INSURER", NOW);
        miss(promise(e, "DECIDE", "INSURER", NOW.minusSeconds(60)));
        miss(promise(e, "PROVIDE_INFO", "CLAIMANT", NOW.minusSeconds(60)));
        close(promise(e, "ACKNOWLEDGE", "INSURER", NOW));
        cancel(promise(e, "STATUS_UPDATE", "INSURER", NOW.plusSeconds(60)));
        send(e);
        awaitHandled();
        assertThat(jdbc.sql("select type || ' missed=' || missed from promise_view where claim_id = ? order by type")
                .param(id).query(String.class).list())
                .containsExactly("ASSESS missed=false", "DECIDE missed=true", "PROVIDE_INFO missed=true");
    }

    @Test
    void anEventThatIsNotNewerLeavesThePromisesAlone() throws Exception {
        UUID id = UUID.randomUUID();
        send(withPromise(id, 2, "PAY"));
        send(withPromise(id, 2, "ASSESS"));
        send(withPromise(id, 1, "ACKNOWLEDGE"));
        awaitHandled();
        assertThat(stored(id)).containsExactly("PAY");
    }

    @Test
    void ifAPromiseCannotBeStoredTheClaimIsNotStoredEither() throws Exception {
        UUID id = UUID.randomUUID();
        views.applyIfNewer(read(withPromise(id, 1, "ACKNOWLEDGE")));
        ObjectNode bad = claimEvent(id, 2);
        promise(bad, "ASSESS", "INSURER", NOW);
        promise(bad, "T".repeat(31), "INSURER", NOW);
        assertThatThrownBy(() -> views.applyIfNewer(read(bad))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(version(id)).isEqualTo(1);
        assertThat(stored(id)).containsExactly("ACKNOWLEDGE");
    }

    /** The first call holds its transaction open, so the second really does arrive while the first is unfinished. */
    @ParameterizedTest
    @CsvSource({"2, 3", "3, 2"})
    void twoEventsAtOnceLeaveOnlyTheNewerOne(int firstVersion, int secondVersion) throws Exception {
        for (boolean known : List.of(true, false)) {
            UUID id = UUID.randomUUID();
            if (known) {
                views.applyIfNewer(read(withPromise(id, 1, "V1")));
            }
            CompletableFuture<Boolean> second = transaction.execute(status -> {
                views.applyIfNewer(read(withPromise(id, firstVersion, "V" + firstVersion)));
                var running = CompletableFuture.supplyAsync(() -> views.applyIfNewer(read(withPromise(id, secondVersion, "V" + secondVersion))));
                assertThatThrownBy(() -> running.get(700, TimeUnit.MILLISECONDS)).as("must wait").isInstanceOf(TimeoutException.class);
                return running;
            });
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(secondVersion == 3);
            assertThat(version(id)).isEqualTo(3);
            assertThat(stored(id)).containsExactly("V3");
        }
    }

    @Test
    void missingOrNullPromisesAreParked() throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode missing = claimEvent(id, 2);
        claim(missing).remove("promises");
        ObjectNode isNull = claimEvent(id, 3);
        claim(isNull).putNull("promises");
        ObjectNode notAList = claimEvent(id, 4);
        claim(notAList).put("promises", "none");
        ObjectNode nullItem = claimEvent(id, 5);
        claim(nullItem).withArray("promises").addNull();
        for (ObjectNode bad : List.of(missing, isNull, notAList, nullItem)) {
            send(bad);
        }
        send(claimEvent(id, 1));
        awaitHandled();
        assertThat(parked(id)).containsExactly(missing.toString(), isNull.toString(), notAList.toString(), nullItem.toString());
        assertThat(version(id)).as("the next message still worked").isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"promiseId", "type", "dueAt", "owedBy"})
    void aPromiseWithoutWhatReportsNeedIsParked(String field) throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode missing = withPromise(id, 2, "PAY");
        ((ObjectNode) missing.at("/claim/promises/0")).remove(field);
        ObjectNode isNull = withPromise(id, 3, "PAY");
        ((ObjectNode) isNull.at("/claim/promises/0")).putNull(field);
        ObjectNode closedToo = withPromise(id, 4, "PAY");
        close((ObjectNode) closedToo.at("/claim/promises/0")).remove(field);
        send(missing);
        send(isNull);
        send(closedToo);
        send(withPromise(id, 1, "ASSESS"));
        awaitHandled();
        assertThat(parked(id)).containsExactly(missing.toString(), isNull.toString(), closedToo.toString());
        assertThat(version(id)).isEqualTo(1);
        assertThat(stored(id)).containsExactly("ASSESS");
    }

    @Test
    void unknownExtraFieldsAreIgnored() throws Exception {
        UUID id = UUID.randomUUID();
        ObjectNode e = withPromise(id, 1, "PAY");
        e.put("new", 1);
        claim(e).putObject("new").put("a", 1);
        ((ObjectNode) e.at("/claim/promises/0")).putArray("new").add("a");
        send(e);
        awaitHandled();
        assertThat(stored(id)).containsExactly("PAY");
        assertThat(parked(id)).isEmpty();
    }

    private ObjectNode claimEvent(UUID id, int version) {
        try {
            return event(id, version, "10.00", "MY", "MYR", "UNDER_REVIEW");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private ObjectNode withPromise(UUID id, int version, String type) {
        ObjectNode e = claimEvent(id, version);
        promise(e, type, "INSURER", NOW);
        return e;
    }

    private ClaimEvent read(ObjectNode e) {
        return json.treeToValue(e, ClaimEvent.class);
    }

    private int version(UUID id) {
        return jdbc.sql("select version from claim_view where claim_id = ?").param(id).query(Integer.class).single();
    }

    private List<String> stored(UUID id) {
        return jdbc.sql("select type from promise_view where claim_id = ? order by type").param(id).query(String.class).list();
    }
}
