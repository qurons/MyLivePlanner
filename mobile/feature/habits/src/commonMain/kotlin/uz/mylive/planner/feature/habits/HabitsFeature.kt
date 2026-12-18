package uz.mylive.planner.feature.habits

import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.I18n
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.HabitEntity
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.sync.enqueueHabitCreated

@Composable
fun HabitWizardCard(db: PlannerDatabase, syncEngine: SyncEngine?, onCreated: () -> Unit = {}) {
    var title by remember { mutableStateOf("") }
    var identity by remember { mutableStateOf("") }
    var minimal by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    UfqCard {
        Text(LocalStrings.current.habitBuilderTitle, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(LocalStrings.current.habitName) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = identity, onValueChange = { identity = it }, label = { Text(LocalStrings.current.habitIdentity) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = minimal, onValueChange = { minimal = it }, label = { Text(LocalStrings.current.habitMinimal) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        UfqPillButton(
            text = LocalStrings.current.createHabit,
            onClick = {
                if (title.isNotBlank()) {
                    scope.launch {
                        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
                        val habit = HabitEntity(
                            id = UuidV7.generate(now),
                            title = title.trim(),
                            identityStatement = identity.ifBlank { null },
                            minimalVersion = minimal.ifBlank { null },
                            updatedAt = now
                        )
                        db.habitDao().upsert(habit)
                        syncEngine?.enqueueHabitCreated(habit, now)
                        title = ""; identity = ""; minimal = ""
                        onCreated()
                    }
                }
            },
            containerColor = UfqColors.Teal,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
