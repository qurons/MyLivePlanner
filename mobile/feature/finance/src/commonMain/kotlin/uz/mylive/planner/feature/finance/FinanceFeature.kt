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
import uz.mylive.planner.core.common.MinorUnits
import uz.mylive.planner.core.common.MoneyFormatter
import uz.mylive.planner.core.common.MviStore
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.*
import uz.mylive.planner.core.designsystem.*
import uz.mylive.planner.core.sync.SyncEngine
import uz.mylive.planner.core.network.FinanceSummaryDto
import uz.mylive.planner.core.network.PlannerApiClient
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

data class CategoryBudgetItem(val category: String, val spentMinor: Long, val limitMinor: Long, val currency: String = "UZS")

data class SavingsGoalItem(
    val title: String,
    val currentMinor: Long,
    val targetMinor: Long,
    val currency: String = "UZS",
    val monthlyRequiredMinor: Long?,
)

/**
 * All money is exact (minor units). Totals are kept per currency and never added across
 * currencies on the device; [summary] is the server's figure converted to the base currency.
 */
data class FinanceUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val balanceTotals: Map<String, Long> = emptyMap(),
    val monthExpenseTotals: Map<String, Long> = emptyMap(),
    val summary: FinanceSummaryDto? = null,
    val selectedTab: Int = 0, // 0 = Tranzaksiyalar, 1 = Byudjet va Jamg'arma
    val budgets: List<CategoryBudgetItem> = emptyList(),
    val savingsGoals: List<SavingsGoalItem> = emptyList(),
    val planLoaded: Boolean = false,
)

sealed interface FinanceIntent {
    data class SelectTab(val tab: Int) : FinanceIntent
    data class AddQuickExpense(val note: String, val amountMinor: Long, val isIncome: Boolean = false) : FinanceIntent
    data class ParseNaturalInput(val rawText: String) : FinanceIntent
}

