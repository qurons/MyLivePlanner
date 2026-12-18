package uz.mylive.planner.finance.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import uz.mylive.planner.finance.domain.ExchangeRate;
import uz.mylive.planner.finance.infrastructure.ExchangeRateRepository;

import uz.mylive.planner.shared.domain.Money;

import uz.mylive.planner.shared.error.ApiException;

import uz.mylive.planner.shared.error.ErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Fetches daily official exchange rates from Central Bank of Uzbekistan (cbu.uz) with resilient fallback (TZ 5.7).
 */
@Service
public class FxRateService {
    // Rates come from the Central Bank of Uzbekistan, which publishes ~75 currencies against UZS each
    // working day (Tashkent time). A global rate source is planned (audit P1).

    private static final Logger log = LoggerFactory.getLogger(FxRateService.class);
    private static final Map<String, BigDecimal> FALLBACK_TO_UZS = Map.of(
            "UZS", BigDecimal.ONE,
            "USD", new BigDecimal("12850.000000"),
            "EUR", new BigDecimal("13900.000000"),
            "RUB", new BigDecimal("132.000000")
    );

    private final ExchangeRateRepository rateRepo;
    private final RestClient restClient;

    private final uz.mylive.planner.shared.ratelimit.ExpiringStore store;

    public FxRateService(ExchangeRateRepository rateRepo, uz.mylive.planner.shared.ratelimit.ExpiringStore store) {
        this.store = store;
        this.rateRepo = rateRepo;
        this.restClient = RestClient.builder().baseUrl("https://cbu.uz").build();
    }

    public record CbuRateDto(String Ccy, String Rate, String Date) {}

    @Scheduled(cron = "0 15 9 * * *", zone = "Asia/Tashkent")
    @Transactional
    public void syncDailyRates() {
        // One instance per day does the sync, however many backends run.
        if (!store.putIfAbsent("job:fx-sync:" + LocalDate.now(), "1", java.time.Duration.ofHours(20))) return;
        try {
            CbuRateDto[] items = restClient.get()
                    .uri("/uz/arkhiv-kursov-valyut/json/")
                    .retrieve()
                    .body(CbuRateDto[].class);
            if (items == null) return;
            LocalDate today = LocalDate.now();
            for (CbuRateDto item : items) {
                if (item.Ccy() == null || !Money.isSupported(item.Ccy()) || item.Rate() == null) continue;
                if (rateRepo.findTopByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(item.Ccy(), today)
                        .filter(r -> r.getRateDate().equals(today)).isPresent()) {
                    continue;
                }
                ExchangeRate er = new ExchangeRate();
                er.setRateDate(today);
                er.setCurrency(item.Ccy());
                er.setRateToUzs(new BigDecimal(item.Rate()));
                er.setSource("CBU_UZ");
                rateRepo.save(er);
            }
        } catch (Exception ex) {
            log.warn("CBU FX rate sync skipped: {}", ex.getMessage());
        }
    }

    public BigDecimal rateBetween(String fromCurrency, String toCurrency, LocalDate date) {
        String from = fromCurrency.toUpperCase();
        String to = toCurrency.toUpperCase();
        if (from.equals(to)) {
            return BigDecimal.ONE.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal fromToUzs = rateToUzs(from, date);
        BigDecimal toToUzs = rateToUzs(to, date);
        return fromToUzs.divide(toToUzs, 6, RoundingMode.HALF_UP);
    }

    public List<ExchangeRate> getRatesForDate(LocalDate date) {
        return rateRepo.findAllByRateDateOrderByCurrencyAsc(date);
    }

    private BigDecimal rateToUzs(String currency, LocalDate date) {
        if ("UZS".equals(currency)) return BigDecimal.ONE;
        return rateRepo.findTopByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(currency, date)
                .map(ExchangeRate::getRateToUzs)
                .or(() -> java.util.Optional.ofNullable(FALLBACK_TO_UZS.get(currency)))
                .orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_ERROR, "No exchange rate for " + currency));
    }
}
