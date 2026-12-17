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
import uz.mylive.planner.core.database.*
import uz.mylive.planner.core.designsystem.UfqColors
import uz.mylive.planner.core.designsystem.UfqTheme
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.sync.SyncChangeApplier
import uz.mylive.planner.core.sync.SyncEngine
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

enum class MainTab(val label: String) {
    TODAY("Bugun"),
    PLANNER("Reja"),
    GOALS("Maqsadlar"),
    FINANCE("Moliya"),
    AI("AI")
}

fun initPlannerKoin(db: PlannerDatabase, baseUrl: String = "http://10.0.2.2:8080/api/v1"): KoinApplication {
    return startKoin {
        modules(
            module {
                single { db }
                single { PlannerApiClient(baseUrl = baseUrl) }
                single {
                    SyncEngine(
                        db.outboxDao(), db.syncStateDao(), get(), UuidV7.generate(),
                        SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao())
                    )
                }
                single { AuthStore(get()) }
                single { TodayStore(get(), get()) }
                single { PlannerStore(get()) }
                single { GoalsStore(get(), get()) }
                single { FinanceStore(get(), get()) }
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
    var onboarded by remember { mutableStateOf(skipOnboarding) }
    var activeTab by remember { mutableStateOf(MainTab.TODAY) }
    var darkTheme by remember { mutableStateOf(false) }
    var aiFinanceConsent by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        seedDemoDataIfEmpty(db)
    }

    UfqTheme(darkTheme = darkTheme) {
        if (!onboarded) {
            OnboardingScreen(
                store = remember { koin.koin.get<AuthStore>() },
                onCompleted = { onboarded = true }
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
                            Text("KB", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
                                        text = tab.label.take(1),
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) UfqColors.Sun else UfqColors.Ink2
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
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
                title = { Text("Profil va sozlamalar") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Qorongʻi mavzu")
                            Switch(checked = darkTheme, onCheckedChange = { darkTheme = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("AI ga moliya roziligi")
                            Switch(checked = aiFinanceConsent, onCheckedChange = { aiFinanceConsent = it })
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettings = false }) { Text("Yopish") }
                }
            )
        }
    }
}

private suspend fun seedDemoDataIfEmpty(db: PlannerDatabase) {
    if (db.goalDao().observeAll().first().isNotEmpty()) return
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    val goalId = UuidV7.generate(now)
    db.goalDao().upsert(
        GoalEntity(
            id = goalId,
            level = "YEARLY",
            title = "IELTS 7.5 va backend arxitektura chuqurlashtirish",
            why = "Xalqaro loyihalarda ishlash uchun",
            progress = 45.0,
            updatedAt = now
        )
    )
    db.taskDao().upsert(
        TaskEntity(
            id = UuidV7.generate(now),
            goalId = goalId,
            title = "Listening mock test tahlili",
            durationMin = 45,
            quadrant = "Q2",
            isBigRock = true,
            isMit = true,
            updatedAt = now
        )
    )
    db.habitDao().upsert(
        HabitEntity(
            id = UuidV7.generate(now),
            goalId = goalId,
            title = "Har kuni 20 bet mutolaa",
            identityStatement = "Men har kuni oʻqiydigan odamman",
            minimalVersion = "2 bet oʻqish",
            streakCurrent = 7,
            streakBest = 14,
            updatedAt = now
        )
    )
    db.financeDao().upsertAccount(
        AccountEntity(
            id = UuidV7.generate(now),
            type = "CARD",
            name = "Asosiy karta",
            currency = "UZS",
            balance = 2_450_000.0,
            updatedAt = now
        )
    )
}
