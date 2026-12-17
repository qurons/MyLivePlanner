package uz.mylive.planner.finance.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public interface FinanceApi {

    record FinanceSummary(
            String currency,
            BigDecimal totalIncome,
            BigDecimal totalExpense,
            BigDecimal totalBalance,
            BigDecimal monthlyBudgetLimit,
            BigDecimal monthlyBudgetRemaining,
            BigDecimal dailySafeSpend
    ) {}

    record DraftTransactionCommand(
            UUID accountId,
            String type,
            BigDecimal amount,
            String currency,
            UUID categoryId,
            Instant occurredAt,
            String note,
            UUID goalId,
            String source
    ) {}

    record DraftSavingsCommand(
            UUID goalId,
            String title,
            BigDecimal targetAmount,
            String currency,
            LocalDate dueDate
    ) {}

    FinanceSummary getMonthlySummary(UUID userId);

    UUID createTransaction(UUID userId, DraftTransactionCommand command);

    UUID createSavingsGoal(UUID userId, DraftSavingsCommand command);
}
