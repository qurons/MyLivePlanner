package uz.mylive.planner.shared.security;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Masks phone numbers, emails, and card-like sequences before sending context to external LLMs (TZ 6.2).
 */
public final class PiiMasker {

    private static final Pattern PHONE_PATTERN = Pattern.compile("\\+?998[\\s-]?\\d{2}[\\s-]?\\d{3}[\\s-]?\\d{2}[\\s-]?\\d{2}|\\+?\\d{10,15}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b");

    private PiiMasker() {
    }

    public record MaskedText(String text, Map<String, String> tokens) {
        public String unmask(String response) {
            if (response == null || tokens.isEmpty()) {
                return response;
            }
            String result = response;
            for (Map.Entry<String, String> entry : tokens.entrySet()) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
            return result;
        }
    }

    public static MaskedText mask(String input) {
        if (input == null || input.isBlank()) {
            return new MaskedText(input, Map.of());
        }
        Map<String, String> tokens = new LinkedHashMap<>();
        String current = replacePattern(input, CARD_PATTERN, "CARD", tokens);
        current = replacePattern(current, EMAIL_PATTERN, "EMAIL", tokens);
        current = replacePattern(current, PHONE_PATTERN, "PHONE", tokens);
        return new MaskedText(current, Map.copyOf(tokens));
    }

    private static String replacePattern(String input, Pattern pattern, String prefix, Map<String, String> tokens) {
        Matcher matcher = pattern.matcher(input);
        StringBuilder sb = new StringBuilder();
        int idx = 1;
        while (matcher.find()) {
            String original = matcher.group();
            String token = "[[" + prefix + "_" + idx++ + "]]";
            tokens.put(token, original);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(token));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
