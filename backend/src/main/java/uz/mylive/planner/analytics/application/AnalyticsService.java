package uz.mylive.planner.analytics.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.analytics.api.AnalyticsApi;
import uz.mylive.planner.analytics.domain.AnalyticsEvent;
import uz.mylive.planner.analytics.domain.DailyActiveUser;
import uz.mylive.planner.analytics.infrastructure.AnalyticsEventRepository;
import uz.mylive.planner.analytics.infrastructure.DailyActiveUserRepository;
import uz.mylive.planner.finance.api.TransactionCreatedEvent;
import uz.mylive.planner.identity.api.UserCreatedEvent;
import uz.mylive.planner.planning.api.TaskCompletedEvent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Privacy-safe product analytics. Events carry a name and a few allow-listed enum-like properties only:
 * never a task title, goal name, note, amount or any other user content, and never an entity id.
 * Raw rows are kept for {@link #RETENTION_DAYS} days; only aggregates are exposed.
 */
@Service
public class AnalyticsService implements AnalyticsApi {

    static final String USER_REGISTERED = "USER_REGISTERED";
    static final String TASK_COMPLETED = "TASK_COMPLETED";
    static final String TRANSACTION_CREATED = "TRANSACTION_CREATED";
    static final int RETENTION_DAYS = 400;

    /** The only property keys an event may carry. Values must be short codes, not free text. */
    static final Set<String> ALLOWED_PROPS = Set.of("locale", "type");
    private static final Pattern CODE = Pattern.compile("[A-Za-z_-]{1,16}");

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final AnalyticsEventRepository repo;
    private final DailyActiveUserRepository activeRepo;
    private final Clock clock;
    /** Users already marked active today by this instance, so a busy user costs one write per day. */
    private final Map<UUID, LocalDate> seenToday = new java.util.concurrent.ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public AnalyticsService(AnalyticsEventRepository repo, DailyActiveUserRepository activeRepo) {
        this(repo, activeRepo, Clock.systemUTC());
    }

    AnalyticsService(AnalyticsEventRepository repo, DailyActiveUserRepository activeRepo, Clock clock) {
        this.repo = repo;
        this.activeRepo = activeRepo;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void onUserCreated(UserCreatedEvent event) {
        record(event.userId(), USER_REGISTERED, Map.of("locale", event.locale()));
        markActive(event.userId());
    }

    @EventListener
    @Transactional
    public void onTaskCompleted(TaskCompletedEvent event) {
        record(event.userId(), TASK_COMPLETED, Map.of());
    }

    @EventListener
    @Transactional
    public void onTransactionCreated(TransactionCreatedEvent event) {
        record(event.userId(), TRANSACTION_CREATED, Map.of("type", event.type()));
    }

    /** Records that the user used the app today (UTC). Safe to call on every request. */
    @Transactional
    public void markActive(UUID userId) {
        if (userId == null) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        if (today.equals(seenToday.get(userId))) {
            return;
        }
        if (!activeRepo.existsById(new DailyActiveUser.Key(userId, today))) {
            activeRepo.save(new DailyActiveUser(userId, today));
        }
        seenToday.put(userId, today);
        if (seenToday.size() > 50_000) {
            seenToday.values().removeIf(d -> !d.equals(today));
        }
    }

    static Map<String, Object> sanitize(Map<String, Object> props) {
        Map<String, Object> clean = new HashMap<>();
        props.forEach((k, v) -> {
            if (ALLOWED_PROPS.contains(k) && v != null && CODE.matcher(v.toString()).matches()) {
                clean.put(k, v.toString());
            }
        });
        return clean;
    }

    private void record(UUID userId, String name, Map<String, Object> props) {
        AnalyticsEvent ev = new AnalyticsEvent();
        ev.setUserId(userId);
        ev.setName(name);
        ev.setProps(sanitize(props));
        repo.save(ev);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductSummary productSummary() {
        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant();
        long dau = activeRepo.countDistinctUsers(today, today);
        long wau = activeRepo.countDistinctUsers(today.minusDays(6), today);
        long mau = activeRepo.countDistinctUsers(today.minusDays(29), today);

        // Sign-ups of the last 60 days cover the D30 cohort (signed up 30-60 days ago).
        List<AnalyticsEvent> signups = repo.findAllByNameAndOccurredAtBetween(
                USER_REGISTERED, now.minus(Duration.ofDays(60)), now);
        Map<UUID, LocalDate> signupDay = signups.stream()
                .filter(e -> e.getUserId() != null)
                .collect(Collectors.toMap(AnalyticsEvent::getUserId,
                        e -> e.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate(), (a, b) -> a));
        Set<UUID> recent = signupDay.entrySet().stream()
                .filter(e -> !e.getValue().isBefore(today.minusDays(29)))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

        Set<String> activeDays = new HashSet<>();
        if (!signupDay.isEmpty()) {
            activeRepo.findByUsersSince(signupDay.keySet(), today.minusDays(60))
                    .forEach(d -> activeDays.add(d.getUserId() + "|" + d.getDay()));
        }

        Double activation = null;
        if (!recent.isEmpty()) {
            long activated = repo.findUsersWithEvent(TASK_COMPLETED, recent).size();
            activation = ratio(activated, recent.size());
        }

        long tasks7d = repo.countByNameAndOccurredAtAfter(TASK_COMPLETED, now.minus(Duration.ofDays(7)));
        return new ProductSummary(dau, wau, mau, recent.size(), recent.size(), activation,
                retention(signupDay, activeDays, today, 1),
                retention(signupDay, activeDays, today, 7),
                retention(signupDay, activeDays, today, 30),
                tasks7d, wau == 0 ? null : ratio(tasks7d, wau));
    }

    /** Of the users who signed up in the 30 days ending N days ago, the share that was active exactly N days later. */
    static Double retention(Map<UUID, LocalDate> signupDay, Set<String> activeDays, LocalDate today, int n) {
        LocalDate lastEligible = today.minusDays(n);
        LocalDate firstEligible = lastEligible.minusDays(29);
        long cohort = 0;
        long retained = 0;
        for (Map.Entry<UUID, LocalDate> e : signupDay.entrySet()) {
            LocalDate d = e.getValue();
            if (d.isBefore(firstEligible) || d.isAfter(lastEligible)) {
                continue;
            }
            cohort++;
            if (activeDays.contains(e.getKey() + "|" + d.plusDays(n))) {
                retained++;
            }
        }
        return cohort == 0 ? null : ratio(retained, cohort);
    }

    private static double ratio(long part, long whole) {
        return Math.round(part * 1000.0 / whole) / 1000.0;
    }

    /** Raw analytics rows are not kept forever. */
    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    @Transactional
    public void purgeOld() {
        int events = repo.deleteOlderThan(clock.instant().minus(Duration.ofDays(RETENTION_DAYS)));
        int days = activeRepo.deleteOlderThan(LocalDate.now(clock).minusDays(RETENTION_DAYS));
        if (events + days > 0) {
            log.info("analytics purge: {} events, {} active-day rows older than {} days", events, days, RETENTION_DAYS);
        }
    }
}
