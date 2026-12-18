package uz.mylive.planner.feature.finance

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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import uz.mylive.planner.core.common.MoneyFormatter
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.*
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.network.PlannerApiClient
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

data class CategoryBudgetItem(val category: String, val spent: Double, val limit: Double)

data class SavingsGoalItem(val title: String, val current: Double, val target: Double, val monthlyRequired: Double?)

data class FinanceUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val totalBalanceUzs: Double = 0.0,
    val monthExpenseUzs: Double = 0.0,
    val selectedTab: Int = 0, // 0 = Tranzaksiyalar, 1 = Byudjet va Jamg'arma
    val budgets: List<CategoryBudgetItem> = emptyList(),
    val savingsGoals: List<SavingsGoalItem> = emptyList(),
    val planLoaded: Boolean = false,
)

sealed interface FinanceIntent {
    data class SelectTab(val tab: Int) : FinanceIntent
    data class AddQuickExpense(val note: String, val amount: Double, val isIncome: Boolean = false) : FinanceIntent
    data class ParseNaturalInput(val rawText: String) : FinanceIntent
}

class FinanceStore(
    private val db: PlannerDatabase,
    private val syncEngine: SyncEngine,
    private val api: PlannerApiClient? = null,
) : MviStore<FinanceUiState, FinanceIntent, Unit>(FinanceUiState()) {

    /** Budgets and savings goals live on the server; offline the last loaded copy stays on screen. */
    private fun refreshPlan() {
        val client = api?.takeIf { it.isSignedIn } ?: return
        scope.launch {
            runCatching {
                val tz = TimeZone.currentSystemDefault()
                val today = kotlin.time.Clock.System.todayIn(tz)
                val monthStart = LocalDate(today.year, today.month, 1)
                val nextMonth = monthStart.plus(1, DateTimeUnit.MONTH)
                val period = monthStart.toString().take(7)
                val budgets = client.budgets(period)
                val txs = if (budgets.isEmpty()) emptyList() else client.transactions(
                    monthStart.atStartOfDayIn(tz).toString(), nextMonth.atStartOfDayIn(tz).toString()
                )
                val categories = if (budgets.isEmpty()) emptyList() else client.categories()
                buildBudgetItems(budgets, categories, txs) to buildSavingsItems(client.savingsGoals(), today)
            }.onSuccess { (budgets, savings) ->
                setState { copy(budgets = budgets, savingsGoals = savings, planLoaded = true) }
            }
        }
    }

    init {
        scope.launch {
            combine(
                db.financeDao().observeAccounts(),
                db.financeDao().observeTransactions()
            ) { accounts, txs ->
                val balance = accounts.sumOf { it.balance }
                val expense = txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                state.value.copy(
                    accounts = accounts,
                    transactions = txs,
                    totalBalanceUzs = balance,
                    monthExpenseUzs = expense
                )
            }.collect { setState { it } }
        }
    }

    override fun onIntent(intent: FinanceIntent) {
        when (intent) {
            is FinanceIntent.SelectTab -> {
                setState { copy(selectedTab = intent.tab) }
                if (intent.tab == 1) refreshPlan()
            }
            is FinanceIntent.AddQuickExpense -> scope.launch {
                recordTransaction(intent.note, intent.amount, if (intent.isIncome) "INCOME" else "EXPENSE")
            }
            is FinanceIntent.ParseNaturalInput -> scope.launch {
                val parsed = parseUzbekFinanceText(intent.rawText)
                if (parsed != null) {
                    recordTransaction(intent.rawText.trim(), parsed.first, parsed.second)
                }
            }
        }
    }

    private suspend fun recordTransaction(note: String, amount: Double, type: String) {
        if (amount <= 0.0) return
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val accounts = state.value.accounts
        val account = accounts.firstOrNull() ?: AccountEntity(
            id = UuidV7.generate(now),
            name = I18n.current.cashAccount,
            balance = 0.0,
            updatedAt = now
        ).also { created ->
            db.financeDao().upsertAccount(created)
            // The server needs the account before it accepts entries for it (ADR-0001).
            syncEngine.enqueueChange(
                UuidV7.generate(now), "account", created.id, "UPSERT",
                buildJsonObject {
                    put("id", created.id)
                    put("name", created.name)
                    put("type", created.type)
                    put("currency", created.currency)
                }.toString(), now
            )
        }

        val updatedBalance = if (type == "INCOME") account.balance + amount else account.balance - amount
        db.financeDao().upsertAccount(account.copy(balance = updatedBalance, updatedAt = now))

        val txId = UuidV7.generate(now)
        db.financeDao().upsertTransaction(
            TransactionEntity(
                id = txId,
                accountId = account.id,
                type = type,
                amount = amount,
                note = note,
                occurredAt = now,
                updatedAt = now
            )
        )
        syncEngine.enqueueChange(
            UuidV7.generate(now), "transaction", txId, "UPSERT",
            buildJsonObject {
                put("id", txId)
                put("accountId", account.id)
                put("type", type)
                put("amount", amount)
                put("currency", account.currency)
                put("occurredAt", now)
                put("note", note)
            }.toString(), now
        )
    }

    companion object {
        fun parseUzbekFinanceText(input: String): Pair<Double, String>? {
            val lower = input.lowercase()
            val match = Regex("(\\d+(?:[.,]\\d+)?)\\s*(ming|mln|k)?").find(lower) ?: return null
            var amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
            when (match.groupValues[2]) {
                "ming", "k" -> amount *= 1_000.0
                "mln" -> amount *= 1_000_000.0
            }
            val type = if (lower.contains("maosh") || lower.contains("daromad") || lower.contains("oylik")) "INCOME" else "EXPENSE"
            return amount to type
        }
    }
}

