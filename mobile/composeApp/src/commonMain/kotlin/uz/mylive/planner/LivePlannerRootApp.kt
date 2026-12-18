package uz.mylive.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.module
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.wipeUserData
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.common.InMemoryPreferenceStore
import uz.mylive.planner.core.common.PreferenceStore
import uz.mylive.planner.core.designsystem.i18n.AppLanguage
import uz.mylive.planner.core.designsystem.i18n.AppStrings
import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.ProvideStrings
import uz.mylive.planner.core.network.ProfilePatchDto
import uz.mylive.planner.core.network.PushTokenProvider
import androidx.compose.ui.text.intl.Locale
import kotlinx.coroutines.launch
import uz.mylive.planner.core.database.*
import uz.mylive.planner.core.designsystem.UfqColors
import uz.mylive.planner.core.designsystem.UfqTheme
import uz.mylive.planner.core.network.InMemoryTokenStore
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.network.TokenStore
import uz.mylive.planner.feature.auth.GoogleIdTokenProvider
import uz.mylive.planner.core.sync.SyncChangeApplier
import uz.mylive.planner.core.sync.ConnectivityMonitor
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.sync.SyncScheduler
import uz.mylive.planner.feature.aicoach.AiCoachScreen
import uz.mylive.planner.feature.aicoach.AiCoachStore
import uz.mylive.planner.feature.auth.AuthStore
import uz.mylive.planner.feature.auth.OnboardingScreen
import uz.mylive.planner.feature.finance.FinanceScreen
import uz.mylive.planner.feature.finance.FinanceStore
import uz.mylive.planner.feature.goals.GoalsScreen
import uz.mylive.planner.feature.goals.GoalsStore
import uz.mylive.planner.feature.planner.PlannerScreen
import uz.mylive.planner.feature.planner.PlannerStore
import uz.mylive.planner.feature.today.TodayScreen
import uz.mylive.planner.feature.today.TodayStore
import androidx.compose.foundation.verticalScroll

enum class MainTab {
    TODAY, PLANNER, GOALS, FINANCE, AI;

    fun label(s: AppStrings): String = when (this) {
        TODAY -> s.tabToday
        PLANNER -> s.tabPlanner
        GOALS -> s.tabGoals
        FINANCE -> s.tabFinance
        AI -> s.tabAi
    }
}

private const val PREF_LANGUAGE = "language"
private const val PREF_DARK = "dark_theme"
private const val PREF_AI_FINANCE = "ai_finance_consent"
private const val PREF_OWNER = "local_data_owner"

private enum class LocalDataState { CHECKING, READY, WIPE_FAILED }

/** Shown while local data is being made safe for the signed-in account, or when that failed. */
@Composable
private fun LocalDataGate(failed: Boolean, onRetry: () -> Unit, onSignOut: () -> Unit) {
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), contentAlignment = Alignment.Center) {
        if (!failed) {
            CircularProgressIndicator()
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.localDataWipeFailed, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry) { Text(strings.syncRetryNow) }
                TextButton(onClick = onSignOut) { Text(strings.signOut) }
            }
        }
    }
}

/** The saved choice, else the device language when supported, else English. */
fun initialLanguage(prefs: PreferenceStore, deviceTag: String): AppLanguage =
    prefs.get(PREF_LANGUAGE)?.let { saved -> AppLanguage.entries.firstOrNull { it.name == saved } }
        ?: AppLanguage.fromTag(deviceTag)

fun initPlannerKoin(
    db: PlannerDatabase,
    baseUrl: String,
    tokenStore: TokenStore = InMemoryTokenStore(),
    google: GoogleIdTokenProvider? = null,
    prefs: PreferenceStore = InMemoryPreferenceStore(),
    push: PushTokenProvider = PushTokenProvider { null },
    connectivity: ConnectivityMonitor = ConnectivityMonitor.AlwaysOnline
): KoinApplication {
    return startKoin {
        modules(
            module {
                single { db }
                single { prefs }
                single { push }
                single { PlannerApiClient(baseUrl = baseUrl, tokenStore = tokenStore) }
                single {
                    SyncEngine(
                        db.outboxDao(), db.syncStateDao(), get(), UuidV7.generate(),
                        SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao(), weeklyReviewDao = db.weeklyReviewDao())
                    )
                }
                single { SyncScheduler(get(), connectivity) }
                single { AuthStore(get(), google) }
                single { TodayStore(get(), get(), get()) }
                single { PlannerStore(get(), get()) }
                single { GoalsStore(get(), get(), get()) }
                single { FinanceStore(get(), get(), get()) }
                single { AiCoachStore(get(), get()) }
            }
        )
    }
}

