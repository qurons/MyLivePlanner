package uz.mylive.planner.finance.application;

import org.springframework.stereotype.Component;
import uz.mylive.planner.finance.domain.Account;
import uz.mylive.planner.finance.domain.Transaction;
import uz.mylive.planner.finance.infrastructure.AccountRepository;
import uz.mylive.planner.finance.infrastructure.CategoryRepository;
import uz.mylive.planner.finance.infrastructure.TransactionRepository;
import uz.mylive.planner.shared.domain.Money;
import uz.mylive.planner.shared.sync.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Applies pushed account and transaction changes (ADR-0001). Balances are always derived from the
 * ledger on the server; transactions are append-only (edits are rejected, deletes are reversals).
 */
@Component
class FinanceSyncHandler implements SyncEntityHandler {

    private final FinanceService finance;
    private final AccountRepository accountRepo;
    private final TransactionRepository txRepo;
    private final CategoryRepository categoryRepo;

    FinanceSyncHandler(FinanceService finance, AccountRepository accountRepo, TransactionRepository txRepo,
                       CategoryRepository categoryRepo) {
        this.finance = finance;
        this.accountRepo = accountRepo;
        this.txRepo = txRepo;
        this.categoryRepo = categoryRepo;
    }

    @Override
    public Set<String> entities() {
        return Set.of("account", "transaction");
    }

    @Override
    public SyncApplyResult apply(SyncCommand cmd) {
        return "account".equals(cmd.entity()) ? applyAccount(cmd) : applyTransaction(cmd);
    }

    @Override
    public void republish(UUID userId, String entity, UUID entityId) {
        if ("account".equals(entity)) {
            accountRepo.findById(entityId).filter(a -> userId.equals(a.getUserId())).ifPresent(finance::saveAccount);
        } else if ("transaction".equals(entity)) {
            txRepo.findById(entityId).filter(t -> userId.equals(t.getUserId())).ifPresent(finance::saveTransaction);
        }
    }

    private SyncApplyResult applyAccount(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<Account> existing = accountRepo.findById(cmd.entityId());
        if (existing.isPresent() && !userId.equals(existing.get().getUserId())) throw SyncRejectedException.notOwned();
        if (cmd.isDelete()) {
            existing.filter(a -> !a.isDeleted()).ifPresent(a -> {
                a.softDelete();
                finance.saveAccount(a);
            });
            return existing.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        Account.AccountType type = d.has("type") ? d.enumValue("type", Account.AccountType.class) : null;
        if (existing.isEmpty()) {
            String name = d.requiredText("name", 100);
            String currency = d.has("currency") ? d.text("currency", 3) : null;
            if (currency != null && !Money.isSupported(currency.toUpperCase())) throw SyncRejectedException.invalidField("currency");
            // Opening balance is 0: the balance comes from ledger entries; "balance" is ignored.
            finance.createAccountWithId(cmd.entityId(), userId, type, name,
                    currency == null ? null : currency.toUpperCase(), BigDecimal.ZERO, null);
            return SyncApplyResult.applied();
        }

        Account a = existing.get();
        if (d.has("name")) a.setName(d.requiredText("name", 100));
        if (type != null) a.setType(type);
        if (d.has("archived")) {
            Boolean archived = d.bool("archived");
            if (archived == null) throw SyncRejectedException.invalidField("archived");
            a.setArchived(archived);
        }
        // Currency is fixed at creation and balance is ledger-derived: both are ignored on update.
        finance.saveAccount(a);
        return SyncApplyResult.applied();
    }

    private SyncApplyResult applyTransaction(SyncCommand cmd) {
        UUID userId = cmd.userId();
        SyncData d = cmd.data();
        Optional<Transaction> existing = txRepo.findById(cmd.entityId());
        if (existing.isPresent() && !userId.equals(existing.get().getUserId())) throw SyncRejectedException.notOwned();
        if (cmd.isDelete()) {
            existing.filter(t -> !t.isDeleted()).ifPresent(t -> finance.deleteTransaction(userId, t.getId()));
            return existing.isPresent() ? SyncApplyResult.applied() : SyncApplyResult.noop();
        }
        if (existing.isPresent() && existing.get().isDeleted()) return SyncApplyResult.deleteWins();

        UUID accountId = d.uuid("accountId");
        Transaction.Type type = d.enumValue("type", Transaction.Type.class);
        BigDecimal amount = d.decimal("amount");
        String currency = d.has("currency") ? d.text("currency", 3) : null;
        Instant occurredAt = d.instant("occurredAt");

        if (existing.isPresent()) {
            // Append-only: a redelivered identical entry is a no-op, a changed entry is refused.
            Transaction t = existing.get();
            boolean same = (accountId == null || accountId.equals(t.getAccountId()))
                    && (type == null || type == t.getType())
                    && (amount == null || amount.compareTo(t.getAmount()) == 0)
                    && (currency == null || currency.equalsIgnoreCase(t.getCurrency()))
                    && (!d.has("note") || Objects.equals(d.text("note", 10_000), t.getNote()));
            if (same) return SyncApplyResult.noop();
            throw SyncRejectedException.immutable();
        }

        if (accountId == null) throw SyncRejectedException.invalidField("accountId");
        if (type == null) throw SyncRejectedException.invalidField("type");
        if (amount == null || amount.signum() <= 0) throw SyncRejectedException.invalidField("amount");
        if (currency != null && !Money.isSupported(currency.toUpperCase())) throw SyncRejectedException.invalidField("currency");
        accountRepo.findByIdAndUserIdAndDeletedAtIsNull(accountId, userId)
                .orElseThrow(() -> SyncRejectedException.missingReference("accountId"));
        UUID transferAccountId = d.uuid("transferAccountId");
        if (transferAccountId != null) {
            accountRepo.findByIdAndUserIdAndDeletedAtIsNull(transferAccountId, userId)
                    .orElseThrow(() -> SyncRejectedException.missingReference("transferAccountId"));
        }

        UUID categoryId = d.uuid("categoryId");
        if (categoryId != null) {
            categoryRepo.findById(categoryId)
                    .filter(c -> !c.isDeleted() && (c.getUserId() == null || userId.equals(c.getUserId())))
                    .orElseThrow(() -> SyncRejectedException.missingReference("categoryId"));
        }

        // goalId links across modules and is set through the API, not sync.
        finance.createTransactionWithId(cmd.entityId(), userId, new FinanceService.TransactionInput(
                accountId, type, amount,
                currency == null ? null : currency.toUpperCase(),
                categoryId,
                occurredAt,
                d.text("note", 10_000),
                null,
                transferAccountId,
                "SYNC"
        ));
        return SyncApplyResult.applied();
    }
}
