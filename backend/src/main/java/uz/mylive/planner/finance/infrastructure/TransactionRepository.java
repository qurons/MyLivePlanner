package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.Transaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {
    List<Transaction> findAllByUserIdAndOccurredAtBetweenAndDeletedAtIsNullOrderByOccurredAtDesc(
            UUID userId, Instant from, Instant to);
    List<Transaction> findAllByUserIdAndDeletedAtIsNullOrderByOccurredAtDesc(UUID userId);
    Optional<Transaction> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
