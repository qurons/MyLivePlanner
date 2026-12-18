package uz.mylive.planner.feature.planner

import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.I18n
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.TaskEntity
import uz.mylive.planner.core.database.WeeklyReviewEntity
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.sync.SyncEngine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.mylive.planner.core.designsystem.*

data class PlannerUiState(
    /** This week's tasks (due Monday to Sunday), then tasks with no date. */
    val tasks: List<TaskEntity> = emptyList(),
    /** Q2 share of this week's planned tasks; null when nothing is planned this week (AUD-012). */
    val q2RatioPercent: Int? = null,
    val weekStart: String = "",
    val selectedTab: Int = 0, // 0 = Haftalik reja, 1 = Haftalik sharh
    val lessonNote: String = "",
    val influenceStep: String = "",
    val physicalCheck: Boolean = false,
    val mentalCheck: Boolean = false,
    val socialCheck: Boolean = false,
    val spiritualCheck: Boolean = false,
    /** True when the fields on screen are what is stored for the week. */
    val reviewSaved: Boolean = false,
    /** The user changed a field since the last save or load; a synced copy then waits. */
    val reviewDirty: Boolean = false,
)

sealed interface PlannerIntent {
    data class SelectTab(val tab: Int) : PlannerIntent
    data class UpdateReview(
        val lesson: String? = null,
        val influence: String? = null,
        val physical: Boolean? = null,
        val mental: Boolean? = null,
        val social: Boolean? = null,
        val spiritual: Boolean? = null
    ) : PlannerIntent
    data object SaveReview : PlannerIntent
}

/**
 * Weekly plan and weekly review. The review is stored per ISO week in the local database and goes
 * to the server through the sync outbox as a `weekly_review` change (AUD-010), so it survives an
 * app restart and reaches the user's other devices.
 */
