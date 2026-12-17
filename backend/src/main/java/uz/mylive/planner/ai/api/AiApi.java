package uz.mylive.planner.ai.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface AiApi {

    record UsageSummary(long totalRequests, BigDecimal totalCostUsd, double monthlyBudgetUsd) {}

    record PromptView(UUID id, String promptKey, String locale, int version, String model, int trafficPct, boolean active) {}

    UsageSummary getMonthlyUsageSummary();

    List<PromptView> listPrompts();

    PromptView savePrompt(String promptKey, String locale, String text, String model, int trafficPct, boolean active);
}
