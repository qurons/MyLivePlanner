package uz.mylive.planner.core.designsystem.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Every user-facing string of the app. Each language is one instance of this class, so a missing
 * translation is a compile error. Screens read [LocalStrings]; stores (outside composition) read
 * [I18n.current].
 */
data class AppStrings(
    val language: AppLanguage,
    // Shell
    val tabToday: String,
    val tabPlanner: String,
    val tabGoals: String,
    val tabFinance: String,
    val tabAi: String,
    val settingsTitle: String,
    val darkTheme: String,
    val aiFinanceConsent: String,
    val languageLabel: String,
    val calendarTitle: String,
    val calendarHint: String,
    val calendarCreate: String,
    val calendarOpen: String,
    val calendarOff: String,
    val calendarError: String,
    val close: String,
    val save: String,
    val cancel: String,
    // AI coach
    val aiTitle: String,
    val aiGreeting: String,
    val aiDraftFallback: (String) -> String,
    /** AI requests left today, as the server counts them: (left, limit). */
    val aiQuotaLeft: (Int, Int) -> String,
    /** The AI limit is used up; the argument is when it resets, already formatted. */
    val aiLimitReached: (String) -> String,
    val aiYearlyStep: (String) -> String,
    val aiWeekTask: (String) -> String,
    val aiAccepted: String,
    val aiPendingBadge: String,
    val aiYearlyGoal: (String) -> String,
    val aiFirstWeekTask: (String) -> String,
    val accept: String,
    val reject: String,
    val aiInputHint: String,
    val send: String,
    // Sign-in and onboarding
    val tagline: String,
    val onboardingStep0: String,
    val onboardingStep1: String,
    val onboardingStep2: String,
    val signInTitle: String,
    val signingIn: String,
    val signInGoogle: String,
    val tryAsGuest: String,
    val googleUnavailable: String,
    val googleFailed: String,
    val serverUnreachable: String,
    val rateLife: String,
    val areaHealth: String,
    val areaWork: String,
    val areaPlay: String,
    val areaLove: String,
    val continueLabel: String,
    val missionTitle: String,
    val missionPrompt: String,
    val missionLabel: String,
    val startPlanning: String,
    // Money
    val financeTitle: String,
    val transactionsTab: String,
    val budgetTab: String,
    val totalBalance: String,
    val monthExpense: (String) -> String,
    val quickEntry: String,
    val quickEntryHint: String,
    val add: String,
    val recentTransactions: String,
    val monthlyBudgets: String,
    val savingsGoals: String,
    val perMonthNeeded: (String) -> String,
    val cashAccount: String,
    val noBudgets: String,
    val noSavingsGoals: String,
    // Goals
    val goalsTitle: String,
    val addGoal: String,
    val treeTab: String,
    val lifeMapTab: String,
    val odysseyTab: String,
    val newGoal: String,
    val goalName: String,
    val goalWhy: String,
    val noLifeAreas: String,
    val noVisionYet: String,
    val noOdyssey: String,
    val odysseyVariant: (Int) -> String,
    val odysseyScores: (Int, Int, Int, Int) -> String,
    val chosen: String,
    // Habits
    val habitBuilderTitle: String,
    val habitName: String,
    val habitIdentity: String,
    val habitMinimal: String,
    val createHabit: String,
    // Planner
    val plannerTitle: String,
    val weeklyPlan: String,
    val weeklyReview: String,
    val q2Label: String,
    val q2Share: (Int) -> String,
    val bigRock: String,
    val taskMeta: (Int, String) -> String,
    val taskStatus: (String) -> String,
    val lessonsTitle: String,
    val lessonLabel: String,
    val influenceLabel: String,
    val sharpenSaw: String,
    val renewPhysical: String,
    val renewMental: String,
    val renewSocial: String,
    val renewSpiritual: String,
    val reviewSaved: String,
    val saveReview: String,
    // Today
    val synced: String,
    val syncPending: (Int) -> String,
    val syncing: String,
    val offline: String,
    val todayTitle: String,
    val todaySubtitle: String,
    val mitTitle: String,
    val mitEmpty: String,
    val minutesQuadrant: (Int, String) -> String,
    val todayHabits: String,
    val addHabit: String,
    val noHabits: String,
    val twoMinuteVersion: (String) -> String,
    val streakDays: (Int) -> String,
    val activeGoals: String,
    val todayMoney: String,
    val todaySpent: String,
    val todayAllowed: String,
    val approxInBase: (String) -> String,
    val noFinanceYet: String,
    val noBudgetSet: String,
    val q2NoTasksThisWeek: String,
    val weekOf: (String) -> String,
    val coachTipTitle: String,
    val coachTipDefault: String,
    val quickAddTask: String,
    val taskName: String,
    // Sync diagnostics
    val syncBadgeSignIn: String,
    val syncBadgeAttention: String,
    val syncDiagnosticsTitle: String,
    val syncStateUpToDate: String,
    val syncStateWaiting: (Int) -> String,
    val syncStateSyncing: String,
    val syncStateOffline: String,
    val syncStateSignIn: String,
    val syncStateServer: String,
    val syncStateRejected: (Int) -> String,
    val syncLastSynced: (String) -> String,
    val syncNeverSynced: String,
    val syncFailedAttempts: (Int) -> String,
    val syncRejectedItem: (String, String) -> String,
    /** Server rejection reason code (INVALID_FIELD, NOT_OWNED, ...) to friendly text; generic text otherwise. */
    val syncReasonLabel: (String) -> String,
    /** Sync entity code (task, habit, goal, account, transaction) to a friendly noun; the code itself otherwise. */
    val syncEntityLabel: (String) -> String,
    val syncRetryNow: String,
    val syncDismiss: String,
    val syncClose: String,
    /** Another account's data could not be removed from this device, so the app stays closed. */
    val localDataWipeFailed: String,
    val signOut: String,
    /** Per rejected change: put it back in the queue / drop it and keep the server copy (AUD-004). */
    val syncRetryChange: String,
    val syncDiscardChange: String,
)

enum class AppLanguage(val tag: String, val nativeName: String) {
    UZ("uz-Latn", "Oʻzbekcha"),
    RU("ru", "Русский"),
    EN("en", "English");

    companion object {
        /** Maps a locale tag ("uz", "uz-Latn", "ru-RU", "en-US") to a supported language; English otherwise. */
        fun fromTag(tag: String?): AppLanguage {
            val lang = tag?.substringBefore('-')?.substringBefore('_')?.lowercase()
            return entries.firstOrNull { it.tag.substringBefore('-') == lang } ?: EN
        }
    }
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.UZ -> UzStrings
    AppLanguage.RU -> RuStrings
    AppLanguage.EN -> EnStrings
}

/** The language in use, for code outside composition (stores, view models). */
object I18n {
    var current: AppStrings = UzStrings
}

val LocalStrings = staticCompositionLocalOf { UzStrings }

@Composable
fun ProvideStrings(language: AppLanguage, content: @Composable () -> Unit) {
    val strings = stringsFor(language)
    I18n.current = strings
    CompositionLocalProvider(LocalStrings provides strings, content = content)
}

/** Russian plural: 1 день, 2 дня, 5 дней. */
internal fun ruPlural(n: Int, one: String, few: String, many: String): String {
    val mod10 = n % 10
    val mod100 = n % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}
