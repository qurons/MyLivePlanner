package uz.mylive.planner.feature.today

import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.I18n
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.*
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.network.FinanceSummaryDto
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.feature.finance.dayRange
import uz.mylive.planner.feature.finance.expenseTotals
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uz.mylive.planner.core.sync.SyncDiagnostics
import uz.mylive.planner.core.sync.SyncStatus
import uz.mylive.planner.core.sync.enqueueHabitCheckin
import uz.mylive.planner.feature.habits.HabitWizardCard

data class TodayUiState(
    val mitTasks: List<TaskEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    /** Today's expenses per currency, exact (minor units); empty when nothing was spent. */
    val todaySpentTotals: Map<String, Long> = emptyMap(),
    /** The currency to show a zero in; null when the user has no accounts yet. */
    val primaryCurrency: String? = null,
    /** The server's month figures; its daily safe spend counts only when a budget is set. */
    val financeSummary: FinanceSummaryDto? = null,
    val syncStatus: SyncStatus = SyncStatus.SYNCED,
    val pendingOutboxCount: Int = 0,
    val syncDiagnostics: SyncDiagnostics = SyncDiagnostics(
        status = SyncStatus.SYNCED,
        pendingCount = 0,
        lastSyncedAtMs = null,
        lastAttemptAtMs = null,
        lastFailure = null,
        consecutiveFailures = 0,
        rejections = emptyList()
    ),
    val aiTip: String? = null
)

sealed interface TodayIntent {
    data class ToggleTask(val task: TaskEntity) : TodayIntent
    data class CheckHabit(val habit: HabitEntity) : TodayIntent
    data class QuickAddTask(val title: String) : TodayIntent
    data object TriggerSync : TodayIntent
    data object DismissSyncRejections : TodayIntent
    data class RetryRejectedChange(val changeId: String) : TodayIntent
    data class DiscardRejectedChange(val changeId: String) : TodayIntent
}

