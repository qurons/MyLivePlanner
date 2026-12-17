package uz.mylive.planner.feature.aicoach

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
        ChatBubble(false, "Assalomu alaykum! Katta maqsadingizni yozing — men uni bosqichlarga va haftalik vazifalarga boʻlib beraman.")
    ),
    val pendingDraft: AiDraftPreview? = null,
    val isSending: Boolean = false
)

sealed interface AiIntent {
    data class SendMessage(val text: String) : AiIntent
    data object AcceptDraft : AiIntent
    data object RejectDraft : AiIntent
}

class AiCoachStore(
    private val apiClient: PlannerApiClient,
    private val db: PlannerDatabase
) : MviStore<AiCoachUiState, AiIntent, Unit>(AiCoachUiState()) {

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
            val reply = runCatching { apiClient.aiChat(text.trim()).reply }
                .getOrElse {
                    "\"${text.trim()}\" maqsadingiz uchun 3 bosqichli reja qoralamasi tayyorladim. Tasdiqlasangiz maqsadlar daraxtiga qoʻshaman."
                }
            val draft = AiDraftPreview(
                title = text.trim(),
                yearlyStep = "${text.trim()} — 1-yillik bosqich",
                weekTask = "${text.trim()}: birinchi 45 daqiqalik qadam"
            )
            setState {
                copy(
                    messages = messages + ChatBubble(false, reply),
                    pendingDraft = draft,
                    isSending = false
                )
            }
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
                    messages = messages + ChatBubble(false, "Taklif qabul qilindi va maqsad hamda haftalik vazifa saqlandi!")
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
        Text("AI murabbiy", style = MaterialTheme.typography.headlineLarge)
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
                        UfqBadge(text = "AI taklifi · Tasdiqlash kutilmoqda", backgroundColor = UfqColors.Sun)
                        Spacer(Modifier.height(8.dp))
                        Text("Yillik maqsad: ${draft.yearlyStep}", style = MaterialTheme.typography.titleMedium)
                        Text("1-hafta vazifasi: ${draft.weekTask}", style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UfqPillButton(text = "Qabul qilish", onClick = { store.onIntent(AiIntent.AcceptDraft) }, containerColor = UfqColors.Teal)
                            OutlinedButton(onClick = { store.onIntent(AiIntent.RejectDraft) }) { Text("Rad etish") }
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
                placeholder = { Text("Maqsad yoki savol yozing...") },
                modifier = Modifier.weight(1f)
            )
            UfqPillButton(
                text = "Yuborish",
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