@Composable
fun FinanceScreen(store: FinanceStore) {
    val state by store.state.collectAsState()
    var quickInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(LocalStrings.current.financeTitle, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            SecondaryTabRow(selectedTabIndex = state.selectedTab) {
                Tab(selected = state.selectedTab == 0, onClick = { store.onIntent(FinanceIntent.SelectTab(0)) }) {
                    Text(LocalStrings.current.transactionsTab, modifier = Modifier.padding(10.dp))
                }
                Tab(selected = state.selectedTab == 1, onClick = { store.onIntent(FinanceIntent.SelectTab(1)) }) {
                    Text(LocalStrings.current.budgetTab, modifier = Modifier.padding(10.dp))
                }
            }
        }

        item {
            UfqNightCard {
                Text(LocalStrings.current.totalBalance, style = MaterialTheme.typography.labelMedium, color = UfqColors.Gold)
                Spacer(Modifier.height(4.dp))
                Text(MoneyFormatter.format(state.totalBalanceUzs), style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    LocalStrings.current.monthExpense(MoneyFormatter.format(state.monthExpenseUzs)),
                    color = UfqColors.Paper.copy(alpha = 0.8f)
                )
            }
        }

        if (state.selectedTab == 0) {
            item {
                UfqCard {
                    Text(LocalStrings.current.quickEntry, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        label = { Text(LocalStrings.current.quickEntryHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    UfqPillButton(
                        text = LocalStrings.current.add,
                        onClick = {
                            store.onIntent(FinanceIntent.ParseNaturalInput(quickInput))
                            quickInput = ""
                        },
                        containerColor = UfqColors.Sun,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text(LocalStrings.current.recentTransactions, style = MaterialTheme.typography.titleMedium)
            }
            items(state.transactions) { tx ->
                UfqCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(tx.note ?: tx.categoryName, style = MaterialTheme.typography.titleMedium)
                            Text(tx.categoryName, style = MaterialTheme.typography.labelMedium, color = UfqColors.Ink2)
                        }
                        val prefix = if (tx.type == "INCOME") "+" else "-"
                        val color = if (tx.type == "INCOME") UfqColors.Teal else UfqColors.Red
                        Text("$prefix${MoneyFormatter.format(tx.amount, tx.currency)}", color = color, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            item {
                Text(LocalStrings.current.monthlyBudgets, style = MaterialTheme.typography.titleMedium)
            }
            if (state.budgets.isEmpty()) item {
                Text(LocalStrings.current.noBudgets, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
            }
            items(state.budgets) { b ->
                val ratio = if (b.limit > 0) (b.spent / b.limit).toFloat().coerceIn(0f, 1f) else 1f
                val barColor = when {
                    ratio >= 1f -> UfqColors.Red
                    ratio >= 0.8f -> UfqColors.Gold
                    else -> UfqColors.Teal
                }
                UfqCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(b.category, style = MaterialTheme.typography.titleMedium)
                        Text("${(ratio * 100).toInt()}%", color = barColor, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    UfqProgressBar(progress = ratio, color = barColor)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${MoneyFormatter.format(b.spent)} / ${MoneyFormatter.format(b.limit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = UfqColors.Ink2
                    )
                }
            }
            item {
                Text(LocalStrings.current.savingsGoals, style = MaterialTheme.typography.titleMedium)
            }
            if (state.savingsGoals.isEmpty()) item {
                Text(LocalStrings.current.noSavingsGoals, style = MaterialTheme.typography.bodyMedium, color = UfqColors.Ink2)
            }
            items(state.savingsGoals) { sg ->
                val ratio = if (sg.target > 0) (sg.current / sg.target).toFloat().coerceIn(0f, 1f) else 0f
                UfqCard {
                    Text(sg.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    UfqProgressBar(progress = ratio, color = UfqColors.Blue)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${MoneyFormatter.format(sg.current)} / ${MoneyFormatter.format(sg.target)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = UfqColors.Ink2
                    )
                    sg.monthlyRequired?.let { perMonth ->
                        Text(
                            LocalStrings.current.perMonthNeeded(MoneyFormatter.format(perMonth)),
                            style = MaterialTheme.typography.labelMedium,
                            color = UfqColors.Teal
                        )
                    }
                }
            }
        }
    }
}
