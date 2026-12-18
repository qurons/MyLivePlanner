package uz.mylive.planner.ai.application;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.ai.api.AiApi;
import uz.mylive.planner.billing.api.EntitlementApi;
import uz.mylive.planner.billing.api.EntitlementApi.AiQuota;
import uz.mylive.planner.ai.domain.*;
import uz.mylive.planner.ai.infrastructure.*;
import uz.mylive.planner.finance.api.FinanceApi;
import uz.mylive.planner.planning.api.PlanningApi;
import uz.mylive.planner.profile.api.ProfileApi;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.security.PiiMasker;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AiCoachService implements AiApi {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AiCoachService.class);

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(ming|mln|k)?", Pattern.CASE_INSENSITIVE);

    private final AiConversationRepository conversationRepo;
    private final AiMessageRepository messageRepo;
    private final AiSuggestionRepository suggestionRepo;
    private final AiUsageRepository usageRepo;
    private final AiPromptRepository promptRepo;
    private final ProfileApi profileApi;
    private final PlanningApi planningApi;
    private final FinanceApi financeApi;
    private final CoachToolBox toolBox;
    private final AppProperties props;
    private final SpringAiLlmClient springAi;
    private final ObjectProvider<LlmClient> llmOverride;
    private final tools.jackson.databind.ObjectMapper json;

    private final io.micrometer.core.instrument.MeterRegistry meters;
    private final EntitlementApi entitlementApi;

    public AiCoachService(
            AiConversationRepository conversationRepo,
            AiMessageRepository messageRepo,
            AiSuggestionRepository suggestionRepo,
            AiUsageRepository usageRepo,
            AiPromptRepository promptRepo,
            ProfileApi profileApi,
            PlanningApi planningApi,
            FinanceApi financeApi,
            CoachToolBox toolBox,
            AppProperties props,
            SpringAiLlmClient springAi,
            ObjectProvider<LlmClient> llmOverride,
            tools.jackson.databind.ObjectMapper json,
            io.micrometer.core.instrument.MeterRegistry meters,
            EntitlementApi entitlementApi
    ) {
        this.meters = meters;
        this.entitlementApi = entitlementApi;
        this.conversationRepo = conversationRepo;
        this.messageRepo = messageRepo;
        this.suggestionRepo = suggestionRepo;
        this.usageRepo = usageRepo;
        this.promptRepo = promptRepo;
        this.profileApi = profileApi;
        this.planningApi = planningApi;
        this.financeApi = financeApi;
        this.toolBox = toolBox;
        this.props = props;
        this.springAi = springAi;
        this.llmOverride = llmOverride;
        this.json = json;
    }

    public record ChatResponse(UUID conversationId, UUID messageId, String reply) {}

    /** One AI quota as the app shows it: limit -1 means unlimited, resetAt is in the user's time zone. */
    public record QuotaUsage(String quota, long used, int limit, String window, String resetAt) {}

    /**
     * The caller's AI quotas. The first six fields are kept for older clients; {@code quotas} is the full list.
     */
    public record UsageQuota(
            String plan,
            long chatUsedToday, int chatLimitDaily,
            long decomposeUsedMonth, int decomposeLimitMonthly,
            long parseUsedToday, int parseLimitDaily,
            boolean freeLaunch, boolean paymentsEnabled,
            List<QuotaUsage> quotas
    ) {}

    @Transactional
    public ChatResponse chat(UUID userId, boolean isPremium, UUID conversationId, String message) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        List<PlanningApi.GoalSummary> goals = planningApi.listActiveGoals(userId);

        AiConversation conv = (conversationId != null)
                ? conversationRepo.findByIdAndUserId(conversationId, userId)
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Suhbat topilmadi"))
                : newConversation(userId, "AI murabbiy");

        AiMessage userMsg = new AiMessage();
        userMsg.setConversationId(conv.getId());
        userMsg.setRole("USER");
        userMsg.setContent(message);
        messageRepo.save(userMsg);

        PiiMasker.MaskedText masked = PiiMasker.mask(message);
        PromptChoice prompt = prompt("coach.chat", profile.locale(), """
                You are the personal coach inside My Live Planner, a life-planning app.
                Help the user turn long-term goals into concrete next actions. Be specific, short and practical.
                Never give medical, legal or investment advice; suggest a professional instead.
                You may read the user's data with the tools; you never change it yourself: describe a change
                and let the user approve it in the app.
                """, props.ai().defaultHeavyModel());
        String system = prompt.text() + "\n" + userContext(profile, goals);
        LlmOutcome<String> out = runText(userId, "COACH_CHAT", prompt.model(), system, masked.text(),
                toolBox.scopedFor(userId), 1200, () -> buildFallbackCoachReply(profile, goals, masked.text()));
        String reply = masked.unmask(out.value());

        AiMessage assistantMsg = new AiMessage();
        assistantMsg.setConversationId(conv.getId());
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(reply);
        assistantMsg.setTokensIn(out.tokensIn());
        assistantMsg.setTokensOut(out.tokensOut());
        AiMessage savedReply = messageRepo.save(assistantMsg);
        return new ChatResponse(conv.getId(), savedReply.getId(), reply);
    }

    @Transactional
    public AiSuggestion decomposeGoal(UUID userId, boolean isPremium, String goalStatement, int targetYear) {
        enforceQuota(userId, isPremium, AiQuota.GOAL_DECOMPOSE);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        PiiMasker.MaskedText masked = PiiMasker.mask(goalStatement);
        PromptChoice prompt = prompt("goal.decompose", profile.locale(), """
                Break the user's long-term goal into a cascade: a one-sentence vision, the long-term goal,
                one or two yearly goals, two to four quarterly key results with a measurable outcome, and
                two to five tasks for the first week (each 15 to 120 minutes).
                """, props.ai().defaultHeavyModel());
        String schema = """
                {"vision": string, "longTermGoals": [{"title": string, "level": "LONG_TERM", "targetYear": int, "metricType": "PERCENT"|"NUMBER"|"BOOLEAN"}],
                 "yearlyGoals": [{"title": string, "level": "YEARLY"}], "quarterlyKeyResults": [{"title": string, "level": "QUARTERLY"}],
                 "firstWeekTasks": [{"title": string, "durationMin": int, "quadrant": "Q1"|"Q2"|"Q3"|"Q4", "isBigRock": boolean}]}""";
        String user = "Goal: " + masked.text() + "\nTarget year: " + targetYear;
        Map<String, Object> payload = runJson(userId, "GOAL_DECOMPOSE", prompt.model(), prompt.text() + userContext(profile, List.of()),
                user, schema, masked, m -> text(m, "vision", 500) && items(m, "firstWeekTasks", 1, 10, t -> text(t, "title", 200)),
                () -> fallbackCascade(goalStatement, targetYear));
        return saveSuggestion(userId, "GOAL_CASCADE", payload);
    }

    private static Map<String, Object> fallbackCascade(String goalStatement, int targetYear) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("vision", targetYear + ": " + goalStatement);
        payload.put("longTermGoals", List.of(Map.of("title", goalStatement, "level", "LONG_TERM", "targetYear", targetYear, "metricType", "PERCENT")));
        payload.put("yearlyGoals", List.of(Map.of("title", goalStatement + " — 1-yillik bosqich", "level", "YEARLY")));
        payload.put("quarterlyKeyResults", List.of(Map.of("title", "Birinchi chorak tayyorgarlik va asosiy koʻnikma (0 → 25%)", "level", "QUARTERLY")));
        payload.put("firstWeekTasks", List.of(
                Map.of("title", goalStatement + " boʻyicha boshlangʻich reja tuzish", "durationMin", 45, "quadrant", "Q2", "isBigRock", true),
                Map.of("title", "Birinchi amaliy qadamni bajarish", "durationMin", 60, "quadrant", "Q2", "isBigRock", false)));
        return payload;
    }

    @Transactional
    public AiSuggestion parseNaturalText(UUID userId, boolean isPremium, String rawText) {
        enforceQuota(userId, isPremium, AiQuota.NL_PARSE);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        PiiMasker.MaskedText masked = PiiMasker.mask(rawText);
        PromptChoice prompt = prompt("nl.parse", profile.locale(), """
                Classify one line the user typed, in any language, as a TASK, a HABIT or a money TRANSACTION,
                and extract its fields. Amount words such as "ming", "mln", "k", "thousand" are multipliers.
                Resolve relative dates ("tomorrow", "ertaga", "завтра") against today's date.
                """, props.ai().defaultLightModel());
        String schema = """
                {"kind": "TASK"|"HABIT"|"TRANSACTION",
                 "payload": TASK -> {"title": string, "dueDate": "YYYY-MM-DD", "durationMin": int, "quadrant": "Q1"|"Q2"|"Q3"|"Q4"}
                          | HABIT -> {"title": string, "identityStatement": string, "minimalVersion": string}
                          | TRANSACTION -> {"type": "INCOME"|"EXPENSE", "amount": number, "currency": ISO 4217 code, "note": string}}""";
        String user = "Today: " + LocalDate.now(userZone(userId)) + "\nDefault currency: " + profile.baseCurrency() + "\nText: " + masked.text();
        Map<String, Object> result = runJson(userId, "NL_PARSE", prompt.model(), prompt.text(), user, schema, masked,
                AiCoachService::validParse, () -> regexParse(userId, rawText));
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = new LinkedHashMap<>((Map<String, Object>) result.get("payload"));
        if ("TRANSACTION".equals(result.get("kind"))) payload.putIfAbsent("note", rawText);
        return saveSuggestion(userId, String.valueOf(result.get("kind")), payload);
    }

    private static boolean validParse(Map<String, Object> m) {
        if (!(m.get("payload") instanceof Map<?, ?> raw)) return false;
        @SuppressWarnings("unchecked") Map<String, Object> p = (Map<String, Object>) raw;
        return switch (String.valueOf(m.get("kind"))) {
            case "TASK" -> text(p, "title", 200) && isoDate(p.get("dueDate"));
            case "HABIT" -> text(p, "title", 200);
            case "TRANSACTION" -> ("INCOME".equals(p.get("type")) || "EXPENSE".equals(p.get("type")))
                    && positiveNumber(p.get("amount")) && p.get("currency") instanceof String c && c.matches("[A-Z]{3}");
            default -> false;
        };
    }

    /** The non-AI parser: Uzbek keywords and amounts, used when the model is unavailable. */
    private Map<String, Object> regexParse(UUID userId, String rawText) {
        String lower = rawText.toLowerCase();
        Map<String, Object> payload = new LinkedHashMap<>();
        String type;
        Matcher amountMatcher = NUMBER_PATTERN.matcher(lower);
        if (amountMatcher.find() && (lower.contains("ming") || lower.contains("mln") || lower.contains("so'm")
                || lower.contains("soʻm") || lower.contains("sum") || lower.contains("taksi")
                || lower.contains("tushlik") || lower.contains("xarajat") || lower.contains("daromad"))) {
            BigDecimal value = new BigDecimal(amountMatcher.group(1).replace(',', '.'));
            String unit = amountMatcher.group(2) != null ? amountMatcher.group(2).toLowerCase() : "";
            if (unit.equals("ming") || unit.equals("k")) value = value.multiply(new BigDecimal("1000"));
            if (unit.equals("mln")) value = value.multiply(new BigDecimal("1000000"));
            boolean isIncome = lower.contains("maosh") || lower.contains("daromad") || lower.contains("oylik");
            type = "TRANSACTION";
            payload.put("type", isIncome ? "INCOME" : "EXPENSE");
            payload.put("amount", value);
            payload.put("currency", profileApi.getBaseCurrency(userId));
            payload.put("note", rawText);
        } else if (lower.contains("har kuni") || lower.contains("odat")) {
            type = "HABIT";
            payload.put("title", rawText);
            payload.put("identityStatement", "Men intizomli va izchil odamman");
            payload.put("minimalVersion", "2 daqiqalik boshlangʻich qadam");
        } else {
            type = "TASK";
            LocalDate today = LocalDate.now(userZone(userId));
            payload.put("title", rawText);
            payload.put("dueDate", (lower.contains("ertaga") ? today.plusDays(1) : today).toString());
            payload.put("durationMin", 30);
            payload.put("quadrant", "Q2");
        }
        return Map.of("kind", type, "payload", payload);
    }

    @Transactional
    public AiSuggestion generateWeeklyPlan(UUID userId, boolean isPremium) {
        enforceQuota(userId, isPremium, AiQuota.WEEK_PLAN);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        List<PlanningApi.GoalSummary> goals = planningApi.listActiveGoals(userId);
        LocalDate today = LocalDate.now(userZone(userId));
        PromptChoice prompt = prompt("week.plan", profile.locale(), """
                Plan the user's next seven days: three to seven "big rock" tasks that move their active goals
                forward, spread across the week, each 30 to 120 minutes, most of them important but not urgent (Q2).
                """, props.ai().defaultHeavyModel());
        String schema = """
                {"tasks": [{"title": string, "dueDate": "YYYY-MM-DD", "durationMin": int, "quadrant": "Q1"|"Q2"|"Q3"|"Q4", "isBigRock": boolean}]}""";
        Map<String, Object> payload = runJson(userId, "WEEK_PLAN", prompt.model(), prompt.text() + userContext(profile, goals),
                "Today: " + today, schema, PiiMasker.mask(""),
                m -> items(m, "tasks", 1, 7, t -> text(t, "title", 200) && isoDateWithin(t.get("dueDate"), today, 14)),
                () -> fallbackWeek(goals, today));
        return saveSuggestion(userId, "TASK_BATCH", payload);
    }

    private static Map<String, Object> fallbackWeek(List<PlanningApi.GoalSummary> goals, LocalDate today) {
        List<Map<String, Object>> tasks = new ArrayList<>();
        for (int i = 0; i < Math.min(3, Math.max(1, goals.size())); i++) {
            String goalTitle = goals.isEmpty() ? "Asosiy haftalik maqsad" : goals.get(i).title();
            tasks.add(Map.of("title", goalTitle + " — katta tosh #" + (i + 1), "dueDate", today.plusDays(i).toString(),
                    "durationMin", 60, "quadrant", "Q2", "isBigRock", true));
        }
        return Map.of("tasks", tasks);
    }

    @Transactional
    public Map<String, Object> acceptSuggestion(UUID userId, UUID suggestionId) {
        AiSuggestion suggestion = suggestionRepo.findByIdAndUserId(suggestionId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "AI taklifi topilmadi"));
        if (suggestion.getStatus() != AiSuggestion.Status.PENDING) {
            throw new ApiException(ErrorCode.CONFLICT, "Taklif allaqachon koʻrib chiqilgan");
        }

        Map<String, Object> p = suggestion.getPayload();
        List<UUID> createdIds = new ArrayList<>();
        switch (suggestion.getType()) {
            case "GOAL_CASCADE" -> {
                String title = clip(String.valueOf(p.getOrDefault("vision", "Yangi maqsad")));
                UUID rootId = planningApi.createGoal(userId, new PlanningApi.DraftGoalCommand(
                        null, "LONG_TERM", title, "AI dekompozitsiyasi", "PERCENT",
                        BigDecimal.ZERO, new BigDecimal("100"), "%", LocalDate.now().plusYears(1), "AI"
                ));
                createdIds.add(rootId);
                Object tasksObj = p.get("firstWeekTasks");
                if (tasksObj instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> m) {
                            createdIds.add(planningApi.createTask(userId, new PlanningApi.DraftTaskCommand(
                                    rootId, clip(String.valueOf(m.get("title"))), LocalDate.now().plusDays(1),
                                    45, "Q2", Boolean.TRUE.equals(m.get("isBigRock"))
                            )));
                        }
                    }
                }
            }
            case "TASK" -> createdIds.add(planningApi.createTask(userId, new PlanningApi.DraftTaskCommand(
                    null, clip(String.valueOf(p.get("title"))),
                    LocalDate.parse(String.valueOf(p.getOrDefault("dueDate", LocalDate.now().toString()))),
                    30, "Q2", false
            )));
            case "TASK_BATCH" -> {
                Object tasksObj = p.get("tasks");
                if (tasksObj instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> m) {
                            createdIds.add(planningApi.createTask(userId, new PlanningApi.DraftTaskCommand(
                                    null, clip(String.valueOf(m.get("title"))),
                                    LocalDate.parse(String.valueOf(m.get("dueDate"))),
                                    60, "Q2", true
                            )));
                        }
                    }
                }
            }
            case "HABIT" -> createdIds.add(planningApi.createHabit(userId, new PlanningApi.DraftHabitCommand(
                    null, String.valueOf(p.get("title")),
                    String.valueOf(p.get("identityStatement")),
                    String.valueOf(p.get("minimalVersion")),
                    null
            )));
            case "TRANSACTION" -> createdIds.add(financeApi.createTransaction(userId, new FinanceApi.DraftTransactionCommand(
                    null,
                    String.valueOf(p.getOrDefault("type", "EXPENSE")),
                    new BigDecimal(String.valueOf(p.get("amount"))),
                    String.valueOf(p.getOrDefault("currency", profileApi.getBaseCurrency(userId))),
                    null,
                    Instant.now(),
                    String.valueOf(p.getOrDefault("note", "")),
                    null,
                    "AI"
            )));
            default -> { }
        }

        suggestion.setStatus(AiSuggestion.Status.ACCEPTED);
        suggestion.setResolvedAt(Instant.now());
        suggestionRepo.save(suggestion);
        return Map.of("suggestionId", suggestion.getId(), "status", "ACCEPTED", "createdIds", createdIds);
    }

    @Transactional
    public AiSuggestion rejectSuggestion(UUID userId, UUID suggestionId) {
        AiSuggestion suggestion = suggestionRepo.findByIdAndUserId(suggestionId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "AI taklifi topilmadi"));
        suggestion.setStatus(AiSuggestion.Status.REJECTED);
        suggestion.setResolvedAt(Instant.now());
        return suggestionRepo.save(suggestion);
    }

    public List<AiConversation> listConversations(UUID userId) {
        return conversationRepo.findAllByUserIdOrderByUpdatedAtDesc(userId);
    }

    public List<AiSuggestion> listPendingSuggestions(UUID userId) {
        return suggestionRepo.findAllByUserIdAndStatusOrderByCreatedAtDesc(userId, AiSuggestion.Status.PENDING);
    }

    public UsageQuota getUsageQuota(UUID userId, boolean isPremium) {
        ZonedDateTime now = ZonedDateTime.now(userZone(userId));
        EntitlementApi.Entitlements ent = entitlementApi.forPlan(isPremium);
        List<QuotaUsage> quotas = ent.quotas().stream()
                .map(q -> new QuotaUsage(q.quota().name(), used(userId, q, now), q.limit(), q.window().name(),
                        q.window().nextReset(now).toOffsetDateTime().toString()))
                .toList();
        QuotaUsage chat = find(quotas, AiQuota.CHAT);
        QuotaUsage decompose = find(quotas, AiQuota.GOAL_DECOMPOSE);
        QuotaUsage parse = find(quotas, AiQuota.NL_PARSE);
        return new UsageQuota(ent.plan(),
                chat.used(), chat.limit(), decompose.used(), decompose.limit(), parse.used(), parse.limit(),
                ent.freeLaunch(), ent.paymentsEnabled(), quotas);
    }

    private static QuotaUsage find(List<QuotaUsage> quotas, AiQuota quota) {
        return quotas.stream().filter(q -> q.quota().equals(quota.name())).findFirst().orElseThrow();
    }

    private long used(UUID userId, EntitlementApi.QuotaLimit q, ZonedDateTime now) {
        return usageRepo.countByUserIdAndFeatureInAndCreatedAtAfter(
                userId, q.quota().features(), q.window().start(now).toInstant());
    }

    @Override
    public UsageSummary getMonthlyUsageSummary() {
        Instant monthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        // Aggregated in SQL: the month's rows are never loaded into memory.
        return new UsageSummary(usageRepo.countByCreatedAtAfter(monthStart), usageRepo.sumCostSince(monthStart),
                props.ai().monthlyBudgetUsd());
    }

    @Override
    public List<PromptView> listPrompts() {
        return promptRepo.findAllByOrderByPromptKeyAscVersionDesc().stream()
                .map(p -> new PromptView(p.getId(), p.getPromptKey(), p.getLocale(), p.getVersion(), p.getModel(), p.getTrafficPct(), p.isActive()))
                .toList();
    }

    @Override
    @Transactional
    public PromptView savePrompt(String promptKey, String locale, String text, String model, int trafficPct, boolean active) {
        int nextVer = promptRepo.maxVersion(promptKey, locale) + 1;
        AiPrompt p = new AiPrompt();
        p.setPromptKey(promptKey);
        p.setLocale(locale);
        p.setVersion(nextVer);
        p.setText(text);
        p.setModel(model != null ? model : props.ai().defaultHeavyModel());
        p.setTrafficPct(trafficPct);
        p.setActive(active);
        AiPrompt saved = promptRepo.save(p);
        return new PromptView(saved.getId(), saved.getPromptKey(), saved.getLocale(), saved.getVersion(), saved.getModel(), saved.getTrafficPct(), saved.isActive());
    }

    /** Daily and monthly AI limits reset at midnight in the user's own time zone. */
    ZoneId userZone(UUID userId) {
        try {
            String tz = profileApi.getSummary(userId).timezone();
            return tz == null || tz.isBlank() ? ZoneOffset.UTC : ZoneId.of(tz);
        } catch (RuntimeException ex) {
            return ZoneOffset.UTC;
        }
    }

    private void enforceQuota(UUID userId, boolean isPremium, AiQuota quota) {
        EntitlementApi.QuotaLimit limit = entitlementApi.forPlan(isPremium).quota(quota);
        if (limit == null || limit.unlimited()) {
            return;
        }
        ZonedDateTime now = ZonedDateTime.now(userZone(userId));
        if (used(userId, limit, now) >= limit.limit()) {
            ZonedDateTime nextReset = limit.window().nextReset(now);
            String period = switch (limit.window()) {
                case DAY -> "Bugungi";
                case WEEK -> "Bu haftalik";
                case MONTH -> "Bu oylik";
            };
            throw new ApiException(
                    ErrorCode.AI_LIMIT_REACHED,
                    period + " " + limit.limit() + " ta AI soʻrov limiti ishlatildi.",
                    Map.of("resetAt", nextReset.toOffsetDateTime().toString(),
                            "quota", quota.name(),
                            "limit", limit.limit())
            );
        }
    }

    private AiConversation newConversation(UUID userId, String title) {
        AiConversation c = new AiConversation();
        c.setUserId(userId);
        c.setTitle(title);
        c.setFeature("COACH_CHAT");
        return conversationRepo.save(c);
    }

    private AiSuggestion saveSuggestion(UUID userId, String type, Map<String, Object> payload) {
        AiSuggestion s = new AiSuggestion();
        s.setUserId(userId);
        s.setType(type);
        s.setPayload(payload);
        s.setStatus(AiSuggestion.Status.PENDING);
        return suggestionRepo.save(s);
    }

    private void recordUsage(UUID userId, String feature, String model, int inTok, int outTok, int latencyMs, String outcome) {
        AiUsage u = new AiUsage();
        u.setUserId(userId);
        u.setFeature(feature);
        u.setProvider("ANTHROPIC");
        u.setModel(model);
        u.setTokensIn(inTok);
        u.setTokensOut(outTok);
        u.setCostUsd(LlmPricing.cost(model, inTok, outTok));
        u.setLatencyMs(latencyMs);
        u.setOutcome(outcome);
        usageRepo.save(u);
        // Prometheus: calls by feature and outcome, tokens and money, for dashboards and alerts.
        meters.counter("mlp.ai.calls", "feature", feature, "outcome", outcome).increment();
        meters.counter("mlp.ai.tokens", "feature", feature, "direction", "in").increment(inTok);
        meters.counter("mlp.ai.tokens", "feature", feature, "direction", "out").increment(outTok);
        meters.counter("mlp.ai.cost.usd", "model", String.valueOf(model)).increment(u.getCostUsd().doubleValue());
    }

    @Transactional
    public AiSuggestion generateVisionWizard(UUID userId, boolean isPremium, List<String> answers) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        int horizon = LocalDate.now().getYear() + 15;
        PiiMasker.MaskedText masked = PiiMasker.mask(String.join("\n", answers));
        PromptChoice prompt = prompt("vision.wizard", profile.locale(), """
                From the user's answers, write a 15-year vision: one vivid, first-person sentence for each of three
                to six life areas (codes such as HEALTH, CAREER, FAMILY, FINANCE, GROWTH, RELATIONSHIPS, CONTRIBUTION).
                """, props.ai().defaultHeavyModel());
        String schema = "{\"horizonYear\": int, \"areas\": [{\"code\": string, \"statement\": string}]}";
        Map<String, Object> payload = runJson(userId, "VISION_WIZARD", prompt.model(), prompt.text(),
                "Horizon year: " + horizon + "\nAnswers:\n" + masked.text(), schema, masked,
                m -> items(m, "areas", 1, 8, a -> text(a, "code", 32) && text(a, "statement", 500)),
                () -> Map.of("horizonYear", horizon, "areas", List.of(
                        Map.of("code", "HEALTH", "statement", "Doimiy energiyali va sogʻlom hayot tarzi"),
                        Map.of("code", "CAREER", "statement", answers.isEmpty() ? "Oʻz sohamda yetakchi mutaxassis" : answers.get(0)),
                        Map.of("code", "FAMILY", "statement", "Barqaror va iliq oilaviy muhit"))));
        return saveSuggestion(userId, "VISION", payload);
    }

    @Transactional
    public Map<String, Object> smartCheckGoal(UUID userId, boolean isPremium, UUID goalId) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        PlanningApi.GoalSummary goal = planningApi.listActiveGoals(userId).stream()
                .filter(g -> g.id().equals(goalId))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Faol maqsad topilmadi"));
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        boolean hasDeadline = goal.dueDate() != null;
        PiiMasker.MaskedText masked = PiiMasker.mask(goal.title());
        PromptChoice prompt = prompt("goal.smart", profile.locale(), """
                Check the goal against SMART (specific, measurable, achievable, relevant, time-bound).
                Give a 0-100 score and one concrete sentence on how to improve it.
                """, props.ai().defaultLightModel());
        String schema = "{\"score\": int, \"specific\": boolean, \"measurable\": boolean, \"timeBound\": boolean, \"suggestion\": string}";
        Map<String, Object> result = runJson(userId, "SMART_CHECK", prompt.model(), prompt.text(),
                "Goal: " + masked.text() + "\nLevel: " + goal.level() + "\nDue date: " + goal.dueDate(), schema, masked,
                m -> m.get("score") instanceof Number n && n.intValue() >= 0 && n.intValue() <= 100 && text(m, "suggestion", 500),
                () -> Map.of("score", hasDeadline ? 85 : 65, "specific", true, "measurable", true, "timeBound", hasDeadline,
                        "suggestion", hasDeadline
                                ? "Maqsad SMART mezonlariga mos; haftalik nazorat nuqtalarini belgilang."
                                : "Aniq tugash sanasini (dueDate) qoʻshish tavsiya etiladi."));
        Map<String, Object> out = new LinkedHashMap<>(result);
        out.put("goalId", goal.id());
        return out;
    }

    @Transactional
    public AiSuggestion generateMission(UUID userId, boolean isPremium, String familyNote, String friendNote, String colleagueNote) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        PiiMasker.MaskedText masked = PiiMasker.mask("Family: " + Objects.toString(familyNote, "-")
                + "\nFriends: " + Objects.toString(friendNote, "-") + "\nColleagues: " + Objects.toString(colleagueNote, "-"));
        PromptChoice prompt = prompt("mission.wizard", profile.locale(), """
                Draft a personal mission statement (two to four first-person sentences) from how the user wants
                family, friends and colleagues to describe them, plus three to five core values.
                """, props.ai().defaultHeavyModel());
        Map<String, Object> payload = runJson(userId, "MISSION_WIZARD", prompt.model(), prompt.text(), masked.text(),
                "{\"text\": string, \"values\": [string]}", masked,
                m -> text(m, "text", 1500) && m.get("values") instanceof List<?> v && !v.isEmpty() && v.size() <= 7,
                () -> Map.of("text", "Men oilam uchun ishonchli tayanch (%s), doʻstlarim uchun sadoqatli hamroh (%s) va hamkasblarim uchun halol yetakchi (%s) boʻlib yashayman."
                                .formatted(familyNote != null ? familyNote : "mehr va barqarorlik",
                                        friendNote != null ? friendNote : "ochiq koʻngil",
                                        colleagueNote != null ? colleagueNote : "masʼuliyat"),
                        "values", List.of("Halollik", "Oila", "Doimiy oʻsish")));
        return saveSuggestion(userId, "MISSION", payload);
    }

    @Transactional
    public AiSuggestion generateOdysseyPlans(UUID userId, boolean isPremium, String currentPath) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        PiiMasker.MaskedText masked = PiiMasker.mask(Objects.toString(currentPath, ""));
        PromptChoice prompt = prompt("odyssey.plans", profile.locale(), """
                Write three five-year "Odyssey plan" variants: 1) the current path continued, 2) the path if the
                current one disappeared, 3) the path if money and opinion did not matter. Each has a short title
                and a two-sentence description.
                """, props.ai().defaultHeavyModel());
        Map<String, Object> payload = runJson(userId, "ODYSSEY_PLANS", prompt.model(), prompt.text(),
                "Current path: " + masked.text(),
                "{\"variants\": [{\"variant\": 1|2|3, \"title\": string, \"description\": string}]}", masked,
                m -> items(m, "variants", 3, 3, v -> text(v, "title", 200)),
                () -> Map.of("variants", List.of(
                        Map.of("variant", 1, "title", currentPath != null ? currentPath : "Hozirgi kasbiy yoʻlni chuqurlashtirish"),
                        Map.of("variant", 2, "title", "Muqobil yoʻl: Mustaqil loyiha va tadbirkorlik"),
                        Map.of("variant", 3, "title", "Cheklovsiz yoʻl: Taʼlim, ijod va jamiyatga foyda"))));
        return saveSuggestion(userId, "ODYSSEY", payload);
    }

    @Transactional
    public AiSuggestion designHabit(UUID userId, boolean isPremium, String habitGoal, String time, String place) {
        enforceQuota(userId, isPremium, AiQuota.CHAT);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        PiiMasker.MaskedText masked = PiiMasker.mask("Habit: " + habitGoal + "\nTime: " + Objects.toString(time, "-")
                + "\nPlace: " + Objects.toString(place, "-"));
        PromptChoice prompt = prompt("habit.design", profile.locale(), """
                Design the habit with behaviour-science basics: an identity statement ("I am someone who..."),
                an implementation intention ("I will [habit] at [time] in [place]"), a two-minute minimal version,
                and two or three environment tips.
                """, props.ai().defaultLightModel());
        Map<String, Object> payload = runJson(userId, "HABIT_DESIGN", prompt.model(), prompt.text(), masked.text(),
                "{\"title\": string, \"identityStatement\": string, \"implementationIntention\": string, \"minimalVersion\": string, \"environmentTips\": [string]}",
                masked, m -> text(m, "title", 200) && text(m, "identityStatement", 500) && text(m, "minimalVersion", 300),
                () -> Map.of(
                        "title", habitGoal,
                        "identityStatement", "Men har kuni \"" + habitGoal + "\" bilan shugʻullanadigan intizomli odamman",
                        "implementationIntention", "Men " + habitGoal + " ni " + (time != null ? time : "07:30") + " da " + (place != null ? place : "uyda") + " qilaman",
                        "minimalVersion", "2 daqiqalik eng yengil boshlanish",
                        "environmentTips", List.of("Kerakli anjomni kechqurun koʻrinadigan joyga qoʻying", "Chalgʻituvchi ilovalarni jim rejimga oʻtkazing")));
        return saveSuggestion(userId, "HABIT", payload);
    }

    @Transactional
    public AiSuggestion generatePeriodReview(UUID userId, boolean isPremium, String periodType) {
        enforceQuota(userId, isPremium, AiQuota.PERIOD_REVIEW);
        ProfileApi.ProfileSummary profile = profileApi.getSummary(userId);
        List<PlanningApi.GoalSummary> goals = planningApi.listActiveGoals(userId);
        List<PlanningApi.HabitSummary> habits = planningApi.listHabits(userId);
        String period = periodType.toUpperCase();
        StringBuilder data = new StringBuilder("Period: " + period + "\nHabits (current streak / best):\n");
        habits.stream().limit(20).forEach(h -> data.append("- ").append(h.title()).append(": ")
                .append(h.streakCurrent()).append(" / ").append(h.streakBest()).append('\n'));
        PiiMasker.MaskedText masked = PiiMasker.mask(data.toString());
        PromptChoice prompt = prompt("period.review", profile.locale(), """
                Write a kind, guilt-free review of the period: a two-sentence summary of progress, then three
                concrete recommendations for the next period. Celebrate streaks; treat misses as information.
                """, props.ai().defaultHeavyModel());
        Map<String, Object> payload = runJson(userId, "PERIOD_REVIEW", prompt.model(), prompt.text() + userContext(profile, goals),
                masked.text(), "{\"periodType\": string, \"summary\": string, \"recommendations\": [string]}", masked,
                m -> text(m, "summary", 1500) && m.get("recommendations") instanceof List<?> r && !r.isEmpty() && r.size() <= 6,
                () -> Map.of("periodType", period, "summary", "Faol maqsadlar: " + goals.size() + ", odatlar: " + habits.size(),
                        "recommendations", List.of(
                                "Keyingi davrda eng muhim 3 ta katta toshni avval kalendarga joylang",
                                "Odatlar uchun 2 daqiqalik minimal versiyani saqlab qoling",
                                "Xarajatlarni haftada 1 marta byudjet bilan solishtiring")));
        return saveSuggestion(userId, "REVIEW", payload);
    }

    @Transactional
    public void recordMessageFeedback(UUID userId, UUID messageId, short feedback) {
        AiMessage msg = messageRepo.findById(messageId)
                .filter(m -> conversationRepo.findByIdAndUserId(m.getConversationId(), userId).isPresent())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Xabar topilmadi"));
        msg.setFeedback(feedback >= 0 ? (short) 1 : (short) -1);
        messageRepo.save(msg);
    }

    // --- Model calls ---------------------------------------------------------------------------

    /** What a call produced, and the real token counts behind it. */
    record LlmOutcome<T>(T value, int tokensIn, int tokensOut, String outcome) {}

    record PromptChoice(String text, String model) {}

    /** The active prompt edited in the admin panel for this key and locale, or the built-in default. */
    PromptChoice prompt(String key, String locale, String defaultText, String defaultModel) {
        String lang = locale == null || locale.isBlank() ? "uz-Latn" : locale;
        Optional<AiPrompt> stored = promptRepo.findTopByPromptKeyAndLocaleAndActiveTrueOrderByVersionDesc(key, lang);
        String text = stored.map(AiPrompt::getText).filter(t -> !t.isBlank()).orElse(defaultText);
        String model = stored.map(AiPrompt::getModel).filter(m -> !m.isBlank()).orElse(defaultModel);
        return new PromptChoice(text + "\nWrite every user-facing word in the language of locale \"" + lang + "\".\n", model);
    }

    private Optional<LlmClient> llm() {
        LlmClient override = llmOverride.getIfAvailable();
        if (override != null && override != springAi) return Optional.of(override);
        return springAi.enabled() ? Optional.of(springAi) : Optional.empty();
    }

    /**
     * Calls the model for free text. Usage is recorded with the real tokens and an honest outcome:
     * SUCCESS, FALLBACK (no model configured) or FAILED (the call failed; the fallback was served).
     */
    private LlmOutcome<String> runText(UUID userId, String feature, String model, String system, String user,
                                       Object tools, int maxTokens, java.util.function.Supplier<String> fallback) {
        Optional<LlmClient> client = llm();
        long start = System.currentTimeMillis();
        if (client.isEmpty()) {
            recordUsage(userId, feature, model, 0, 0, 0, "FALLBACK");
            return new LlmOutcome<>(fallback.get(), 0, 0, "FALLBACK");
        }
        try {
            LlmClient.LlmReply reply = client.get().call(model, system, user, tools, maxTokens);
            int latency = (int) (System.currentTimeMillis() - start);
            if (reply.text() == null || reply.text().isBlank()) {
                recordUsage(userId, feature, model, reply.tokensIn(), reply.tokensOut(), latency, "INVALID_OUTPUT");
                return new LlmOutcome<>(fallback.get(), reply.tokensIn(), reply.tokensOut(), "INVALID_OUTPUT");
            }
            recordUsage(userId, feature, model, reply.tokensIn(), reply.tokensOut(), latency, "SUCCESS");
            return new LlmOutcome<>(reply.text(), reply.tokensIn(), reply.tokensOut(), "SUCCESS");
        } catch (RuntimeException ex) {
            log.warn("AI call failed for feature {}: {}", feature, ex.toString());
            recordUsage(userId, feature, model, 0, 0, (int) (System.currentTimeMillis() - start), "FAILED");
            return new LlmOutcome<>(fallback.get(), 0, 0, "FAILED");
        }
    }

    /**
     * Calls the model for a JSON object matching {@code schema}. Output that does not parse or fails
     * {@code valid} is never used: the fallback is served and the call is recorded as INVALID_OUTPUT.
     */
    private Map<String, Object> runJson(UUID userId, String feature, String model, String system, String user, String schema,
                                        PiiMasker.MaskedText masked,
                                        java.util.function.Predicate<Map<String, Object>> valid,
                                        java.util.function.Supplier<Map<String, Object>> fallback) {
        String jsonSystem = system + "\nAnswer with one JSON object only, no prose and no code fences, matching:\n" + schema;
        LlmOutcome<String> out = runText(userId, feature, model, jsonSystem, user, null, 2000, () -> null);
        if (!"SUCCESS".equals(out.outcome())) return fallback.get();
        Map<String, Object> parsed = parseJsonObject(masked.unmask(out.value()));
        if (parsed == null || !valid.test(parsed)) {
            markLastUsage(userId, feature, "INVALID_OUTPUT");
            return fallback.get();
        }
        return parsed;
    }

    private void markLastUsage(UUID userId, String feature, String outcome) {
        meters.counter("mlp.ai.calls", "feature", feature, "outcome", outcome).increment();
        usageRepo.findTopByUserIdAndFeatureOrderByCreatedAtDesc(userId, feature).ifPresent(u -> {
            u.setOutcome(outcome);
            usageRepo.save(u);
        });
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> parseJsonObject(String raw) {
        if (raw == null) return null;
        int from = raw.indexOf('{');
        int to = raw.lastIndexOf('}');
        if (from < 0 || to <= from) return null;
        try {
            Object v = json.readValue(raw.substring(from, to + 1), Map.class);
            return v instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static String userContext(ProfileApi.ProfileSummary profile, List<PlanningApi.GoalSummary> goals) {
        StringBuilder sb = new StringBuilder("\nCoaching style: ").append(Objects.toString(profile.coachStyle(), "balanced")).append('\n');
        if (!goals.isEmpty()) {
            sb.append("Active goals:\n");
            goals.stream().limit(10).forEach(g -> sb.append("- [").append(g.level()).append("] ")
                    .append(PiiMasker.mask(g.title()).text()).append(g.dueDate() != null ? " (due " + g.dueDate() + ")" : "").append('\n'));
        }
        return sb.toString();
    }

    // --- Output validation ---

    private static String clip(String s) {
        return s.length() > 255 ? s.substring(0, 255) : s;
    }

    static boolean text(Map<?, ?> m, String key, int maxLen) {
        return m.get(key) instanceof String s && !s.isBlank() && s.length() <= maxLen;
    }

    @SuppressWarnings("unchecked")
    static boolean items(Map<?, ?> m, String key, int min, int max, java.util.function.Predicate<Map<String, Object>> each) {
        if (!(m.get(key) instanceof List<?> list) || list.size() < min || list.size() > max) return false;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> item) || !each.test((Map<String, Object>) item)) return false;
        }
        return true;
    }

    static boolean isoDate(Object v) {
        if (!(v instanceof String s)) return false;
        try {
            LocalDate.parse(s);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean isoDateWithin(Object v, LocalDate from, int days) {
        if (!isoDate(v)) return false;
        LocalDate d = LocalDate.parse((String) v);
        return !d.isBefore(from) && !d.isAfter(from.plusDays(days));
    }

    static boolean positiveNumber(Object v) {
        try {
            return v != null && new BigDecimal(String.valueOf(v)).signum() > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private String buildFallbackCoachReply(ProfileApi.ProfileSummary profile, List<PlanningApi.GoalSummary> goals, String msg) {
        String name = profile.name() != null ? profile.name() : "doʻstim";
        if (goals.isEmpty()) {
            return "Salom, " + name + "! Hozir faol maqsadlaringiz yoʻq. \"" + msg + "\" fikringizni 1 ta yillik maqsad va shu hafta uchun 2 ta kichik vazifaga boʻlib boshlaylik.";
        }
        return "Yaxshi savol, " + name + "! Hozir " + goals.size() + " ta faol maqsadingiz bor (eng birinchisi: \"" + goals.get(0).title()
                + "\"). Bugun shundan 1 ta 45 daqiqalik Q2 (muhim, shoshilinch emas) vazifa ajrating.";
    }
}
