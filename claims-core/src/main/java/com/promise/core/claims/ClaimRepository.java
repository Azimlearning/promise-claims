package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClaimRepository {

    private static final String SELECT = """
            select c.*, o.display_name as officer_name
            from claim c left join app_user o on o.id = c.officer_id
            """;

    private final JdbcClient jdbc;

    public ClaimRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Claimants see their own claims; staff see their market. Anything else is not found. */
    public Optional<Claim> findVisible(UUID id, CurrentUser user) {
        String rule = user.isClaimant() ? " and c.claimant_id = :user" : " and c.market = :market";
        var query = jdbc.sql(SELECT + " where c.id = :id" + rule).param("id", id);
        query = user.isClaimant() ? query.param("user", user.id()) : query.param("market", user.market());
        return query.query(ClaimRepository::map).optional();
    }

    Optional<Claim> findById(UUID id) {
        return jdbc.sql(SELECT + " where c.id = :id").param("id", id).query(ClaimRepository::map).optional();
    }

    /** False means someone else changed the claim first. */
    boolean updateIfVersion(Claim c, int expectedVersion) {
        return jdbc.sql("""
                        update claim set version = :version, status = :status, officer_id = :officer,
                            reserve_amount = :reserve, offered_amount = :offered, accepted_amount = :accepted,
                            stage_started_at = :stage, stage_restarts = :restarts, last_restart_reason = :reason
                        where id = :id and version = :expected
                        """)
                .param("version", c.version()).param("status", c.status().name()).param("officer", c.officerId())
                .param("reserve", c.reserveAmount()).param("offered", c.offeredAmount()).param("accepted", c.acceptedAmount())
                .param("stage", utc(c.stageStartedAt())).param("restarts", c.stageRestarts())
                .param("reason", c.lastRestartReason()).param("id", c.id()).param("expected", expectedVersion).update() == 1;
    }

    public String nextNumber(String market) {
        long n = jdbc.sql("select nextval('claim_number_seq')").query(Long.class).single();
        return "CLM-%s-%06d".formatted(market, n);
    }

    public void insert(Claim c) {
        jdbc.sql("""
                        insert into claim (id, claim_number, version, status, policy_id, claimant_id, market, line, currency,
                            incident_date, location, description, reserve_amount, reported_at, stage_started_at, stage_restarts)
                        values (:id, :number, :version, :status, :policy, :claimant, :market, :line, :currency,
                            :incident, :location, :description, :reserve, :reported, :stage, :restarts)
                        """)
                .param("id", c.id()).param("number", c.claimNumber()).param("version", c.version())
                .param("status", c.status().name()).param("policy", c.policyId()).param("claimant", c.claimantId())
                .param("market", c.market()).param("line", c.line()).param("currency", c.currency())
                .param("incident", c.incidentDate()).param("location", c.location())
                .param("description", c.description()).param("reserve", c.reserveAmount())
                .param("reported", utc(c.reportedAt())).param("stage", utc(c.stageStartedAt()))
                .param("restarts", c.stageRestarts()).update();
    }

    static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Claim map(ResultSet rs, int row) throws SQLException {
        return new Claim(rs.getObject("id", UUID.class), rs.getString("claim_number"), rs.getInt("version"),
                ClaimStatus.valueOf(rs.getString("status")), rs.getObject("policy_id", UUID.class),
                rs.getObject("claimant_id", UUID.class), rs.getObject("officer_id", UUID.class),
                rs.getString("officer_name"), rs.getString("market"), rs.getString("line"), rs.getString("currency"),
                rs.getObject("incident_date", LocalDate.class), rs.getString("location"), rs.getString("description"),
                rs.getBigDecimal("reserve_amount"), rs.getBigDecimal("offered_amount"),
                rs.getBigDecimal("accepted_amount"), rs.getObject("reported_at", OffsetDateTime.class).toInstant(),
                rs.getObject("stage_started_at", OffsetDateTime.class).toInstant(), rs.getInt("stage_restarts"),
                rs.getString("last_restart_reason"));
    }
}
