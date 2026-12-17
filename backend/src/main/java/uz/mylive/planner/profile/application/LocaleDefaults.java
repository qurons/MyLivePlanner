package uz.mylive.planner.profile.application;

import java.util.Currency;
import java.util.Locale;
import java.util.Map;

/**
 * First-guess time zone and currency for a new profile, from the client's Accept-Language tag.
 * The app then sends the device's real time zone (and the user picks a currency) through the
 * profile API. Unknown or multi-zone regions fall back to UTC; unknown currency to USD.
 */
record LocaleDefaults(String timezone, String currency) {

    static final LocaleDefaults FALLBACK = new LocaleDefaults("UTC", "USD");

    /** Single-time-zone countries only; others need the device's zone. */
    private static final Map<String, String> REGION_ZONES = Map.ofEntries(
            Map.entry("UZ", "Asia/Tashkent"), Map.entry("KZ", "Asia/Almaty"), Map.entry("KG", "Asia/Bishkek"),
            Map.entry("TJ", "Asia/Dushanbe"), Map.entry("TM", "Asia/Ashgabat"), Map.entry("AZ", "Asia/Baku"),
            Map.entry("TR", "Europe/Istanbul"), Map.entry("DE", "Europe/Berlin"), Map.entry("GB", "Europe/London"),
            Map.entry("FR", "Europe/Paris"), Map.entry("IT", "Europe/Rome"), Map.entry("PL", "Europe/Warsaw"),
            Map.entry("UA", "Europe/Kyiv"), Map.entry("IN", "Asia/Kolkata"), Map.entry("PK", "Asia/Karachi"),
            Map.entry("AE", "Asia/Dubai"), Map.entry("SA", "Asia/Riyadh"), Map.entry("EG", "Africa/Cairo"),
            Map.entry("JP", "Asia/Tokyo"), Map.entry("KR", "Asia/Seoul"), Map.entry("CN", "Asia/Shanghai"),
            Map.entry("NG", "Africa/Lagos"), Map.entry("KE", "Africa/Nairobi"));

    /** Languages spoken almost only in one country, used when the tag has no region. */
    private static final Map<String, String> LANGUAGE_REGIONS = Map.of(
            "uz", "UZ", "tr", "TR", "ja", "JP", "ko", "KR", "pl", "PL", "uk", "UA", "kk", "KZ", "ky", "KG", "tg", "TJ");

    static LocaleDefaults from(String languageTag) {
        if (languageTag == null || languageTag.isBlank()) {
            return FALLBACK;
        }
        Locale locale = Locale.forLanguageTag(languageTag.split(",")[0].trim().replace('_', '-'));
        String region = locale.getCountry();
        if (region.isEmpty()) {
            region = LANGUAGE_REGIONS.getOrDefault(locale.getLanguage(), "");
        }
        if (region.isEmpty()) {
            return FALLBACK;
        }
        String currency;
        try {
            Currency c = Currency.getInstance(Locale.of("", region));
            currency = c == null ? FALLBACK.currency() : c.getCurrencyCode();
        } catch (IllegalArgumentException ex) {
            currency = FALLBACK.currency();
        }
        return new LocaleDefaults(REGION_ZONES.getOrDefault(region, FALLBACK.timezone()), currency);
    }
}
