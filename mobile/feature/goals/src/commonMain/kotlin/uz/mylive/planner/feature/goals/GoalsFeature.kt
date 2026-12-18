package uz.mylive.planner.feature.goals

import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.I18n
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.GoalEntity
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.network.PlannerApiClient

data class LifeAreaItem(val name: String, val score: Int?, val horizon: String?)

data class GoalsUiState(
    val goals: List<GoalEntity> = emptyList(),
    val selectedTab: Int = 0, // 0 = tree, 1 = life map, 2 = Odyssey
    val lifeAreas: List<LifeAreaItem> = emptyList(),
    val odyssey: List<OdysseyItem> = emptyList(),
)

sealed interface GoalsIntent {
    data class SelectTab(val tab: Int) : GoalsIntent
    data class CreateGoal(val title: String, val level: String, val why: String) : GoalsIntent
}

class GoalsStore(
    private val db: PlannerDatabase,
    private val syncEngine: SyncEngine,
    private val api: PlannerApiClient? = null,
) : MviStore<GoalsUiState, GoalsIntent, Unit>(GoalsUiState()) {

    /** Life areas, wheel scores, visions and Odyssey plans come from the server; offline the last copy stays. */
    private fun refresh(tab: Int) {
        val client = api?.takeIf { it.isSignedIn } ?: return
        scope.launch {
            when (tab) {
                1 -> runCatching { buildLifeMap(client.lifeAreas(), client.lifeWheel(), client.visions()) }
                    .onSuccess { setState { copy(lifeAreas = it) } }
                2 -> runCatching { buildOdyssey(client.odysseyPlans()) }
                    .onSuccess { setState { copy(odyssey = it) } }
            }
        }
    }

    init {
        scope.launch {
            db.goalDao().observeAll().collect { list ->
                setState { copy(goals = list) }
            }
        }
    }

    override fun onIntent(intent: GoalsIntent) {
        when (intent) {
            is GoalsIntent.SelectTab -> {
                setState { copy(selectedTab = intent.tab) }
                refresh(intent.tab)
            }
            is GoalsIntent.CreateGoal -> scope.launch {
                if (intent.title.isBlank()) return@launch
                val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
                val id = UuidV7.generate(now)
                db.goalDao().upsert(
                    GoalEntity(
                        id = id,
                        level = intent.level,
                        title = intent.title.trim(),
                        why = intent.why.ifBlank { null },
                        updatedAt = now
                    )
                )
                syncEngine.enqueueChange(
                    UuidV7.generate(now), "goal", id, "UPSERT",
                    buildJsonObject {
                        put("id", id)
                        put("title", intent.title.trim())
                        put("level", intent.level)
                        intent.why.ifBlank { null }?.let { put("why", it) }
                    }.toString(), now
                )
            }
        }
    }
}

@Composable
fun GoalsScreen(store: GoalsStore) {
    val state by store.state.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var why by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(LocalStrings.current.goalsTitle, style = MaterialTheme.typography.headlineLarge)
            UfqPillButton(text = LocalStrings.current.addGoal, onClick = { showAdd = true }, containerColor = UfqColors.Sun)
        }

        SecondaryTabRow(selectedTabIndex = state.selectedTab) {
            Tab(selected = state.selectedTab == 0, onClick = { store.onIntent(GoalsIntent.SelectTab(0)) }) {
                Text(LocalStrings.current.treeTab, modifier = Modifier.padding(10.dp))
            }
            Tab(selected = state.selectedTab == 1, onClick = { store.onIntent(GoalsIntent.SelectTab(1)) }) {
                Text(LocalStrings.current.lifeMapTab, modifier = Modifier.padding(10.dp))
            }
            Tab(selected = state.selectedTab == 2, onClick = { store.onIntent(GoalsIntent.SelectTab(2)) }) {
                Text(LocalStrings.current.odysseyTab, modifier = Modifier.padding(10.dp))
            }
        }

        when (state.selectedTab) {
            0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.goals) { goal ->
                    UfqCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            UfqBadge(text = goal.level, backgroundColor = UfqColors.Blue)
                            Text("${goal.progress.toInt()}%", color = UfqColors.Teal, style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(goal.title, style = MaterialTheme.typography.titleLarge)
                        goal.why?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                        }
                        Spacer(Modifier.height(10.dp))
                        UfqProgressBar(progress = (goal.progress / 100.0).toFloat())
                    }
                }
            }
            1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.lifeAreas.isEmpty()) item {
                    Text(LocalStrings.current.noLifeAreas, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                }
                items(state.lifeAreas) { area ->
                    UfqCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(area.name, style = MaterialTheme.typography.titleMedium)
                            area.score?.let { UfqBadge(text = "$it/10", backgroundColor = UfqColors.Teal) }
                        }
                        area.score?.let {
                            Spacer(Modifier.height(6.dp))
                            UfqProgressBar(progress = it / 10f)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            area.horizon ?: LocalStrings.current.noVisionYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = UfqColors.Ink2
                        )
                    }
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.odyssey.isEmpty()) item {
                    Text(LocalStrings.current.noOdyssey, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                }
                items(state.odyssey) { plan ->
                    UfqCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(LocalStrings.current.odysseyVariant(plan.variant), style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                            if (plan.chosen) UfqBadge(text = LocalStrings.current.chosen, backgroundColor = UfqColors.Teal)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(plan.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            LocalStrings.current.odysseyScores(plan.resources, plan.likeability, plan.confidence, plan.coherence),
                            color = UfqColors.Ink2
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(LocalStrings.current.newGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(LocalStrings.current.goalName) })
                    OutlinedTextField(value = why, onValueChange = { why = it }, label = { Text(LocalStrings.current.goalWhy) })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.onIntent(GoalsIntent.CreateGoal(title, "YEARLY", why))
                    title = ""; why = ""; showAdd = false
                }) { Text(LocalStrings.current.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(LocalStrings.current.cancel) }
            }
        )
    }
}