@Composable
fun LivePlannerRootApp(
    koin: KoinApplication,
    skipOnboarding: Boolean = false
) {
    val db = remember { koin.koin.get<PlannerDatabase>() }
    var onboarded by remember { mutableStateOf(skipOnboarding || koin.koin.get<PlannerApiClient>().isSignedIn) }
    var activeTab by remember { mutableStateOf(MainTab.TODAY) }
    val prefs = remember { koin.koin.get<PreferenceStore>() }
    val api = remember { koin.koin.get<PlannerApiClient>() }
    val scope = rememberCoroutineScope()
    var language by remember { mutableStateOf(initialLanguage(prefs, Locale.current.language)) }
    var darkTheme by remember { mutableStateOf(prefs.get(PREF_DARK) == "true") }
    var aiFinanceConsent by remember { mutableStateOf(prefs.get(PREF_AI_FINANCE) == "true") }
    // The server answers (AI replies, errors) in the profile language and keeps the AI consent.
    fun pushProfile(patch: ProfilePatchDto) {
        if (api.isSignedIn) scope.launch { runCatching { api.updateProfile(patch) } }
    }
    var showSettings by remember { mutableStateOf(false) }
    // The server keeps only a hash of the link, so it is shown right after it is made and not stored.
    var calendarLink by remember { mutableStateOf<uz.mylive.planner.core.network.CalendarFeedDto?>(null) }
    var calendarFailed by remember { mutableStateOf(false) }

    // Signed in now, or already at launch? Decides what to do with local data of unknown owner.
    val signedInAtLaunch = remember { api.isSignedIn }
    // Local data belongs to one account: never show or upload another account's rows. Until the
    // wipe of another account's data has succeeded, the main screens stay closed and sync waits.
    var localData by remember { mutableStateOf(LocalDataState.CHECKING) }
    var localDataAttempt by remember { mutableStateOf(0) }
    LaunchedEffect(onboarded, localDataAttempt) {
        if (!onboarded) return@LaunchedEffect
        localData = LocalDataState.CHECKING
        val ready = api.userId?.let { current ->
            claimLocalData(
                recordedOwner = prefs.get(PREF_OWNER),
                currentUser = current,
                freshSignIn = !signedInAtLaunch,
                wipe = { db.wipeUserData() },
                recordOwner = { prefs.put(PREF_OWNER, it) },
            )
        } ?: true
        localData = if (ready) LocalDataState.READY else LocalDataState.WIPE_FAILED
        // Syncs now, on reconnect, after local changes and with backoff after failures (AUD-007).
        if (ready) koin.koin.get<SyncScheduler>().run()
    }

    LaunchedEffect(onboarded) {
        if (onboarded) {
            pushProfile(ProfilePatchDto(locale = language.tag))
            // Push needs a signed-in user; the server then routes alerts to this phone.
            if (api.isSignedIn) scope.launch {
                runCatching { koin.koin.get<PushTokenProvider>().token()?.let { api.registerPushToken(it) } }
            }
        }
    }

    api.languageTag = language.tag
    ProvideStrings(language) {
    val strings = LocalStrings.current
    UfqTheme(darkTheme = darkTheme) {
        if (!onboarded) {
            OnboardingScreen(
                store = remember { koin.koin.get<AuthStore>() },
                onCompleted = { onboarded = true }
            )
        } else if (localData != LocalDataState.READY) {
            LocalDataGate(
                failed = localData == LocalDataState.WIPE_FAILED,
                onRetry = { localDataAttempt++ },
                onSignOut = {
                    api.signOut()
                    onboarded = false
                },
            )
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("My Live Planner", style = MaterialTheme.typography.titleMedium, color = UfqColors.SunDark)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(UfqColors.Night)
                                .clickable { showSettings = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⚙", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Text(
                                        text = tab.label(strings).take(1),
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) UfqColors.Sun else UfqColors.Ink2
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label(strings),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) UfqColors.SunDark else UfqColors.Ink2
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = UfqColors.Sun.copy(alpha = 0.14f)
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    when (activeTab) {
                        MainTab.TODAY -> TodayScreen(remember { koin.koin.get<TodayStore>() })
                        MainTab.PLANNER -> PlannerScreen(remember { koin.koin.get<PlannerStore>() })
                        MainTab.GOALS -> GoalsScreen(remember { koin.koin.get<GoalsStore>() })
                        MainTab.FINANCE -> FinanceScreen(remember { koin.koin.get<FinanceStore>() })
                        MainTab.AI -> AiCoachScreen(remember { koin.koin.get<AiCoachStore>() })
                    }
                }
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text(strings.settingsTitle) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.darkTheme)
                            Switch(checked = darkTheme, onCheckedChange = {
                                darkTheme = it
                                prefs.put(PREF_DARK, it.toString())
                            })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.aiFinanceConsent)
                            Switch(checked = aiFinanceConsent, onCheckedChange = {
                                aiFinanceConsent = it
                                prefs.put(PREF_AI_FINANCE, it.toString())
                                pushProfile(ProfilePatchDto(aiFinanceConsent = it))
                            })
                        }
                        Text(strings.languageLabel, style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { option ->
                                FilterChip(
                                    selected = option == language,
                                    onClick = {
                                        language = option
                                        prefs.put(PREF_LANGUAGE, option.name)
                                        pushProfile(ProfilePatchDto(locale = option.tag))
                                    },
                                    label = { Text(option.nativeName) }
                                )
                            }
                        }
                        if (api.isSignedIn) {
                            CalendarFeedSection(
                                link = calendarLink,
                                failed = calendarFailed,
                                onCreate = {
                                    scope.launch {
                                        runCatching { api.createCalendarFeed() }
                                            .onSuccess { calendarLink = it; calendarFailed = false }
                                            .onFailure { calendarFailed = true }
                                    }
                                },
                                onOff = {
                                    scope.launch {
                                        runCatching { api.revokeCalendarFeed() }
                                            .onSuccess { calendarLink = null; calendarFailed = false }
                                            .onFailure { calendarFailed = true }
                                    }
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettings = false }) { Text(strings.close) }
                }
            )
        }
    }
    }
}


