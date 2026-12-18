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
            assertTrue(s.syncDiagnosticsTitle.isNotBlank() && s.syncStateOffline.isNotBlank() && s.syncRetryNow.isNotBlank())
        }
    }

    @Test
    fun syncReasonCodesGetFriendlyTextWithAGenericFallback() {
        val known = listOf("INVALID_FIELD", "NOT_OWNED", "DOMAIN_RULE", "IMMUTABLE_ENTRY", "MISSING_REFERENCE")
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fallback = s.syncReasonLabel("SOMETHING_NEW")
            assertTrue(fallback.isNotBlank() && fallback != "SOMETHING_NEW")
            known.forEach { code ->
                val label = s.syncReasonLabel(code)
                assertTrue(label != code && label != fallback, "$lang $code")
            }
        }
        assertEquals("not accepted by the server", EnStrings.syncReasonLabel(""))
    }

    @Test
    fun syncEntityCodesGetFriendlyNounsAndUnknownCodesPassThrough() {
        assertEquals("Vazifa", UzStrings.syncEntityLabel("task"))
        assertEquals("Операция", RuStrings.syncEntityLabel("transaction"))
        assertEquals("Habit", EnStrings.syncEntityLabel("habit"))
        AppLanguage.entries.forEach { lang -> assertEquals("budget", stringsFor(lang).syncEntityLabel("budget")) }
        assertEquals("Task: invalid data", EnStrings.syncRejectedItem(EnStrings.syncEntityLabel("task"), EnStrings.syncReasonLabel("INVALID_FIELD")))
    }

    @Test
    fun syncCountsAreGrammatical() {
        assertEquals("1 change waiting to send", EnStrings.syncStateWaiting(1))
        assertEquals("2 changes waiting to send", EnStrings.syncStateWaiting(2))
        assertEquals("5 изменений ждут отправки", RuStrings.syncStateWaiting(5))
        assertEquals("1 изменение не принято. Восстановлена версия с сервера.", RuStrings.syncStateRejected(1))
    }
}
