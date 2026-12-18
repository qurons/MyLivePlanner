package uz.mylive.planner.ai.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * USD per million tokens (input, output), from Anthropic's published price list
 * (platform.claude.com/docs/en/about-claude/pricing, checked 2026-12-18). Unknown models are
 * priced at the most expensive listed rate so a budget is never under-counted.
 */
final class LlmPricing {

    private record Rate(BigDecimal in, BigDecimal out) {}

    private static final Map<String, Rate> RATES = Map.of(
            "claude-haiku-5-5", new Rate(new BigDecimal("0.10"), new BigDecimal("0.50")),
            "claude-sonnet-5-5", new Rate(new BigDecimal("2"), new BigDecimal("10")),
            "claude-sonnet-5", new Rate(new BigDecimal("2"), new BigDecimal("10")),
            "claude-opus-5-5", new Rate(new BigDecimal("4"), new BigDecimal("20")),
            "claude-fable-5-2", new Rate(new BigDecimal("8"), new BigDecimal("40")));
    private static final Rate FALLBACK = new Rate(new BigDecimal("10"), new BigDecimal("50"));
    private static final BigDecimal MILLION = new BigDecimal("1000000");

    static BigDecimal cost(String model, int tokensIn, int tokensOut) {
        Rate r = RATES.getOrDefault(model, FALLBACK);
        return r.in().multiply(BigDecimal.valueOf(tokensIn)).add(r.out().multiply(BigDecimal.valueOf(tokensOut)))
                .divide(MILLION, 6, RoundingMode.HALF_UP);
    }

    private LlmPricing() {}
}
