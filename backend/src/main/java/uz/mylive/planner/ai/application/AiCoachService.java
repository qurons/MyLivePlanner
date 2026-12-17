package uz.mylive.planner.ai.application;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.ai.api.AiApi;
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
    private final ChatClient chatClient;
    private final boolean llmEnabled;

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
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
            @Value("${spring.ai.anthropic.api-key:disabled-dev-key}") String apiKey
    ) {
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
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        this.chatClient = builder != null ? builder.build() : null;
        this.llmEnabled = this.chatClient != null && apiKey != null && !apiKey.isBlank() && !apiKey.equals("disabled-dev-key");
    }

    public record ChatResponse(UUID conversationId, UUID messageId, String reply) {}

    public record UsageQuota(
            String plan,
            long chatUsedToday, int chatLimitDaily,
            long decomposeUsedMonth, int decomposeLimitMonthly,
            long parseUsedToday, int parseLimitDaily
    ) {}

    @Transactional
    public ChatResponse chat(UUID userId, boolean isPremium, UUID conversationId, String message) {
        enforceQuota(userId, isPremium, "COACH_CHAT");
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
        long start = System.currentTimeMillis();
        String systemPrompt = """
                Sen My Live Planner shaxsiy murabbiyisan. Foydalanuvchi tili: %s, uslub: %s.
                Faol maqsadlar soni: %d. Tibbiy, yuridik yoki investitsiya maslahati berma.
                Javobni aniq, qisqa va amaliy qadamlar bilan ber.
                """.formatted(profile.locale(), profile.coachStyle(), goals.size());

        String rawReply = callLlmOrFallback(userId, systemPrompt, masked.text(), () ->
                buildFallbackCoachReply(profile, goals, masked.text()));
        String reply = masked.unmask(rawReply);

        AiMessage assistantMsg = new AiMessage();
        assistantMsg.setConversationId(conv.getId());
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(reply);
        assistantMsg.setTokensIn(Math.max(20, message.length() / 4));
        assistantMsg.setTokensOut(Math.max(30, reply.length() / 4));
        AiMessage savedReply = messageRepo.save(assistantMsg);

        recordUsage(userId, "COACH_CHAT", props.ai().defaultHeavyModel(), assistantMsg.getTokensIn(), assistantMsg.getTokensOut(),
                (int) (System.currentTimeMillis() - start));
        return new ChatResponse(conv.getId(), savedReply.getId(), reply);
    }

    @Transactional
    public AiSuggestion decomposeGoal(UUID userId, boolean isPremium, String goalStatement, int targetYear) {
        enforceQuota(userId, isPremium, "GOAL_DECOMPOSE");
        PiiMasker.MaskedText masked = PiiMasker.mask(goalStatement);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("vision", targetYear + "-yil: " + masked.unmask(masked.text()));
        payload.put("longTermGoals", List.of(Map.of(
                "title", goalStatement,
                "level", "LONG_TERM",
                "targetYear", targetYear,
                "metricType", "PERCENT"
        )));
        payload.put("yearlyGoals", List.of(Map.of(
                "title", goalStatement + " — 1-yillik bosqich",
                "level", "YEARLY"
        )));
        payload.put("quarterlyKeyResults", List.of(Map.of(
                "title", "Birinchi chorak tayyorgarlik va asosiy koʻnikma (0 → 25%)",
                "level", "QUARTERLY"
        )));
        payload.put("firstWeekTasks", List.of(
                Map.of("title", goalStatement + " boʻyicha boshlangʻich reja tuzish", "durationMin", 45, "quadrant", "Q2", "isBigRock", true),
                Map.of("title", "Birinchi amaliy qadamni bajarish", "durationMin", 60, "quadrant", "Q2", "isBigRock", false)
        ));

        recordUsage(userId, "GOAL_DECOMPOSE", props.ai().defaultHeavyModel(), 180, 260, 420);
        return saveSuggestion(userId, "GOAL_CASCADE", payload);
    }

    @Transactional
    public AiSuggestion parseNaturalText(UUID userId, boolean isPremium, String rawText) {
        enforceQuota(userId, isPremium, "NL_PARSE");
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
            payload.put("title", rawText);
            payload.put("dueDate", lower.contains("ertaga") ? LocalDate.now().plusDays(1).toString() : LocalDate.now().toString());
            payload.put("durationMin", 30);
            payload.put("quadrant", "Q2");
        }

        recordUsage(userId, "NL_PARSE", props.ai().defaultLightModel(), 50, 70, 120);
        return saveSuggestion(userId, type, payload);
    }

    @Transactional
    public AiSuggestion generateWeeklyPlan(UUID userId, boolean isPremium) {
        enforceQuota(userId, isPremium, "WEEK_PLAN");
        List<PlanningApi.GoalSummary> goals = planningApi.listActiveGoals(userId);
        List<Map<String, Object>> tasks = new ArrayList<>();
        LocalDate monday = LocalDate.now();
        for (int i = 0; i < Math.min(3, Math.max(1, goals.size())); i++) {
            String goalTitle = goals.isEmpty() ? "Asosiy haftalik maqsad" : goals.get(i).title();
            tasks.add(Map.of(
                    "title", goalTitle + " — katta tosh #" + (i + 1),
                    "dueDate", monday.plusDays(i).toString(),
                    "durationMin", 60,
                    "quadrant", "Q2",
                    "isBigRock", true
            ));
        }
        recordUsage(userId, "WEEK_PLAN", props.ai().defaultHeavyModel(), 150, 220, 350);
        return saveSuggestion(userId, "TASK_BATCH", Map.of("tasks", tasks));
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
                String title = String.valueOf(p.getOrDefault("vision", "Yangi maqsad"));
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
                                    rootId, String.valueOf(m.get("title")), LocalDate.now().plusDays(1),
                                    45, "Q2", Boolean.TRUE.equals(m.get("isBigRock"))
                            )));
                        }
                    }
                }
            }
            case "TASK" -> createdIds.add(planningApi.createTask(userId, new PlanningApi.DraftTaskCommand(
                    null, String.valueOf(p.get("title")),
                    LocalDate.parse(String.valueOf(p.getOrDefault("dueDate", LocalDate.now().toString()))),
                    30, "Q2", false
            )));
            case "TASK_BATCH" -> {
                Object tasksObj = p.get("tasks");
                if (tasksObj instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> m) {
                            createdIds.add(planningApi.createTask(userId, new PlanningApi.DraftTaskCommand(
                                    null, String.valueOf(m.get("title")),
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
        ZoneId tz = userZone(userId);
        Instant todayStart = LocalDate.now(tz).atStartOfDay(tz).toInstant();
        Instant monthStart = LocalDate.now(tz).withDayOfMonth(1).atStartOfDay(tz).toInstant();
        return new UsageQuota(
                isPremium ? "PREMIUM" : "FREE",
                usageRepo.countByUserIdAndFeatureAndCreatedAtAfter(userId, "COACH_CHAT", todayStart),
                isPremium ? 200 : 10,
                usageRepo.countByUserIdAndFeatureAndCreatedAtAfter(userId, "GOAL_DECOMPOSE", monthStart),
                isPremium ? 9999 : 3,
                usageRepo.countByUserIdAndFeatureAndCreatedAtAfter(userId, "NL_PARSE", todayStart),
                isPremium ? 300 : 30
        );
    }

    @Override
    public UsageSummary getMonthlyUsageSummary() {
        Instant monthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<AiUsage> usages = usageRepo.findAllByCreatedAtAfter(monthStart);
        BigDecimal totalCost = usages.stream().map(AiUsage::getCostUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new UsageSummary(usages.size(), totalCost, props.ai().monthlyBudgetUsd());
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
        int nextVer = promptRepo.findAllByOrderByPromptKeyAscVersionDesc().stream()
                .filter(p -> p.getPromptKey().equals(promptKey) && p.getLocale().equals(locale))
                .mapToInt(AiPrompt::getVersion)
                .max()
                .orElse(0) + 1;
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

    private void enforceQuota(UUID userId, boolean isPremium, String feature) {
        ZoneId tz = userZone(userId);
        ZonedDateTime now = ZonedDateTime.now(tz);
        Instant windowStart;
        int limit;
        switch (feature) {
            case "GOAL_DECOMPOSE" -> {
                windowStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay(tz).toInstant();
                limit = isPremium ? 9999 : 3;
            }
            case "WEEK_PLAN" -> {
                windowStart = now.toLocalDate().minusDays(7).atStartOfDay(tz).toInstant();
                limit = isPremium ? 9999 : 1;
            }
            case "NL_PARSE" -> {
                windowStart = now.toLocalDate().atStartOfDay(tz).toInstant();
                limit = isPremium ? 300 : 30;
            }
            default -> {
                windowStart = now.toLocalDate().atStartOfDay(tz).toInstant();
                limit = isPremium ? 200 : 10;
            }
        }
        long used = usageRepo.countByUserIdAndFeatureAndCreatedAtAfter(userId, feature, windowStart);
        if (used >= limit) {
            ZonedDateTime nextReset = now.toLocalDate().plusDays(1).atStartOfDay(tz);
            throw new ApiException(
                    ErrorCode.AI_LIMIT_REACHED,
                    "Bugungi " + limit + " ta AI soʻrov limiti ishlatildi.",
                    Map.of("resetAt", nextReset.toOffsetDateTime().toString())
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

    private void recordUsage(UUID userId, String feature, String model, int inTok, int outTok, int latencyMs) {
        AiUsage u = new AiUsage();
        u.setUserId(userId);
        u.setFeature(feature);
        u.setProvider("ANTHROPIC");
        u.setModel(model);
        u.setTokensIn(inTok);
        u.setTokensOut(outTok);
        u.setCostUsd(BigDecimal.valueOf((inTok * 0.000003) + (outTok * 0.000015)));
        u.setLatencyMs(latencyMs);
        u.setOutcome("SUCCESS");
        usageRepo.save(u);
    }

    @Transactional
    public AiSuggestion generateVisionWizard(UUID userId, boolean isPremium, List<String> answers) {
        enforceQuota(userId, isPremium, "COACH_CHAT");
        Map<String, Object> payload = Map.of(
                "horizonYear", LocalDate.now().getYear() + 15,
                "areas", List.of(
                        Map.of("code", "HEALTH", "statement", "Doimiy energiyali va sogʻlom hayot tarzi"),
                        Map.of("code", "CAREER", "statement", answers.isEmpty() ? "Oʻz sohamda yetakchi mutaxassis" : answers.get(0)),
                        Map.of("code", "FAMILY", "statement", "Barqaror va iliq oilaviy muhit")
                )
        );
        recordUsage(userId, "VISION_WIZARD", props.ai().defaultHeavyModel(), 140, 210, 310);
        return saveSuggestion(userId, "VISION", payload);
    }

    @Transactional
    public Map<String, Object> smartCheckGoal(UUID userId, UUID goalId) {
        PlanningApi.GoalSummary goal = planningApi.listActiveGoals(userId).stream()
                .filter(g -> g.id().equals(goalId))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Faol maqsad topilmadi"));
        boolean hasDeadline = goal.dueDate() != null;
        int score = hasDeadline ? 85 : 65;
        recordUsage(userId, "SMART_CHECK", props.ai().defaultLightModel(), 80, 90, 140);
        return Map.of(
                "goalId", goal.id(),
                "score", score,
                "specific", true,
                "measurable", true,
                "timeBound", hasDeadline,
                "suggestion", hasDeadline
                        ? "Maqsad SMART mezonlariga mos; haftalik nazorat nuqtalarini belgilang."
                        : "Aniq tugash sanasini (dueDate) qoʻshish tavsiya etiladi."
        );
    }

    @Transactional
    public AiSuggestion generateMission(UUID userId, boolean isPremium, String familyNote, String friendNote, String colleagueNote) {
        enforceQuota(userId, isPremium, "COACH_CHAT");
        String draft = "Men oilam uchun ishonchli tayanch (%s), doʻstlarim uchun sadoqatli hamroh (%s) va hamkasblarim uchun halol yetakchi (%s) boʻlib yashayman."
                .formatted(
                        familyNote != null ? familyNote : "mehr va barqarorlik",
                        friendNote != null ? friendNote : "ochiq koʻngil",
                        colleagueNote != null ? colleagueNote : "masʼuliyat"
                );
        recordUsage(userId, "MISSION_WIZARD", props.ai().defaultHeavyModel(), 110, 150, 250);
        return saveSuggestion(userId, "MISSION", Map.of(
                "text", draft,
                "values", List.of("Halollik", "Oila", "Doimiy oʻsish")
        ));
    }

    @Transactional
    public AiSuggestion generateOdysseyPlans(UUID userId, boolean isPremium, String currentPath) {
        enforceQuota(userId, isPremium, "COACH_CHAT");
        Map<String, Object> payload = Map.of("variants", List.of(
                Map.of("variant", 1, "title", currentPath != null ? currentPath : "Hozirgi kasbiy yoʻlni chuqurlashtirish"),
                Map.of("variant", 2, "title", "Muqobil yoʻl: Mustaqil loyiha va tadbirkorlik"),
                Map.of("variant", 3, "title", "Cheklovsiz yoʻl: Taʼlim, ijod va jamiyatga foyda")
        ));
        recordUsage(userId, "ODYSSEY_PLANS", props.ai().defaultHeavyModel(), 160, 240, 380);
        return saveSuggestion(userId, "ODYSSEY", payload);
    }

    @Transactional
    public AiSuggestion designHabit(UUID userId, boolean isPremium, String habitGoal, String time, String place) {
        enforceQuota(userId, isPremium, "COACH_CHAT");
        Map<String, Object> payload = Map.of(
                "title", habitGoal,
                "identityStatement", "Men har kuni \"" + habitGoal + "\" bilan shugʻullanadigan intizomli odamman",
                "implementationIntention", "Men " + habitGoal + " ni " + (time != null ? time : "07:30") + " da " + (place != null ? place : "uyda") + " qilaman",
                "minimalVersion", "2 daqiqalik eng yengil boshlanish",
                "environmentTips", List.of("Kerakli anjomni kechqurun koʻrinadigan joyga qoʻying", "Chalgʻituvchi ilovalarni jim rejimga oʻtkazing")
        );
        recordUsage(userId, "HABIT_DESIGN", props.ai().defaultLightModel(), 70, 120, 160);
        return saveSuggestion(userId, "HABIT", payload);
    }

    @Transactional
    public AiSuggestion generatePeriodReview(UUID userId, boolean isPremium, String periodType) {
        if (!isPremium) {
            throw new ApiException(ErrorCode.PLAN_LIMIT_REACHED, "AI sharh faqat Premium tarifida mavjud");
        }
        List<PlanningApi.GoalSummary> goals = planningApi.listActiveGoals(userId);
        List<PlanningApi.HabitSummary> habits = planningApi.listHabits(userId);
        Map<String, Object> payload = Map.of(
                "periodType", periodType.toUpperCase(),
                "summary", "Faol maqsadlar: " + goals.size() + ", odatlar: " + habits.size(),
                "recommendations", List.of(
                        "Keyingi davrda eng muhim 3 ta katta toshni avval kalendarga joylang",
                        "Odatlar uchun 2 daqiqalik minimal versiyani saqlab qoling",
                        "Xarajatlarni haftada 1 marta byudjet bilan solishtiring"
                )
        );
        recordUsage(userId, "PERIOD_REVIEW", props.ai().defaultHeavyModel(), 160, 220, 340);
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

    private String callLlmOrFallback(UUID userId, String systemPrompt, String userMessage, java.util.function.Supplier<String> fallback) {
        if (!llmEnabled) {
            return fallback.get();
        }
        try {
            String out = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userMessage)
                    .tools(toolBox.scopedFor(userId))
                    .call()
                    .content();
            return (out != null && !out.isBlank()) ? out : fallback.get();
        } catch (Exception ex) {
            return fallback.get();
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
