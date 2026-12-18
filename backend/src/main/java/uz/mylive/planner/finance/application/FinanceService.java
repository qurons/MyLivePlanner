package uz.mylive.planner.finance.application;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.finance.api.BudgetThresholdReachedEvent;
import uz.mylive.planner.finance.api.FinanceApi;
import uz.mylive.planner.finance.api.TransactionCreatedEvent;
import uz.mylive.planner.finance.domain.*;
import uz.mylive.planner.finance.infrastructure.*;
import uz.mylive.planner.profile.api.ProfileApi;
import uz.mylive.planner.shared.domain.Money;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.sync.SyncableChange;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FinanceService implements FinanceApi {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final AccountRepository accountRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final BudgetRepository budgetRepo;
    private final SavingsGoalRepository savingsRepo;
    private final DebtRepository debtRepo;
    private final FxRateService fxService;
    private final ProfileApi profileApi;
    private final ApplicationEventPublisher events;
    private final uz.mylive.planner.planning.api.PlanningApi planningApi;

    public FinanceService(
            AccountRepository accountRepo,
            CategoryRepository categoryRepo,
            TransactionRepository txRepo,
            BudgetRepository budgetRepo,
            SavingsGoalRepository savingsRepo,
            DebtRepository debtRepo,
            FxRateService fxService,
            ProfileApi profileApi,
            ApplicationEventPublisher events,
            uz.mylive.planner.planning.api.PlanningApi planningApi
    ) {
        this.planningApi = planningApi;
        this.accountRepo = accountRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.budgetRepo = budgetRepo;
        this.savingsRepo = savingsRepo;
        this.debtRepo = debtRepo;
        this.fxService = fxService;
        this.profileApi = profileApi;
        this.events = events;
    }

    public List<Account> listAccounts(UUID userId) {
        return accountRepo.findAllByUserIdAndDeletedAtIsNullAndArchivedFalseOrderByCreatedAtAsc(userId);
    }

    @Transactional
    public Account createAccount(UUID userId, Account.AccountType type, String name, String currency, BigDecimal openingBalance, String last4) {
        return createAccountWithId(null, userId, type, name, currency, openingBalance, last4);
    }

    /** @param id device-generated id for synced creates, or null to generate one */
    @Transactional
    Account createAccountWithId(UUID id, UUID userId, Account.AccountType type, String name, String currency, BigDecimal openingBalance, String last4) {
        Money opening = Money.of(openingBalance != null ? openingBalance : BigDecimal.ZERO,
                currency != null ? currency : profileApi.getBaseCurrency(userId));
        Account acc = new Account();
        acc.setId(id);
        acc.setUserId(userId);
        acc.setType(type != null ? type : Account.AccountType.CASH);
        acc.setName(name);
        acc.setCurrency(opening.currency());
        acc.setOpeningBalance(opening.amount());
        acc.setBalance(opening.amount());
        acc.setLast4(last4 != null && last4.length() == 4 ? last4 : null);
        return saveAccount(acc);
    }

    public List<Category> listCategories(UUID userId) {
        return categoryRepo.findAllVisibleForUser(userId);
    }

    @Transactional
    public Category createCategory(UUID userId, Category.Type type, String name, String icon, String color) {
        Category c = new Category();
        c.setUserId(userId);
        c.setType(type);
        c.setName(name);
        if (icon != null) c.setIcon(icon);
        if (color != null) c.setColor(color);
        return categoryRepo.save(c);
    }

    public List<Transaction> listTransactions(UUID userId, Instant from, Instant to, UUID categoryId, UUID accountId) {
        List<Transaction> list = (from != null && to != null)
                ? txRepo.findAllByUserIdAndOccurredAtBetweenAndDeletedAtIsNullOrderByOccurredAtDesc(userId, from, to)
                : txRepo.findAllByUserIdAndDeletedAtIsNullOrderByOccurredAtDesc(userId);
        return list.stream()
                .filter(t -> categoryId == null || categoryId.equals(t.getCategoryId()))
                .filter(t -> accountId == null || accountId.equals(t.getAccountId()))
                .toList();
    }

    @Transactional
    public Transaction createTransactionEntity(UUID userId, TransactionInput input) {
        return createTransactionWithId(null, userId, input);
    }

    /** @param id device-generated id for synced creates, or null to generate one */
    @Transactional
    Transaction createTransactionWithId(UUID id, UUID userId, TransactionInput input) {
        Account account = accountRepo.findByIdAndUserIdAndDeletedAtIsNull(input.accountId(), userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Hisob topilmadi"));
        if (input.amount() == null || input.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Summa 0 dan katta boʻlishi kerak");
        }
        requireVisibleCategory(userId, input.categoryId());
        requireOwnedGoal(userId, input.goalId());
        if (input.transferAccountId() != null
                && accountRepo.findByIdAndUserIdAndDeletedAtIsNull(input.transferAccountId(), userId).isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "transferAccountId: hisob topilmadi");
        }

        String baseCurrency = profileApi.getBaseCurrency(userId);
        String txCurrency = input.currency() != null ? input.currency().toUpperCase() : account.getCurrency();
        Instant occurred = input.occurredAt() != null ? input.occurredAt() : Instant.now();
        LocalDate txDate = occurred.atZone(ZoneOffset.UTC).toLocalDate();

        BigDecimal fxToBase = fxService.rateBetween(txCurrency, baseCurrency, txDate);
        Money amountMoney = Money.of(input.amount(), txCurrency);
        Money baseMoney = amountMoney.convertTo(baseCurrency, fxToBase);

        Transaction tx = new Transaction();
        tx.setId(id);
        tx.setUserId(userId);
        tx.setAccountId(account.getId());
        tx.setType(input.type());
        tx.setAmount(amountMoney.amount());
        tx.setCurrency(amountMoney.currency());
        tx.setAmountBase(baseMoney.amount());
        tx.setFxRate(fxToBase);
        tx.setCategoryId(input.categoryId());
        tx.setOccurredAt(occurred);
        tx.setNote(input.note());
        tx.setGoalId(input.goalId());
        tx.setTransferAccountId(input.transferAccountId());
        tx.setSource(input.source() != null ? input.source() : "MANUAL");
        Transaction saved = saveTransaction(tx);

        applyAccountBalanceChange(userId, account, saved, txDate, 1);
        if (tx.getType() == Transaction.Type.EXPENSE && tx.getCategoryId() != null) {
            checkBudgetThresholds(userId, tx.getCategoryId(), YearMonth.from(txDate).format(MONTH_FMT));
        }

        events.publishEvent(new TransactionCreatedEvent(userId, saved.getId(), saved.getType().name(), saved.getAmountBase(), baseCurrency));
        return saved;
    }

    /**
     * Deletes a ledger entry the append-only way: the entry is soft-deleted and its effect on the
     * account balances is reversed (ADR-0001).
     */
    @Transactional
    public void deleteTransaction(UUID userId, UUID txId) {
        Transaction tx = txRepo.findByIdAndUserIdAndDeletedAtIsNull(txId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Tranzaksiya topilmadi"));
        tx.softDelete();
        Transaction saved = saveTransaction(tx);
        accountRepo.findByIdAndUserIdAndDeletedAtIsNull(saved.getAccountId(), userId).ifPresent(account ->
                applyAccountBalanceChange(userId, account, saved, saved.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate(), -1));
    }

    /** @param sign 1 to apply the entry, -1 to reverse it */
    private void applyAccountBalanceChange(UUID userId, Account account, Transaction tx, LocalDate txDate, int sign) {
        BigDecimal rateToAcc = fxService.rateBetween(tx.getCurrency(), account.getCurrency(), txDate);
        BigDecimal delta = tx.getAmount().multiply(rateToAcc).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(sign));
        switch (tx.getType()) {
            case INCOME -> account.setBalance(account.getBalance().add(delta));
            case EXPENSE -> account.setBalance(account.getBalance().subtract(delta));
            case TRANSFER -> {
                account.setBalance(account.getBalance().subtract(delta));
                if (tx.getTransferAccountId() != null) {
                    accountRepo.findByIdAndUserIdAndDeletedAtIsNull(tx.getTransferAccountId(), userId).ifPresent(dest -> {
                        BigDecimal rateToDest = fxService.rateBetween(tx.getCurrency(), dest.getCurrency(), txDate);
                        dest.setBalance(dest.getBalance().add(tx.getAmount().multiply(rateToDest).setScale(2, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(sign))));
                        saveAccount(dest);
                    });
                }
            }
        }
        saveAccount(account);
    }

    private void checkBudgetThresholds(UUID userId, UUID categoryId, String periodMonth) {
        budgetRepo.findByUserIdAndCategoryIdAndPeriodMonthAndDeletedAtIsNull(userId, categoryId, periodMonth)
                .ifPresent(budget -> {
                    YearMonth ym = YearMonth.parse(periodMonth);
                    Instant start = ym.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
                    Instant end = ym.atEndOfMonth().atTime(LocalTime.MAX).atZone(ZoneOffset.UTC).toInstant();
                    BigDecimal spent = txRepo.findAllByUserIdAndOccurredAtBetweenAndDeletedAtIsNullOrderByOccurredAtDesc(userId, start, end)
                            .stream()
                            .filter(t -> t.getType() == Transaction.Type.EXPENSE && categoryId.equals(t.getCategoryId()))
                            .map(Transaction::getAmountBase)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal pct = spent.multiply(new BigDecimal("100"))
                            .divide(budget.getLimitAmount(), 2, RoundingMode.HALF_UP);
                    if (pct.compareTo(new BigDecimal("100")) >= 0 && !budget.isAlert100Sent()) {
                        budget.setAlert100Sent(true);
                        budget.setAlert80Sent(true);
                        budgetRepo.save(budget);
                        events.publishEvent(new BudgetThresholdReachedEvent(userId, categoryId, periodMonth, 100, spent, budget.getLimitAmount()));
                    } else if (pct.compareTo(new BigDecimal("80")) >= 0 && !budget.isAlert80Sent()) {
                        budget.setAlert80Sent(true);
                        budgetRepo.save(budget);
                        events.publishEvent(new BudgetThresholdReachedEvent(userId, categoryId, periodMonth, 80, spent, budget.getLimitAmount()));
                    }
                });
    }

    public List<Budget> listBudgets(UUID userId, String periodMonth) {
        return budgetRepo.findAllByUserIdAndPeriodMonthAndDeletedAtIsNull(userId, periodMonth);
    }

    @Transactional
    public List<Budget> upsertBudgets(UUID userId, String periodMonth, List<BudgetInput> inputs) {
        String baseCurrency = profileApi.getBaseCurrency(userId);
        return inputs.stream().map(in -> {
            Budget b = budgetRepo.findByUserIdAndCategoryIdAndPeriodMonthAndDeletedAtIsNull(userId, in.categoryId(), periodMonth)
                    .orElseGet(() -> {
                        Budget nb = new Budget();
                        nb.setUserId(userId);
                        nb.setCategoryId(in.categoryId());
                        nb.setPeriodMonth(periodMonth);
                        return nb;
                    });
            b.setLimitAmount(in.limitAmount());
            b.setCurrency(in.currency() != null ? in.currency().toUpperCase() : baseCurrency);
            b.setAlert80Sent(false);
            b.setAlert100Sent(false);
            return budgetRepo.save(b);
        }).toList();
    }

    public List<SavingsGoal> listSavingsGoals(UUID userId) {
        return savingsRepo.findAllByUserIdAndDeletedAtIsNullOrderByDueDateAsc(userId);
    }

    @Transactional
    public SavingsGoal createSavingsGoalEntity(UUID userId, DraftSavingsCommand cmd) {
        requireOwnedGoal(userId, cmd.goalId());
        SavingsGoal sg = new SavingsGoal();
        sg.setUserId(userId);
        sg.setGoalId(cmd.goalId());
        sg.setTitle(cmd.title());
        sg.setTargetAmount(cmd.targetAmount());
        sg.setCurrency(cmd.currency() != null ? cmd.currency().toUpperCase() : profileApi.getBaseCurrency(userId));
        sg.setDueDate(cmd.dueDate());
        return savingsRepo.save(sg);
    }

    @Transactional
    public SavingsGoal contributeSavings(UUID userId, UUID savingsGoalId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Summa musbat boʻlishi kerak");
        }
        SavingsGoal sg = savingsRepo.findById(savingsGoalId)
                .filter(s -> s.getUserId().equals(userId) && s.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Jamgʻarma maqsadi topilmadi"));
        sg.setCurrentAmount(sg.getCurrentAmount().add(amount));
        return savingsRepo.save(sg);
    }

    public List<Debt> listDebts(UUID userId) {
        return debtRepo.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Debt createDebt(UUID userId, String counterparty, Debt.Direction direction, BigDecimal amount, String currency, LocalDate dueDate, String note) {
        Debt d = new Debt();
        d.setUserId(userId);
        d.setCounterparty(counterparty);
        d.setDirection(direction);
        d.setAmount(amount);
        d.setCurrency(currency != null ? currency.toUpperCase() : profileApi.getBaseCurrency(userId));
        d.setDueDate(dueDate);
        d.setNote(note);
        return debtRepo.save(d);
    }

    @Transactional
    public Debt payDebt(UUID userId, UUID debtId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Toʻlov summasi musbat boʻlishi kerak");
        }
        Debt d = debtRepo.findById(debtId)
                .filter(item -> item.getUserId().equals(userId) && item.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Qarz yozuvi topilmadi"));
        BigDecimal nextPaid = d.getPaidAmount().add(amount).min(d.getAmount());
        d.setPaidAmount(nextPaid);
        d.setStatus(nextPaid.compareTo(d.getAmount()) >= 0 ? Debt.Status.SETTLED : Debt.Status.PARTIAL);
        return debtRepo.save(d);
    }

    public FinanceSummary getSummary(UUID userId, String period, LocalDate date) {
        // Periods are the user's own calendar days and months, not UTC ones (AUD-008).
        ZoneId zone = userZone(userId);
        LocalDate refDate = date != null ? date : LocalDate.now(zone);
        Instant from;
        Instant to;
        String p = period != null ? period.toUpperCase() : "MONTH";
        switch (p) {
            case "DAY" -> {
                from = refDate.atStartOfDay(zone).toInstant();
                to = refDate.atTime(LocalTime.MAX).atZone(zone).toInstant();
            }
            case "YEAR" -> {
                from = refDate.withDayOfYear(1).atStartOfDay(zone).toInstant();
                to = refDate.withMonth(12).withDayOfMonth(31).atTime(LocalTime.MAX).atZone(zone).toInstant();
            }
            default -> {
                YearMonth ym = YearMonth.from(refDate);
                from = ym.atDay(1).atStartOfDay(zone).toInstant();
                to = ym.atEndOfMonth().atTime(LocalTime.MAX).atZone(zone).toInstant();
            }
        }
        String baseCurrency = profileApi.getBaseCurrency(userId);
        List<Transaction> txs = txRepo.findAllByUserIdAndOccurredAtBetweenAndDeletedAtIsNullOrderByOccurredAtDesc(userId, from, to);
        BigDecimal income = sumByType(txs, Transaction.Type.INCOME);
        BigDecimal expense = sumByType(txs, Transaction.Type.EXPENSE);
        BigDecimal balance = listAccounts(userId).stream()
                .map(a -> a.getBalance().multiply(fxService.rateBetween(a.getCurrency(), baseCurrency, refDate)))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        String monthKey = YearMonth.from(refDate).format(MONTH_FMT);
        BigDecimal budgetLimit = budgetRepo.findAllByUserIdAndPeriodMonthAndDeletedAtIsNull(userId, monthKey)
                .stream()
                .map(Budget::getLimitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal budgetRemaining = budgetLimit.subtract(expense).max(BigDecimal.ZERO);
        int daysLeft = Math.max(1, YearMonth.from(refDate).lengthOfMonth() - refDate.getDayOfMonth() + 1);
        BigDecimal dailySafe = budgetLimit.compareTo(BigDecimal.ZERO) > 0
                ? budgetRemaining.divide(BigDecimal.valueOf(daysLeft), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new FinanceSummary(baseCurrency, income, expense, balance, budgetLimit, budgetRemaining, dailySafe);
    }

    @Override
    public FinanceSummary getMonthlySummary(UUID userId) {
        return getSummary(userId, "MONTH", null);
    }

    @Override
    @Transactional
    public UUID createTransaction(UUID userId, DraftTransactionCommand cmd) {
        UUID accountId = cmd.accountId();
        if (accountId == null) {
            accountId = listAccounts(userId).stream().findFirst()
                    .map(Account::getId)
                    .orElseGet(() -> createAccount(userId, Account.AccountType.CASH, "Naqd", profileApi.getBaseCurrency(userId), BigDecimal.ZERO, null).getId());
        }
        return createTransactionEntity(userId, new TransactionInput(
                accountId,
                Transaction.Type.valueOf(cmd.type().toUpperCase()),
                cmd.amount(),
                cmd.currency(),
                cmd.categoryId(),
                cmd.occurredAt(),
                cmd.note(),
                cmd.goalId(),
                null,
                cmd.source()
        )).getId();
    }

    @Override
    @Transactional
    public UUID createSavingsGoal(UUID userId, DraftSavingsCommand command) {
        return createSavingsGoalEntity(userId, command).getId();
    }

    /** The user's profile time zone; UTC when none is set or it is not a valid zone id. */
    private ZoneId userZone(UUID userId) {
        try {
            String tz = profileApi.getSummary(userId).timezone();
            return tz == null || tz.isBlank() ? ZoneOffset.UTC : ZoneId.of(tz);
        } catch (RuntimeException e) {
            return ZoneOffset.UTC;
        }
    }

    private BigDecimal sumByType(List<Transaction> txs, Transaction.Type type) {
        return txs.stream()
                .filter(t -> t.getType() == type)
                .map(Transaction::getAmountBase)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Referenced ids must be the caller's own (or a system category): other users' ids are refused. */
    private void requireVisibleCategory(UUID userId, UUID categoryId) {
        if (categoryId == null) return;
        boolean visible = categoryRepo.findById(categoryId)
                .filter(c -> !c.isDeleted() && (c.getUserId() == null || userId.equals(c.getUserId())))
                .isPresent();
        if (!visible) throw new ApiException(ErrorCode.VALIDATION_ERROR, "categoryId: kategoriya topilmadi");
    }

    private void requireOwnedGoal(UUID userId, UUID goalId) {
        if (goalId != null && !planningApi.ownsGoal(userId, goalId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "goalId: maqsad topilmadi");
        }
    }

    // --- Sync change feed: account and ledger writes reach the user's devices (ADR-0001). ---

    Account saveAccount(Account account) {
        Account saved = accountRepo.save(account);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", saved.getId().toString());
        p.put("type", saved.getType().name());
        p.put("name", saved.getName());
        p.put("currency", saved.getCurrency());
        p.put("balance", saved.getBalance());
        p.put("archived", saved.isArchived());
        events.publishEvent(new SyncableChange(saved.getUserId(), "account", saved.getId(),
                saved.getDeletedAt() != null ? "DELETE" : "UPSERT", p));
        return saved;
    }

    Transaction saveTransaction(Transaction tx) {
        Transaction saved = txRepo.save(tx);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", saved.getId().toString());
        p.put("accountId", saved.getAccountId().toString());
        p.put("type", saved.getType().name());
        p.put("amount", saved.getAmount());
        p.put("currency", saved.getCurrency());
        p.put("categoryId", saved.getCategoryId() == null ? null : saved.getCategoryId().toString());
        p.put("note", saved.getNote());
        p.put("occurredAt", saved.getOccurredAt().toEpochMilli());
        events.publishEvent(new SyncableChange(saved.getUserId(), "transaction", saved.getId(),
                saved.getDeletedAt() != null ? "DELETE" : "UPSERT", p));
        return saved;
    }

    public record TransactionInput(
            UUID accountId, Transaction.Type type, BigDecimal amount, String currency,
            UUID categoryId, Instant occurredAt, String note, UUID goalId,
            UUID transferAccountId, String source
    ) {}

    public record BudgetInput(UUID categoryId, BigDecimal limitAmount, String currency) {}
}
