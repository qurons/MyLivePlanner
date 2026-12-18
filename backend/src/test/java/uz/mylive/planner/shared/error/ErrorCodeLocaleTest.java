package uz.mylive.planner.shared.error;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorCodeLocaleTest {

    @Test
    void picksTheFirstLanguageOfAnAcceptLanguageHeader() {
        ErrorCode c = ErrorCode.NOT_FOUND;
        assertThat(c.localizedTitle("ru-RU,ru;q=0.9,en;q=0.8")).isEqualTo(c.localizedTitle("ru"));
        assertThat(c.localizedTitle("en-GB")).isEqualTo(c.localizedTitle("en"));
        assertThat(c.localizedTitle("uz-Latn")).isEqualTo(c.localizedTitle(null));
        assertThat(c.localizedTitle("de-DE")).isEqualTo(c.localizedTitle("en")); // untranslated -> English
        assertThat(c.localizedTitle("ru")).isNotEqualTo(c.localizedTitle("en"));
    }
}
