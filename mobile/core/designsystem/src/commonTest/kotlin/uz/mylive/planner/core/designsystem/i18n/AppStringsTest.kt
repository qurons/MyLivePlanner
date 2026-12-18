package uz.mylive.planner.core.designsystem.i18n

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppStringsTest {

    @Test
    fun localeTagsMapToSupportedLanguagesWithEnglishAsDefault() {
        assertEquals(AppLanguage.UZ, AppLanguage.fromTag("uz"))
        assertEquals(AppLanguage.UZ, AppLanguage.fromTag("uz-Latn"))
        assertEquals(AppLanguage.RU, AppLanguage.fromTag("ru-RU"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en_US"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("de"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag(null))
    }

    @Test
    fun russianPluralsFollowTheGrammarRules() {
        assertEquals("1 день", RuStrings.streakDays(1))
        assertEquals("3 дня", RuStrings.streakDays(3))
        assertEquals("5 дней", RuStrings.streakDays(5))
        assertEquals("11 дней", RuStrings.streakDays(11))
        assertEquals("21 день", RuStrings.streakDays(21))
        assertEquals("1 day", EnStrings.streakDays(1))
        assertEquals("2 days", EnStrings.streakDays(2))
    }

    @Test
    fun everyLanguageIsComplete() {
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            assertEquals(lang, s.language)
            assertTrue(s.tabToday.isNotBlank() && s.aiGreeting.isNotBlank() && s.taskStatus("DONE") != "DONE")
        }
    }
}
