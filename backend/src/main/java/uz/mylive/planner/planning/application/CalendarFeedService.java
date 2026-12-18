package uz.mylive.planner.planning.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.planning.domain.CalendarFeed;
import uz.mylive.planner.planning.domain.Task;
import uz.mylive.planner.planning.infrastructure.CalendarFeedRepository;
import uz.mylive.planner.planning.infrastructure.TaskRepository;
import uz.mylive.planner.profile.api.ProfileApi;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Private calendar subscription. The link is a bearer secret: only its SHA-256 is stored, creating
 * a new link revokes the old one, and the feed carries task titles and times only (no notes).
 */
@Service
public class CalendarFeedService {

    static final int DAYS_BACK = 30;
    static final int DAYS_AHEAD = 180;

    private final CalendarFeedRepository feeds;
    private final TaskRepository tasks;
    private final ProfileApi profiles;
    private final SecureRandom random = new SecureRandom();

    public CalendarFeedService(CalendarFeedRepository feeds, TaskRepository tasks, ProfileApi profiles) {
        this.feeds = feeds;
        this.tasks = tasks;
        this.profiles = profiles;
    }

    /** A new secret for the user's feed; any earlier link stops working. */
    @Transactional
    public String rotate(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        CalendarFeed feed = feeds.findById(userId).orElse(null);
        if (feed == null) feeds.save(new CalendarFeed(userId, hash(token)));
        else feed.setTokenHash(hash(token));
        return token;
    }

    @Transactional
    public void revoke(UUID userId) {
        feeds.deleteById(userId);
    }

    /** The ICS document for a link, or empty for an unknown or revoked one. */
    @Transactional(readOnly = true)
    public Optional<String> render(String token) {
        if (token == null || token.length() < 20) return Optional.empty();
        return feeds.findByTokenHash(hash(token)).map(feed -> {
            UUID userId = feed.getUserId();
            ZoneId zone = zoneOf(userId);
            LocalDate today = LocalDate.now(zone);
            Instant stamp = Instant.now();
            var events = tasks.findAllByUserIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAscStartTimeAsc(
                            userId, today.minusDays(DAYS_BACK), today.plusDays(DAYS_AHEAD)).stream()
                    .filter(t -> t.getStatus() != Task.Status.CANCELLED)
                    .map(t -> new IcsWriter.Event(t.getId().toString(),
                            (t.getStatus() == Task.Status.DONE ? "✓ " : "") + t.getTitle(),
                            t.getDueDate(), t.getStartTime(), t.getDurationMin(), stamp))
                    .toList();
            return IcsWriter.write("My Live Planner", events, zone);
        });
    }

    private ZoneId zoneOf(UUID userId) {
        try {
            String tz = profiles.getSummary(userId).timezone();
            return tz == null ? ZoneId.of("Asia/Tashkent") : ZoneId.of(tz);
        } catch (DateTimeException ex) {
            return ZoneId.of("Asia/Tashkent");
        }
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
