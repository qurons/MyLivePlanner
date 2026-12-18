package uz.mylive.planner.admin.infrastructure;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Read-only per-user push delivery overview for the admin console.
 *
 * <p>Reads {@code users}, {@code user_devices} and {@code notification_jobs} with plain,
 * parameterized SQL that runs on PostgreSQL and on the H2 (PostgreSQL mode) test database.
 * It never selects {@code fcm_token} itself, only whether one is present.
 *
 * <p>"Last push" is the user's latest job whose {@code send_at} is not in the future; job statuses
 * are the ones {@code NotificationDispatcher} writes (PENDING, SENT, FAILED, SKIPPED).
 */
@Component
public class AdminPushStatusQuery {

    public static final String STATUS_SENT = "SENT";
    public static final String STATUS_FAILED = "FAILED";
    private static final Duration WINDOW = Duration.ofDays(7);

    public record UserPushStatus(UUID userId, String email, long devices, long devicesWithToken,
                                 List<String> platforms, Instant lastSeenAt, String lastPushStatus,
                                 Instant lastPushAt, long sentLast7d, long failedLast7d) {}

    private final NamedParameterJdbcTemplate jdbc;

    public AdminPushStatusQuery(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Row(UUID userId, String email, long devices, long devicesWithToken, Instant lastSeenAt,
                       Instant lastPushAt, long sent, long failed) {}

    @Transactional(readOnly = true)
    public List<UserPushStatus> list(String emailContains, int limit, Instant now) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("now", Timestamp.from(now))
                .addValue("since", Timestamp.from(now.minus(WINDOW)))
                .addValue("sent", STATUS_SENT)
                .addValue("failed", STATUS_FAILED)
                .addValue("limit", limit);
        String filter = "";
        if (emailContains != null && !emailContains.isBlank()) {
            filter = " WHERE LOWER(u.email) LIKE :q ESCAPE '\\'";
            p.addValue("q", "%" + escapeLike(emailContains.trim().toLowerCase()) + "%");
        }
        String sql = """
                SELECT u.id AS user_id, u.email AS email,
                       COALESCE(d.devices, 0) AS devices, COALESCE(d.with_token, 0) AS with_token,
                       d.last_seen_at AS last_seen_at, j.last_push_at AS last_push_at,
                       COALESCE(j.sent, 0) AS sent, COALESCE(j.failed, 0) AS failed
                FROM (SELECT user_id FROM user_devices WHERE deleted_at IS NULL
                      UNION
                      SELECT user_id FROM notification_jobs) ids
                JOIN users u ON u.id = ids.user_id
                LEFT JOIN (SELECT user_id, COUNT(*) AS devices,
                                  SUM(CASE WHEN fcm_token IS NOT NULL AND fcm_token <> '' THEN 1 ELSE 0 END) AS with_token,
                                  MAX(last_seen_at) AS last_seen_at
                           FROM user_devices WHERE deleted_at IS NULL GROUP BY user_id) d ON d.user_id = u.id
                LEFT JOIN (SELECT user_id,
                                  MAX(CASE WHEN send_at <= :now THEN send_at END) AS last_push_at,
                                  SUM(CASE WHEN status = :sent AND send_at >= :since AND send_at <= :now THEN 1 ELSE 0 END) AS sent,
                                  SUM(CASE WHEN status = :failed AND send_at >= :since AND send_at <= :now THEN 1 ELSE 0 END) AS failed
                           FROM notification_jobs GROUP BY user_id) j ON j.user_id = u.id
                """ + filter + """

                ORDER BY CASE WHEN j.last_push_at IS NULL THEN 1 ELSE 0 END, j.last_push_at DESC, u.id
                LIMIT :limit
                """;
        List<Row> rows = jdbc.query(sql, p, (rs, i) -> new Row(
                rs.getObject("user_id", UUID.class), rs.getString("email"),
                rs.getLong("devices"), rs.getLong("with_token"),
                instant(rs, "last_seen_at"), instant(rs, "last_push_at"),
                rs.getLong("sent"), rs.getLong("failed")));
        if (rows.isEmpty()) return List.of();

        List<UUID> ids = rows.stream().map(Row::userId).toList();
        Map<UUID, TreeSet<String>> platforms = platforms(ids);
        Map<UUID, String> lastStatus = lastStatuses(ids, now);

        List<UserPushStatus> out = new ArrayList<>(rows.size());
        for (Row r : rows) {
            out.add(new UserPushStatus(r.userId(), r.email(), r.devices(), r.devicesWithToken(),
                    List.copyOf(platforms.getOrDefault(r.userId(), new TreeSet<>())), r.lastSeenAt(),
                    r.lastPushAt() == null ? null : lastStatus.get(r.userId()), r.lastPushAt(),
                    r.sent(), r.failed()));
        }
        return out;
    }

    private Map<UUID, TreeSet<String>> platforms(List<UUID> ids) {
        Map<UUID, TreeSet<String>> out = new HashMap<>();
        jdbc.query("SELECT DISTINCT user_id, platform FROM user_devices WHERE deleted_at IS NULL AND user_id IN (:ids)",
                new MapSqlParameterSource("ids", ids),
                rs -> {
                    out.computeIfAbsent(rs.getObject("user_id", UUID.class), k -> new TreeSet<>())
                            .add(rs.getString("platform"));
                });
        return out;
    }

    /** Status of each user's latest non-future job; ties on send_at go to the most recently created. */
    private Map<UUID, String> lastStatuses(List<UUID> ids, Instant now) {
        Map<UUID, String> out = new LinkedHashMap<>();
        jdbc.query("""
                        SELECT j.user_id, j.status
                        FROM notification_jobs j
                        WHERE j.user_id IN (:ids)
                          AND j.send_at = (SELECT MAX(j2.send_at) FROM notification_jobs j2
                                           WHERE j2.user_id = j.user_id AND j2.send_at <= :now)
                        ORDER BY j.user_id, j.created_at DESC, j.id DESC
                        """,
                new MapSqlParameterSource("ids", ids).addValue("now", Timestamp.from(now)),
                rs -> {
                    out.putIfAbsent(rs.getObject("user_id", UUID.class), rs.getString("status"));
                });
        return out;
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime t = rs.getObject(column, OffsetDateTime.class);
        return t == null ? null : t.toInstant();
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
