package uz.mylive.planner.feature.aicoach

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
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.GoalEntity
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.TaskEntity
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.network.AiQuotaDto
import uz.mylive.planner.core.network.ApiException
import uz.mylive.planner.core.network.PlannerApiClient

data class ChatBubble(val isUser: Boolean, val text: String)

data class AiDraftPreview(
    val title: String,
    val yearlyStep: String,
    val weekTask: String,
    val accepted: Boolean = false
)

data class AiCoachUiState(
    val messages: List<ChatBubble> = listOf(
        ChatBubble(false, I18n.current.aiGreeting)
    ),
    val pendingDraft: AiDraftPreview? = null,
    val isSending: Boolean = false,
    /** The daily chat quota as the server reports it; null until loaded or when offline. */
    val chatQuota: AiQuotaDto? = null
)

/** "2026-12-19T00:00+05:00" -> "2026-12-19 00:00": the server already sends the user's own time zone. */
internal fun formatReset(resetAt: String): String = resetAt.take(16).replace('T', ' ')

private val RESET_AT = Regex("\"resetAt\"\\s*:\\s*\"([^\"]+)\"")

/** The reset time from an AI_LIMIT_REACHED error body, if the error is one. */
internal fun limitResetAt(error: Throwable): String? =
    (error as? ApiException)?.takeIf { it.status == 429 }?.let { RESET_AT.find(it.message.orEmpty())?.groupValues?.get(1) ?: "" }

sealed interface AiIntent {
    data class SendMessage(val text: String) : AiIntent
    data object AcceptDraft : AiIntent
    data object RejectDraft : AiIntent
}

class AiCoachStore(
    private val apiClient: PlannerApiClient,
    private val db: PlannerDatabase
) : MviStore<AiCoachUiState, AiIntent, Unit>(AiCoachUiState()) {

    init {
        refreshQuota()
    }

    private fun refreshQuota() {
        scope.launch {
            runCatching { apiClient.aiUsage().quota("CHAT") }
                .onSuccess { q -> setState { copy(chatQuota = q) } }
        }
    }

    override fun onIntent(intent: AiIntent) {
        when (intent) {
            is AiIntent.SendMessage -> handleSend(intent.text)
            AiIntent.AcceptDraft -> acceptDraft()
            AiIntent.RejectDraft -> setState { copy(pendingDraft = null) }
        }
    }

    private fun handleSend(text: String) {
        if (text.isBlank()) return
        setState {
            copy(
                messages = messages + ChatBubble(true, text.trim()),
                isSending = true
            )
        }
        scope.launch {
            val result = runCatching { apiClient.aiChat(text.trim()).reply }
            val resetAt = result.exceptionOrNull()?.let(::limitResetAt)
            if (resetAt != null) {
                // Out of quota: say when it comes back instead of pretending the AI answered.
                val notice = I18n.current.aiLimitReached(formatReset(resetAt).ifBlank { "—" })
                setState { copy(messages = messages + ChatBubble(false, notice), isSending = false) }
                refreshQuota()
                return@launch
            }
            val reply = result.getOrElse { I18n.current.aiDraftFallback(text.trim()) }
            val draft = AiDraftPreview(
                title = text.trim(),
                yearlyStep = I18n.current.aiYearlyStep(text.trim()),
                weekTask = I18n.current.aiWeekTask(text.trim())
            )
            setState {
                copy(
                    messages = messages + ChatBubble(false, reply),
                    pendingDraft = draft,
                    isSending = false
                )
            }
            refreshQuota()
        }
    }

    private fun acceptDraft() {
        val draft = state.value.pendingDraft ?: return
        scope.launch {
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val goalId = UuidV7.generate(now)
            db.goalDao().upsert(GoalEntity(id = goalId, level = "YEARLY", title = draft.yearlyStep, updatedAt = now))
            db.taskDao().upsert(TaskEntity(id = UuidV7.generate(now), goalId = goalId, title = draft.weekTask, isBigRock = true, isMit = true, updatedAt = now))
            setState {
                copy(
                    pendingDraft = null,
                    messages = messages + ChatBubble(false, I18n.current.aiAccepted)
                )
            }
        }
    }
}

@Composable
fun AiCoachScreen(store: AiCoachStore) {
    val state by store.state.collectAsState()
    var input by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(LocalStrings.current.aiTitle, style = MaterialTheme.typography.headlineLarge)
        state.chatQuota?.takeIf { it.limit >= 0 }?.let { q ->
            Text(
                LocalStrings.current.aiQuotaLeft((q.limit - q.used).coerceAtLeast(0).toInt(), q.limit),
                style = MaterialTheme.typography.bodySmall,
                color = UfqColors.Ink2
            )
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.messages) { msg ->
                if (msg.isUser) {
                    UfqNightCard { Text(msg.text) }
                } else {
                    UfqCard { Text(msg.text) }
                }
            }

            state.pendingDraft?.let { draft ->
                item {
                    UfqCard(containerColor = UfqColors.Paper) {
                        UfqBadge(text = LocalStrings.current.aiPendingBadge, backgroundColor = UfqColors.Sun)
                        Spacer(Modifier.height(8.dp))
                        Text(LocalStrings.current.aiYearlyGoal(draft.yearlyStep), style = MaterialTheme.typography.titleMedium)
                        Text(LocalStrings.current.aiFirstWeekTask(draft.weekTask), style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UfqPillButton(text = LocalStrings.current.accept, onClick = { store.onIntent(AiIntent.AcceptDraft) }, containerColor = UfqColors.Teal)
                            OutlinedButton(onClick = { store.onIntent(AiIntent.RejectDraft) }) { Text(LocalStrings.current.reject) }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(LocalStrings.current.aiInputHint) },
                modifier = Modifier.weight(1f)
            )
            UfqPillButton(
                text = LocalStrings.current.send,
                onClick = {
                    store.onIntent(AiIntent.SendMessage(input))
                    input = ""
                },
                containerColor = UfqColors.Sun,
                enabled = !state.isSending
            )
        }
    }
}
