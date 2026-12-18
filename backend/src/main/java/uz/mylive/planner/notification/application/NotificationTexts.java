package uz.mylive.planner.notification.application;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Title and body of each notification type, in the user's language. Unknown types are not sent. */
public final class NotificationTexts {

    public record Text(String title, String body) {}

    private NotificationTexts() {}

    public static Optional<Text> render(String type, Map<String, Object> payload, String locale) {
        String lang = locale == null ? "uz" : locale.toLowerCase().substring(0, Math.min(2, locale.length()));
        return switch (type) {
            case "BUDGET_THRESHOLD_80", "BUDGET_THRESHOLD_100" -> Optional.of(budget(type.endsWith("100"), payload, lang));
            default -> Optional.empty();
        };
    }

    private static Text budget(boolean exceeded, Map<String, Object> p, String lang) {
        String amounts = money(p.get("spent")) + " / " + money(p.get("limitAmount"));
        return switch (lang) {
            case "ru" -> exceeded
                    ? new Text("Бюджет исчерпан", "Потрачено " + amounts + ". Посмотрите, что можно отложить.")
                    : new Text("Израсходовано 80% бюджета", "Потрачено " + amounts + " в этом месяце.");
            case "en" -> exceeded
                    ? new Text("Budget used up", "Spent " + amounts + ". See what can wait.")
                    : new Text("80% of a budget used", "Spent " + amounts + " this month.");
            default -> exceeded
                    ? new Text("Byudjet tugadi", amounts + " sarflandi. Nimani keyinga qoldirish mumkinligini koʻring.")
                    : new Text("Byudjetning 80% sarflandi", "Bu oy " + amounts + " sarflandi.");
        };
    }

    static String money(Object value) {
        if (value == null) return "0";
        BigDecimal amount = new BigDecimal(value.toString());
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.##", sym).format(amount);
    }
}
