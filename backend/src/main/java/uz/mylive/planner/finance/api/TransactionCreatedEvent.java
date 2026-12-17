package uz.mylive.planner.finance.api;

import java.math.BigDecimal;
import java.util.UUID;

public record TransactionCreatedEvent(UUID userId, UUID transactionId, String type, BigDecimal amountBase, String currency) {
}
