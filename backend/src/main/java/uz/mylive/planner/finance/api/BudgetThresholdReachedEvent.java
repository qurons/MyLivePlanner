package uz.mylive.planner.finance.api;

import java.math.BigDecimal;
import java.util.UUID;

public record BudgetThresholdReachedEvent(
        UUID userId,
        UUID categoryId,
        String periodMonth,
        int thresholdPercent,
        BigDecimal spent,
        BigDecimal limitAmount
) {
}
