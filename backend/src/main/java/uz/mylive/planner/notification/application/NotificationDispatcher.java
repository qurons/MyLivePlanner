package uz.mylive.planner.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.notification.domain.NotificationJob;
import uz.mylive.planner.notification.infrastructure.NotificationJobRepository;
import uz.mylive.planner.profile.api.ProfileApi;
import uz.mylive.planner.shared.ratelimit.ExpiringStore;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Sends due notification jobs as pushes. A job ends SENT (reached at least one device), SKIPPED
 * (no device, unknown type) or FAILED. While no push provider is configured, jobs stay PENDING.
 * Jobs older than a day are dropped as SKIPPED: a stale budget alert is noise, not help.
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
    static final Duration MAX_AGE = Duration.ofHours(24);

    private final NotificationJobRepository jobs;
    private final PushSender sender;
    private final IdentityApi identity;
    private final ProfileApi profiles;
    private final ExpiringStore store;
    private final io.micrometer.core.instrument.MeterRegistry meters;

    public NotificationDispatcher(NotificationJobRepository jobs, PushSender sender, IdentityApi identity,
                                  ProfileApi profiles, ExpiringStore store,
                                  io.micrometer.core.instrument.MeterRegistry meters) {
        this.meters = meters;
        this.jobs = jobs;
        this.sender = sender;
        this.identity = identity;
        this.profiles = profiles;
        this.store = store;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT1M")
    public void run() {
        if (!sender.isConfigured()) return;
        // One instance at a time; the lock expires on its own if this one dies mid-run.
        if (!store.putIfAbsent("job:push-dispatch", "1", Duration.ofMinutes(2))) return;
        try {
            dispatchDue(Instant.now());
        } finally {
            store.delete("job:push-dispatch");
        }
    }

    /**
     * Each job's outcome is saved right after its send, not at the end of a transaction: run() calls
     * this on the same object (no transaction proxy), and a crash mid-batch must not re-send the jobs
     * already delivered.
     */
    public int dispatchDue(Instant now) {
        List<NotificationJob> due = jobs.findTop100ByStatusAndSendAtLessThanEqualOrderBySendAtAsc("PENDING", now);
        for (NotificationJob job : due) {
            String status = deliver(job, now);
            job.setStatus(status);
            jobs.save(job);
            meters.counter("mlp.push.jobs", "type", job.getType(), "status", status).increment();
        }
        return due.size();
    }

    private String deliver(NotificationJob job, Instant now) {
        if (job.getSendAt().isBefore(now.minus(MAX_AGE))) return "SKIPPED";
        var text = NotificationTexts.render(job.getType(), job.getPayload(), profiles.getLocale(job.getUserId()));
        if (text.isEmpty()) return "SKIPPED";
        List<String> tokens = identity.pushTokens(job.getUserId());
        if (tokens.isEmpty()) return "SKIPPED";
        Map<String, String> data = Map.of("type", job.getType(), "jobId", job.getId().toString());
        boolean reached = false;
        for (String token : tokens) {
            switch (sender.send(token, text.get().title(), text.get().body(), data)) {
                case SENT -> reached = true;
                case UNREGISTERED -> identity.forgetPushToken(token);
                case FAILED -> log.debug("push to one device failed for job {}", job.getId());
            }
        }
        return reached ? "SENT" : "FAILED";
    }
}
