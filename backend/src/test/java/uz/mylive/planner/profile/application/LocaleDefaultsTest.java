package uz.mylive.planner.profile.application;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LocaleDefaultsTest {

    @ParameterizedTest
    @CsvSource({
            "uz-Latn,       Asia/Tashkent,   UZS",
            "uz-Latn-UZ,    Asia/Tashkent,   UZS",
            "de-DE,         Europe/Berlin,   EUR",
            "en-GB,         Europe/London,   GBP",
            "pt-BR,         UTC,             BRL",
            "en-US,         UTC,             USD",
            "ru,            UTC,             USD",
            "en,            UTC,             USD",
            "'tr-TR,tr;q=0.9', Europe/Istanbul, TRY",
            "'',            UTC,             USD",
    })
    void guessesFromLanguageTag(String tag, String zone, String currency) {
        LocaleDefaults d = LocaleDefaults.from(tag);
        assertThat(d.timezone()).isEqualTo(zone);
        assertThat(d.currency()).isEqualTo(currency);
    }
}
