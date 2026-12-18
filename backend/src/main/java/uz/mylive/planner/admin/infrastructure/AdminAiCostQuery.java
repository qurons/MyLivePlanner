package uz.mylive.planner.admin.infrastructure;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Read-only aggregate of AI usage and cost per user, for the admin console. Plain SQL over
 * {@code ai_usage} (left-joined to {@code users} for the email) so the admin module needs no
 * write access to, or entity types from, the AI or identity modules.
 */
@Component
public class AdminAiCostQuery {

    private static final String SQL = """
            SELECT a.user_id                                              AS user_id,
                   u.email                                                AS email,
                   COUNT(*)                                               AS requests,
                   COALESCE(SUM(a.tokens_in), 0)                          AS total_tokens_in,
                   COALESCE(SUM(a.tokens_out), 0)                         AS total_tokens_out,
                   COALESCE(SUM(a.cost_usd), 0)                           AS total_cost_usd,
                   SUM(CASE WHEN a.outcome <> 'SUCCESS' THEN 1 ELSE 0 END) AS failed,
                   MAX(a.created_at)                                      AS last_used_at
              FROM ai_usage a
              LEFT JOIN users u ON u.id = a.user_id
             WHERE a.created_at >= :since
             GROUP BY a.user_id, u.email
             ORDER BY total_cost_usd DESC, requests DESC, a.user_id
             LIMIT :limit
            """;

    public record UserCost(UUID userId, String email, long requests, long tokensIn, long tokensOut,
                           BigDecimal costUsd, long failed, Instant lastUsedAt) {}

    private final NamedParameterJdbcTemplate jdbc;

    public AdminAiCostQuery(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Users with AI usage since {@code since}, most expensive first, at most {@code limit} rows. */
    public List<UserCost> costsByUser(Instant since, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .addValue("limit", limit);
        return jdbc.query(SQL, params, (rs, i) -> {
            Timestamp last = rs.getTimestamp("last_used_at");
            return new UserCost(
                    rs.getObject("user_id", UUID.class),
                    rs.getString("email"),
                    rs.getLong("requests"),
                    rs.getLong("total_tokens_in"),
                    rs.getLong("total_tokens_out"),
                    rs.getBigDecimal("total_cost_usd"),
                    rs.getLong("failed"),
                    last == null ? null : last.toInstant());
        });
    }
}
