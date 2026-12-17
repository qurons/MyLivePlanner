package uz.mylive.planner.finance.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.finance.api.FinanceApi;
import uz.mylive.planner.finance.application.FinanceService;
import uz.mylive.planner.finance.application.FxRateService;
import uz.mylive.planner.finance.domain.*;
import uz.mylive.planner.shared.security.CurrentUser;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class FinanceController {

    private final FinanceService financeService;
    private final FxRateService fxRateService;

    public FinanceController(FinanceService financeService, FxRateService fxRateService) {
        this.financeService = financeService;
        this.fxRateService = fxRateService;
    }

    @GetMapping("/accounts")
    public List<Account> getAccounts(@AuthenticationPrincipal Jwt jwt) {
        return financeService.listAccounts(CurrentUser.id(jwt));
    }

    public record AccountRequest(Account.AccountType type, @NotBlank String name, String currency, BigDecimal openingBalance, String last4) {}

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public Account createAccount(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AccountRequest req) {
        return financeService.createAccount(CurrentUser.id(jwt), req.type(), req.name(), req.currency(), req.openingBalance(), req.last4());
    }

    @GetMapping("/categories")
    public List<Category> getCategories(@AuthenticationPrincipal Jwt jwt) {
        return financeService.listCategories(CurrentUser.id(jwt));
    }

    public record CategoryRequest(@NotNull Category.Type type, @NotBlank String name, String icon, String color) {}

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public Category createCategory(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CategoryRequest req) {
        return financeService.createCategory(CurrentUser.id(jwt), req.type(), req.name(), req.icon(), req.color());
    }

    @GetMapping("/transactions")
    public List<Transaction> getTransactions(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID accountId
    ) {
        return financeService.listTransactions(CurrentUser.id(jwt), from, to, categoryId, accountId);
    }

    @PostMapping("/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    public Transaction createTransaction(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinanceService.TransactionInput req) {
        return financeService.createTransactionEntity(CurrentUser.id(jwt), req);
    }

    @GetMapping("/budgets/{periodMonth}")
    public List<Budget> getBudgets(@AuthenticationPrincipal Jwt jwt, @PathVariable String periodMonth) {
        return financeService.listBudgets(CurrentUser.id(jwt), periodMonth);
    }

    @PutMapping("/budgets/{periodMonth}")
    public List<Budget> putBudgets(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String periodMonth,
            @Valid @RequestBody List<FinanceService.BudgetInput> budgets
    ) {
        return financeService.upsertBudgets(CurrentUser.id(jwt), periodMonth, budgets);
    }

    @GetMapping("/savings-goals")
    public List<SavingsGoal> getSavingsGoals(@AuthenticationPrincipal Jwt jwt) {
        return financeService.listSavingsGoals(CurrentUser.id(jwt));
    }

    @PostMapping("/savings-goals")
    @ResponseStatus(HttpStatus.CREATED)
    public SavingsGoal createSavingsGoal(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinanceApi.DraftSavingsCommand req) {
        return financeService.createSavingsGoalEntity(CurrentUser.id(jwt), req);
    }

    public record AmountRequest(@NotNull BigDecimal amount) {}

    @PostMapping("/savings-goals/{id}/contribute")
    public SavingsGoal contributeSavings(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody AmountRequest req
    ) {
        return financeService.contributeSavings(CurrentUser.id(jwt), id, req.amount());
    }

    @GetMapping("/debts")
    public List<Debt> getDebts(@AuthenticationPrincipal Jwt jwt) {
        return financeService.listDebts(CurrentUser.id(jwt));
    }

    public record DebtRequest(@NotBlank String counterparty, @NotNull Debt.Direction direction, @NotNull BigDecimal amount, String currency, LocalDate dueDate, String note) {}

    @PostMapping("/debts")
    @ResponseStatus(HttpStatus.CREATED)
    public Debt createDebt(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DebtRequest req) {
        return financeService.createDebt(CurrentUser.id(jwt), req.counterparty(), req.direction(), req.amount(), req.currency(), req.dueDate(), req.note());
    }

    @PostMapping("/debts/{id}/pay")
    public Debt payDebt(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody AmountRequest req
    ) {
        return financeService.payDebt(CurrentUser.id(jwt), id, req.amount());
    }

    @GetMapping("/finance/summary")
    public FinanceApi.FinanceSummary getSummary(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return financeService.getSummary(CurrentUser.id(jwt), period, date);
    }

    @GetMapping("/fx-rates")
    public List<ExchangeRate> getFxRates(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return fxRateService.getRatesForDate(date != null ? date : LocalDate.now());
    }
}
