package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.finance.domain.ExchangeRate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, UUID> {
    Optional<ExchangeRate> findTopByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(String currency, LocalDate date);
    List<ExchangeRate> findAllByRateDateOrderByCurrencyAsc(LocalDate date);
}
