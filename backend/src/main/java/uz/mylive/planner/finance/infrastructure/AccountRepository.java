package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    List<Account> findAllByUserIdAndDeletedAtIsNullAndArchivedFalseOrderByCreatedAtAsc(UUID userId);
    Optional<Account> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
