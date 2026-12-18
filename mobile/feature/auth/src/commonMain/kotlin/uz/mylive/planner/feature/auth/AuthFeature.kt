package uz.mylive.planner.feature.auth

import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.designsystem.i18n.I18n
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.network.PlannerApiClient

/** Platform Google sign-in: returns a Google ID token for the app's web client id. */
fun interface GoogleIdTokenProvider {
    suspend fun idToken(): Result<String>
}

data class OnboardingUiState(
    val step: Int = 0,
    val healthScore: Float = 70f,
    val workScore: Float = 65f,
    val playScore: Float = 50f,
    val loveScore: Float = 80f,
    val missionText: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

sealed interface AuthIntent {
    data object SignInWithGoogle : AuthIntent
    data class DashboardChanged(val health: Float, val work: Float, val play: Float, val love: Float) : AuthIntent
    data class MissionChanged(val text: String) : AuthIntent
    data object ContinueGuest : AuthIntent
    data object NextStep : AuthIntent
    data object FinishOnboarding : AuthIntent
}

class AuthStore(
    private val apiClient: PlannerApiClient,
    private val google: GoogleIdTokenProvider?
) : MviStore<OnboardingUiState, AuthIntent, Unit>(OnboardingUiState()) {
    override fun onIntent(intent: AuthIntent) {
        when (intent) {
            AuthIntent.SignInWithGoogle -> {
                if (google == null) {
                    setState { copy(error = I18n.current.googleUnavailable) }
                    return
                }
                setState { copy(isLoading = true, error = null) }
                scope.launch {
                    google.idToken()
                        .mapCatching { apiClient.googleLogin(it) }
                        .onSuccess { setState { copy(isLoading = false, step = 1) } }
                        .onFailure { setState { copy(isLoading = false, error = I18n.current.googleFailed) } }
                }
            }
            is AuthIntent.DashboardChanged -> setState {
                copy(healthScore = intent.health, workScore = intent.work, playScore = intent.play, loveScore = intent.love)
            }
            is AuthIntent.MissionChanged -> setState { copy(missionText = intent.text) }
            AuthIntent.ContinueGuest -> {
                setState { copy(isLoading = true, error = null) }
                scope.launch {
                    runCatching { apiClient.guestLogin() }
                        .onSuccess { setState { copy(isLoading = false, step = 1) } }
                        .onFailure { setState { copy(isLoading = false, error = I18n.current.serverUnreachable) } }
                }
            }
            AuthIntent.NextStep -> setState { copy(step = (step + 1).coerceAtMost(2)) }
            AuthIntent.FinishOnboarding -> emitEffect(Unit)
        }
    }
}

@Composable
fun OnboardingScreen(
    store: AuthStore,
    onCompleted: () -> Unit
) {
    val state by store.state.collectAsState()
    LaunchedEffect(Unit) {
        store.effects.collect { onCompleted() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        UfqNightCard {
            UfqBadge(text = "My Live Planner", backgroundColor = UfqColors.Sun)
            Spacer(Modifier.height(10.dp))
            Text(
                text = when (state.step) {
                    0 -> "Hayotingizni 7 darajada rejalashtiring"
                    1 -> "Hayot paneli (4 asosiy koʻrsatkich)"
                    else -> "80 yoshdagi tavalludingiz va missiya"
                },
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = LocalStrings.current.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = UfqColors.Paper.copy(alpha = 0.8f)
            )
        }

        when (state.step) {
            0 -> {
                UfqCard {
                    Text(LocalStrings.current.signInTitle, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    UfqPillButton(
                        text = if (state.isLoading) LocalStrings.current.signingIn else LocalStrings.current.signInGoogle,
                        onClick = { if (!state.isLoading) store.onIntent(AuthIntent.SignInWithGoogle) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { if (!state.isLoading) store.onIntent(AuthIntent.ContinueGuest) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(LocalStrings.current.tryAsGuest)
                    }
                }
            }
            1 -> {
                UfqCard {
                    Text(LocalStrings.current.rateLife, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    GaugeSlider(LocalStrings.current.areaHealth, state.healthScore) {
                        store.onIntent(AuthIntent.DashboardChanged(it, state.workScore, state.playScore, state.loveScore))
                    }
                    GaugeSlider(LocalStrings.current.areaWork, state.workScore) {
                        store.onIntent(AuthIntent.DashboardChanged(state.healthScore, it, state.playScore, state.loveScore))
                    }
                    GaugeSlider(LocalStrings.current.areaPlay, state.playScore) {
                        store.onIntent(AuthIntent.DashboardChanged(state.healthScore, state.workScore, it, state.loveScore))
                    }
                    GaugeSlider(LocalStrings.current.areaLove, state.loveScore) {
                        store.onIntent(AuthIntent.DashboardChanged(state.healthScore, state.workScore, state.playScore, it))
                    }
                    Spacer(Modifier.height(12.dp))
                    UfqPillButton(
                        text = LocalStrings.current.continueLabel,
                        onClick = { store.onIntent(AuthIntent.NextStep) },
                        containerColor = UfqColors.Sun,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            else -> {
                UfqCard {
                    Text(LocalStrings.current.missionTitle, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        LocalStrings.current.missionPrompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = UfqColors.Ink2
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = state.missionText,
                        onValueChange = { store.onIntent(AuthIntent.MissionChanged(it)) },
                        label = { Text(LocalStrings.current.missionLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    UfqPillButton(
                        text = LocalStrings.current.startPlanning,
                        onClick = { store.onIntent(AuthIntent.FinishOnboarding) },
                        containerColor = UfqColors.Teal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun GaugeSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.Medium)
            Text("${value.toInt()}%", color = UfqColors.Teal, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = 0f..100f)
    }
}