class PlannerStore(
    private val db: PlannerDatabase,
    private val syncEngine: SyncEngine? = null,
    private val clock: kotlin.time.Clock = kotlin.time.Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : MviStore<PlannerUiState, PlannerIntent, Unit>(PlannerUiState()) {

    private val week: LocalDate = isoWeekStart(clock.todayIn(timeZone()))

    init {
        setState { copy(weekStart = week.toString()) }
        scope.launch {
            db.taskDao().observeAll().collect { tasks ->
                val thisWeek = tasksInWeek(tasks, week).sortedBy { it.dueDate }
                val undated = tasks.filter { it.dueDate == null }
                setState { copy(tasks = thisWeek + undated, q2RatioPercent = weeklyQ2RatioPercent(tasks, week)) }
            }
        }
        scope.launch {
            db.weeklyReviewDao().observe(week.toString()).collect { saved ->
                setState { if (reviewDirty) this else loaded(saved) }
            }
        }
    }

    override fun onIntent(intent: PlannerIntent) {
        when (intent) {
            is PlannerIntent.SelectTab -> setState { copy(selectedTab = intent.tab) }
            is PlannerIntent.UpdateReview -> setState {
                copy(
                    lessonNote = intent.lesson ?: lessonNote,
                    influenceStep = intent.influence ?: influenceStep,
                    physicalCheck = intent.physical ?: physicalCheck,
                    mentalCheck = intent.mental ?: mentalCheck,
                    socialCheck = intent.social ?: socialCheck,
                    spiritualCheck = intent.spiritual ?: spiritualCheck,
                    reviewSaved = false,
                    reviewDirty = true
                )
            }
            PlannerIntent.SaveReview -> scope.launch { saveReview() }
        }
    }

    private suspend fun saveReview() {
        val s = state.value
        val now = clock.now().toEpochMilliseconds()
        val dao = db.weeklyReviewDao()
        val id = dao.getByWeek(week.toString())?.id ?: UuidV7.generate(now)
        val review = WeeklyReviewEntity(
            weekStart = week.toString(),
            id = id,
            lesson = s.lessonNote.trim(),
            influenceStep = s.influenceStep.trim(),
            physical = s.physicalCheck,
            mental = s.mentalCheck,
            social = s.socialCheck,
            spiritual = s.spiritualCheck,
            updatedAt = now
        )
        dao.upsert(review)
        syncEngine?.enqueueChange(
            UuidV7.generate(now), "weekly_review", id, "UPSERT", weeklyReviewPayload(review), now
        )
        setState { copy(reviewDirty = false).loaded(review) }
    }

    private fun PlannerUiState.loaded(saved: WeeklyReviewEntity?): PlannerUiState =
        if (saved == null) copy(reviewSaved = false)
        else copy(
            lessonNote = saved.lesson,
            influenceStep = saved.influenceStep,
            physicalCheck = saved.physical,
            mentalCheck = saved.mental,
            socialCheck = saved.social,
            spiritualCheck = saved.spiritual,
            reviewSaved = true,
            reviewDirty = false
        )
}

/** The sync payload of a weekly review (entity `weekly_review`, see docs on the sync contract). */
fun weeklyReviewPayload(r: WeeklyReviewEntity): String = buildJsonObject {
    put("id", r.id)
    put("weekStart", r.weekStart)
    put("lesson", r.lesson)
    put("influenceStep", r.influenceStep)
    put("physical", r.physical)
    put("mental", r.mental)
    put("social", r.social)
    put("spiritual", r.spiritual)
}.toString()

@Composable
fun PlannerScreen(store: PlannerStore) {
    val state by store.state.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(LocalStrings.current.plannerTitle, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            SecondaryTabRow(selectedTabIndex = state.selectedTab) {
                Tab(selected = state.selectedTab == 0, onClick = { store.onIntent(PlannerIntent.SelectTab(0)) }) {
                    Text(LocalStrings.current.weeklyPlan, modifier = Modifier.padding(12.dp))
                }
                Tab(selected = state.selectedTab == 1, onClick = { store.onIntent(PlannerIntent.SelectTab(1)) }) {
                    Text(LocalStrings.current.weeklyReview, modifier = Modifier.padding(12.dp))
                }
            }
        }

        if (state.selectedTab == 0) {
            item {
                UfqNightCard {
                    Text(LocalStrings.current.q2Label, style = MaterialTheme.typography.labelMedium, color = UfqColors.Gold)
                    Text(LocalStrings.current.weekOf(state.weekStart), style = MaterialTheme.typography.labelMedium, color = UfqColors.Paper.copy(alpha = 0.8f))
                    Spacer(Modifier.height(6.dp))
                    val ratio = state.q2RatioPercent
                    if (ratio == null) {
                        Text(LocalStrings.current.q2NoTasksThisWeek, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(LocalStrings.current.q2Share(ratio), style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        UfqProgressBar(progress = ratio / 100f, color = UfqColors.Teal)
                    }
                }
            }
            items(state.tasks) { task ->
                UfqCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        UfqBadge(
                            text = if (task.isBigRock) LocalStrings.current.bigRock else task.quadrant,
                            backgroundColor = if (task.isBigRock) UfqColors.Sun else UfqColors.Blue
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(LocalStrings.current.taskMeta(task.durationMin, task.status), style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                }
            }
        } else {
            item {
                UfqCard {
                    Text(LocalStrings.current.lessonsTitle, style = MaterialTheme.typography.titleMedium)
                    Text(LocalStrings.current.weekOf(state.weekStart), style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.lessonNote,
                        onValueChange = { store.onIntent(PlannerIntent.UpdateReview(lesson = it)) },
                        label = { Text(LocalStrings.current.lessonLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = state.influenceStep,
                        onValueChange = { store.onIntent(PlannerIntent.UpdateReview(influence = it)) },
                        label = { Text(LocalStrings.current.influenceLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                UfqCard {
                    Text(LocalStrings.current.sharpenSaw, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ReviewCheck(LocalStrings.current.renewPhysical, state.physicalCheck) {
                        store.onIntent(PlannerIntent.UpdateReview(physical = it))
                    }
                    ReviewCheck(LocalStrings.current.renewMental, state.mentalCheck) {
                        store.onIntent(PlannerIntent.UpdateReview(mental = it))
                    }
                    ReviewCheck(LocalStrings.current.renewSocial, state.socialCheck) {
                        store.onIntent(PlannerIntent.UpdateReview(social = it))
                    }
                    ReviewCheck(LocalStrings.current.renewSpiritual, state.spiritualCheck) {
                        store.onIntent(PlannerIntent.UpdateReview(spiritual = it))
                    }
                    Spacer(Modifier.height(10.dp))
                    UfqPillButton(
                        text = if (state.reviewSaved) LocalStrings.current.reviewSaved else LocalStrings.current.saveReview,
                        onClick = { store.onIntent(PlannerIntent.SaveReview) },
                        containerColor = UfqColors.Teal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewCheck(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