class FinanceStore(
    private val db: PlannerDatabase,
    private val syncEngine: SyncEngine,
    private val api: PlannerApiClient? = null,
    private val clock: kotlin.time.Clock = kotlin.time.Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : MviStore<FinanceUiState, FinanceIntent, Unit>(FinanceUiState()) {

    /** Budgets and savings goals live on the server; offline the last loaded copy stays on screen. */
    private fun refreshPlan() {
        val client = api?.takeIf { it.isSignedIn } ?: return
        scope.launch {
            runCatching {
                val tz = timeZone()
                val today = clock.todayIn(tz)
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

    /** The server's month figures in the base currency; kept as is when offline. */
    private fun refreshSummary() {
        val client = api?.takeIf { it.isSignedIn } ?: return
        scope.launch {
            runCatching { client.financeSummary("MONTH", clock.todayIn(timeZone()).toString()) }
                .onSuccess { summary -> setState { copy(summary = summary) } }
        }
    }

    init {
        scope.launch {
            combine(
                db.financeDao().observeAccounts(),
                db.financeDao().observeTransactions()
            ) { accounts, txs ->
                val tz = timeZone()
                val month = monthRange(clock.todayIn(tz), tz)
                Triple(accounts, txs, balanceTotals(accounts) to expenseTotals(txs, month))
            }.collect { (accounts, txs, totals) ->
                setState {
                    copy(
                        accounts = accounts,
                        transactions = txs,
                        balanceTotals = totals.first,
                        monthExpenseTotals = totals.second
                    )
                }
            }
        }
        refreshSummary()
    }

    override fun onIntent(intent: FinanceIntent) {
        when (intent) {
            is FinanceIntent.SelectTab -> {
                setState { copy(selectedTab = intent.tab) }
                if (intent.tab == 1) refreshPlan()
                refreshSummary()
            }
            is FinanceIntent.AddQuickExpense -> scope.launch {
                recordTransaction(intent.note, intent.amountMinor, if (intent.isIncome) "INCOME" else "EXPENSE")
            }
            is FinanceIntent.ParseNaturalInput -> scope.launch {
                val parsed = parseUzbekFinanceText(intent.rawText)
                if (parsed != null) {
                    recordTransaction(intent.rawText.trim(), parsed.first, parsed.second)
                }
            }
        }
    }

    private suspend fun recordTransaction(note: String, amountMinor: Long, type: String) {
        if (amountMinor <= 0L) return
        val now = clock.now().toEpochMilliseconds()
        val accounts = state.value.accounts
        val account = accounts.firstOrNull() ?: AccountEntity(
            id = UuidV7.generate(now),
            name = I18n.current.cashAccount,
            balanceMinor = 0L,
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

        val updatedBalance = if (type == "INCOME") account.balanceMinor + amountMinor else account.balanceMinor - amountMinor
        db.financeDao().upsertAccount(account.copy(balanceMinor = updatedBalance, updatedAt = now))

        val txId = UuidV7.generate(now)
        db.financeDao().upsertTransaction(
            TransactionEntity(
                id = txId,
                accountId = account.id,
                type = type,
                amountMinor = amountMinor,
                currency = account.currency,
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
                // Decimal text, so the server reads it exactly (SyncData.decimal accepts strings).
                put("amount", MinorUnits.toDecimalString(amountMinor))
                put("currency", account.currency)
                put("occurredAt", now)
                put("note", note)
            }.toString(), now
        )
    }

    companion object {
        fun parseUzbekFinanceText(input: String): Pair<Long, String>? =
            uz.mylive.planner.feature.finance.parseUzbekFinanceText(input)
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
                if (state.accounts.isEmpty()) {
                    Text("—", style = MaterialTheme.typography.headlineLarge)
                    Text(LocalStrings.current.noFinanceYet, color = UfqColors.Paper.copy(alpha = 0.8f))
                } else {
                    Text(MoneyFormatter.formatTotals(state.balanceTotals), style = MaterialTheme.typography.headlineLarge)
                    // Several currencies: the server's converted total, marked as approximate.
                    val summary = state.summary
                    if (state.balanceTotals.size > 1 && summary != null) {
                        Text(
                            LocalStrings.current.approxInBase(MoneyFormatter.formatMinor(summary.balanceMinor, summary.currency)),
                            style = MaterialTheme.typography.labelMedium,
                            color = UfqColors.Paper.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val firstCurrency = state.balanceTotals.keys.first()
                    val monthText = if (state.monthExpenseTotals.isEmpty()) MoneyFormatter.formatMinor(0L, firstCurrency)
                        else MoneyFormatter.formatTotals(state.monthExpenseTotals)
                    Text(LocalStrings.current.monthExpense(monthText), color = UfqColors.Paper.copy(alpha = 0.8f))
                    if (state.monthExpenseTotals.size > 1 && summary != null) {
                        Text(
                            LocalStrings.current.approxInBase(MoneyFormatter.formatMinor(summary.expenseMinor, summary.currency)),
                            style = MaterialTheme.typography.labelMedium,
                            color = UfqColors.Paper.copy(alpha = 0.8f)
                        )
                    }
                }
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
                        Text("$prefix${MoneyFormatter.formatMinor(tx.amountMinor, tx.currency)}", color = color, style = MaterialTheme.typography.titleMedium)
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
                val ratio = if (b.limitMinor > 0) (b.spentMinor.toFloat() / b.limitMinor.toFloat()).coerceIn(0f, 1f) else 1f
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
                        "${MoneyFormatter.formatMinor(b.spentMinor, b.currency)} / ${MoneyFormatter.formatMinor(b.limitMinor, b.currency)}",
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
                val ratio = if (sg.targetMinor > 0) (sg.currentMinor.toFloat() / sg.targetMinor.toFloat()).coerceIn(0f, 1f) else 0f
                UfqCard {
                    Text(sg.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    UfqProgressBar(progress = ratio, color = UfqColors.Blue)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${MoneyFormatter.formatMinor(sg.currentMinor, sg.currency)} / ${MoneyFormatter.formatMinor(sg.targetMinor, sg.currency)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = UfqColors.Ink2
                    )
                    sg.monthlyRequiredMinor?.let { perMonth ->
                        Text(
                            LocalStrings.current.perMonthNeeded(MoneyFormatter.formatMinor(perMonth, sg.currency)),
                            style = MaterialTheme.typography.labelMedium,
                            color = UfqColors.Teal
                        )
                    }
                }
            }
        }
    }
}