class TodayStore(
    val db: PlannerDatabase,
    val syncEngine: SyncEngine,
    private val api: PlannerApiClient? = null,
    private val clock: kotlin.time.Clock = kotlin.time.Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : MviStore<TodayUiState, TodayIntent, Unit>(TodayUiState()) {

    init {
        // Today's money comes from real records only (AUD-009): nothing recorded shows an empty state.
        scope.launch {
            combine(db.financeDao().observeAccounts(), db.financeDao().observeTransactions()) { accounts, txs ->
                val tz = timeZone()
                expenseTotals(txs, dayRange(clock.todayIn(tz), tz)) to accounts.firstOrNull()?.currency
            }.collect { (spent, currency) ->
                setState { copy(todaySpentTotals = spent, primaryCurrency = currency) }
            }
        }
        refreshFinanceSummary()
        scope.launch {
            combine(
                db.taskDao().observeAll(),
                db.habitDao().observeAll(),
                db.goalDao().observeAll(),
                syncEngine.observeDiagnostics()
            ) { tasks, habits, goals, diagnostics ->
                TodayUiState(
                    mitTasks = tasks.take(5),
                    habits = habits,
                    goals = goals,
                    syncStatus = diagnostics.status,
                    pendingOutboxCount = diagnostics.pendingCount,
                    syncDiagnostics = diagnostics
                )
            }.collect { next ->
                setState {
                    next.copy(todaySpentTotals = todaySpentTotals, primaryCurrency = primaryCurrency, financeSummary = financeSummary)
                }
            }
        }
    }

    private fun refreshFinanceSummary() {
        val client = api?.takeIf { it.isSignedIn } ?: return
        scope.launch {
            runCatching { client.financeSummary("MONTH", clock.todayIn(timeZone()).toString()) }
                .onSuccess { summary -> setState { copy(financeSummary = summary) } }
        }
    }

    override fun onIntent(intent: TodayIntent) {
        scope.launch {
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            when (intent) {
                is TodayIntent.ToggleTask -> {
                    val nextStatus = if (intent.task.status == "DONE") "TODO" else "DONE"
                    db.taskDao().updateStatus(intent.task.id, nextStatus, now)
                    syncEngine.enqueueChange(
                        UuidV7.generate(now), "task", intent.task.id, "UPSERT",
                        buildJsonObject { put("id", intent.task.id); put("status", nextStatus) }.toString(), now
                    )
                }
                is TodayIntent.CheckHabit -> {
                    val done = !intent.habit.doneToday
                    val nextStreak = if (done) intent.habit.streakCurrent + 1 else (intent.habit.streakCurrent - 1).coerceAtLeast(0)
                    db.habitDao().upsert(
                        intent.habit.copy(
                            doneToday = done,
                            streakCurrent = nextStreak,
                            streakBest = maxOf(intent.habit.streakBest, nextStreak),
                            updatedAt = now
                        )
                    )
                    // The server keeps the daily log and the streaks; other devices get them on pull.
                    syncEngine.enqueueHabitCheckin(intent.habit.id, done, now)
                }
                is TodayIntent.QuickAddTask -> {
                    if (intent.title.isBlank()) return@launch
                    val id = UuidV7.generate(now)
                    db.taskDao().upsert(
                        TaskEntity(id = id, title = intent.title.trim(), isMit = true, updatedAt = now)
                    )
                    syncEngine.enqueueChange(
                        UuidV7.generate(now), "task", id, "UPSERT",
                        buildJsonObject { put("id", id); put("title", intent.title.trim()); put("isMit", true) }.toString(), now
                    )
                }
                TodayIntent.TriggerSync -> {
                    syncEngine.synchronize()
                    refreshFinanceSummary()
                }
                TodayIntent.DismissSyncRejections -> syncEngine.dismissRejections()
                is TodayIntent.RetryRejectedChange -> syncEngine.retryRejected(intent.changeId)
                is TodayIntent.DiscardRejectedChange -> syncEngine.discardRejected(intent.changeId)
            }
        }
    }
}

@Composable
fun TodayScreen(store: TodayStore) {
    val state by store.state.collectAsState()
    var showQuickAdd by remember { mutableStateOf(false) }
    var showHabitWizard by remember { mutableStateOf(false) }
    var quickTitle by remember { mutableStateOf("") }
    var showSyncDiagnostics by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showQuickAdd = true },
                containerColor = UfqColors.Sun,
                contentColor = Color.White
            ) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(LocalStrings.current.todayTitle, style = MaterialTheme.typography.headlineLarge)
                        Text(LocalStrings.current.todaySubtitle, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                    }
                    val strings = LocalStrings.current
                    val badgeText = syncBadgeText(state.syncDiagnostics, strings)
                    UfqBadge(
                        text = badgeText,
                        backgroundColor = syncBadgeColor(syncBadgeTone(state.syncDiagnostics.recoveryState)),
                        modifier = Modifier
                            .semantics { contentDescription = "${strings.syncDiagnosticsTitle}: $badgeText" }
                            .clickable(role = Role.Button) { showSyncDiagnostics = true }
                    )
                }
            }

            item {
                UfqNightCard {
                    Text(LocalStrings.current.mitTitle, style = MaterialTheme.typography.titleMedium, color = UfqColors.Gold)
                    Spacer(Modifier.height(10.dp))
                    if (state.mitTasks.isEmpty()) {
                        Text(LocalStrings.current.mitEmpty, color = Color.White.copy(alpha = 0.75f))
                    } else {
                        state.mitTasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { store.onIntent(TodayIntent.ToggleTask(task)) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.status == "DONE",
                                    onCheckedChange = { store.onIntent(TodayIntent.ToggleTask(task)) },
                                    colors = CheckboxDefaults.colors(checkedColor = UfqColors.Teal, uncheckedColor = Color.White)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(task.title, fontWeight = FontWeight.Medium)
                                    Text(LocalStrings.current.minutesQuadrant(task.durationMin, task.quadrant), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                UfqCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalStrings.current.todayHabits, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showHabitWizard = true }) {
                            Text(LocalStrings.current.addHabit, color = UfqColors.SunDark)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (state.habits.isEmpty()) {
                        Text(LocalStrings.current.noHabits, color = UfqColors.Ink2)
                    } else {
                        state.habits.forEach { habit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { store.onIntent(TodayIntent.CheckHabit(habit)) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = habit.doneToday,
                                        onCheckedChange = { store.onIntent(TodayIntent.CheckHabit(habit)) }
                                    )
                                    Column {
                                        Text(habit.title, fontWeight = FontWeight.Medium)
                                        habit.minimalVersion?.let {
                                            Text(LocalStrings.current.twoMinuteVersion(it), style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                                        }
                                    }
                                }
                                UfqBadge(text = LocalStrings.current.streakDays(habit.streakCurrent), backgroundColor = UfqColors.Gold, contentColor = UfqColors.Ink)
                            }
                        }
                    }
                }
            }

            if (state.goals.isNotEmpty()) {
                item {
                    Text(LocalStrings.current.activeGoals, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.goals) { goal ->
                            UfqCard(modifier = Modifier.width(230.dp)) {
                                Text(goal.level, style = MaterialTheme.typography.labelMedium, color = UfqColors.SunDark)
                                Spacer(Modifier.height(4.dp))
                                Text(goal.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Spacer(Modifier.height(10.dp))
                                UfqProgressBar(progress = (goal.progress / 100.0).toFloat())
                                Spacer(Modifier.height(4.dp))
                                Text("${goal.progress.toInt()}%", style = MaterialTheme.typography.labelMedium, color = UfqColors.Teal)
                            }
                        }
                    }
                }
            }

            item {
                UfqCard {
                    Text(LocalStrings.current.todayMoney, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val money = todayMoneyView(state)
                    if (money == null) {
                        Text(LocalStrings.current.noFinanceYet, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(LocalStrings.current.todaySpent, style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                                Text(money.spent, style = MaterialTheme.typography.titleLarge, color = UfqColors.SunDark)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(LocalStrings.current.todayAllowed, style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                                Text(money.allowed ?: "—", style = MaterialTheme.typography.titleLarge, color = UfqColors.Teal)
                                if (money.allowed == null && money.budgetMissing) {
                                    Text(LocalStrings.current.noBudgetSet, style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                                }
                            }
                        }
                    }
                }
            }

            item {
                UfqCard(containerColor = UfqColors.Paper) {
                    Text(LocalStrings.current.coachTipTitle, style = MaterialTheme.typography.labelMedium, color = UfqColors.SunDark)
                    Spacer(Modifier.height(4.dp))
                    Text(state.aiTip ?: LocalStrings.current.coachTipDefault, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (showQuickAdd) {
        AlertDialog(
            onDismissRequest = { showQuickAdd = false },
            title = { Text(LocalStrings.current.quickAddTask) },
            text = {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    label = { Text(LocalStrings.current.taskName) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.onIntent(TodayIntent.QuickAddTask(quickTitle))
                    quickTitle = ""
                    showQuickAdd = false
                }) { Text(LocalStrings.current.save) }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAdd = false }) { Text(LocalStrings.current.cancel) }
            }
        )
    }

    if (showSyncDiagnostics) {
        SyncDiagnosticsDialog(
            diagnostics = state.syncDiagnostics,
            onRetry = { store.onIntent(TodayIntent.TriggerSync) },
            onDismissRejections = { store.onIntent(TodayIntent.DismissSyncRejections) },
            onClose = { showSyncDiagnostics = false },
            onRetryChange = { store.onIntent(TodayIntent.RetryRejectedChange(it)) },
            onDiscardChange = { store.onIntent(TodayIntent.DiscardRejectedChange(it)) }
        )
    }

    if (showHabitWizard) {
        AlertDialog(
            onDismissRequest = { showHabitWizard = false },
            text = { HabitWizardCard(db = store.db, syncEngine = store.syncEngine, onCreated = { showHabitWizard = false }) },
            confirmButton = {
                TextButton(onClick = { showHabitWizard = false }) { Text(LocalStrings.current.close) }
            }
        )
    }
}
