package com.promise.core.claims;

import com.promise.core.web.ApiExceptions.Conflict;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The checklist of things asked of the claimant. */
@Repository
class InfoItems {

    record Asked(String label, String whyNeeded) {
    }

    record Answer(UUID itemId, String answer) {
    }

    private final JdbcClient jdbc;

    InfoItems(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void ask(UUID claimId, UUID officerId, List<Asked> items, Instant at) {
        int position = 0;
        for (Asked item : items) {
            jdbc.sql("""
                            insert into info_item (id, claim_id, position, label, why_needed, requested_by, requested_at)
                            values (:id, :claim, :position, :label, :why, :officer, :at)
                            """)
                    .param("id", UUID.randomUUID()).param("claim", claimId).param("position", position++)
                    .param("label", item.label()).param("why", item.whyNeeded()).param("officer", officerId)
                    .param("at", ClaimRepository.utc(at)).update();
        }
    }

    Set<UUID> unanswered(UUID claimId) {
        return new HashSet<>(jdbc.sql("select id from info_item where claim_id = :claim and answer is null")
                .param("claim", claimId).query(UUID.class).list());
    }

    void answer(UUID claimId, List<Answer> answers, Instant at) {
        for (Answer a : answers) {
            int saved = jdbc.sql("""
                            update info_item set answer = :answer, answered_at = :at
                            where id = :id and claim_id = :claim and answer is null
                            """)
                    .param("answer", a.answer()).param("at", ClaimRepository.utc(at)).param("id", a.itemId())
                    .param("claim", claimId).update();
            if (saved == 0) {
                throw new Conflict("This item was answered already. Reload the claim.");
            }
        }
    }

    List<ClaimView.InfoItem> forClaim(UUID claimId) {
        return jdbc.sql("""
                        select id as item_id, label, why_needed, answer from info_item
                        where claim_id = :claim order by requested_at, position
                        """)
                .param("claim", claimId).query(ClaimView.InfoItem.class).list();
    }
}
