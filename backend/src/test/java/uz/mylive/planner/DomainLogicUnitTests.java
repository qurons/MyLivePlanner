package uz.mylive.planner;

import org.junit.jupiter.api.Test;
import uz.mylive.planner.finance.domain.SavingsGoal;
import uz.mylive.planner.planning.domain.Goal;
import uz.mylive.planner.planning.domain.HabitLog;
import uz.mylive.planner.planning.domain.PlanningCalculator;
import uz.mylive.planner.planning.domain.Task;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.domain.Money;
import uz.mylive.planner.shared.security.AesGcmEncryptor;
import uz.mylive.planner.shared.security.PiiMasker;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainLogicUnitTests {

    @Test
    void moneyArithmeticAndCurrencyCheck() {
        Money a = Money.uzs(45000);
        Money b = Money.uzs(15000);
        assertThat(a.add(b).amount()).isEqualByComparingTo("60000.00");
        assertThatThrownBy(() -> a.add(Money.of(BigDecimal.TEN, "USD")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void piiMaskerRoundTrip() {
        String raw = "Mening raqamim +998 90 123 45 67, emailim ali@example.uz, kartam 8600 1234 5678 9012";
        PiiMasker.MaskedText masked = PiiMasker.mask(raw);
        assertThat(masked.text()).doesNotContain("998", "ali@example.uz", "8600");
        assertThat(masked.unmask("Javob: " + masked.text())).contains("+998 90 123 45 67", "ali@example.uz", "8600 1234 5678 9012");
    }

    @Test
    void aesGcmEncryptsAndDecrypts() {
        AppProperties props = new AppProperties(
                new AppProperties.Security(new AppProperties.Security.Jwt("secret", "iss", 900, 30), "test-key-32-chars", null),
                new AppProperties.Ai(2000, "sonnet", "haiku"),
                new AppProperties.Storage("http://localhost:9000", "b", "k", "s", null),
                null
        );
        AesGcmEncryptor enc = new AesGcmEncryptor(props);
        String cipher = enc.encrypt("Bugun juda samarali kun boʻldi!");
        assertThat(cipher).isNotEqualTo("Bugun juda samarali kun boʻldi!");
        assertThat(enc.decrypt(cipher)).isEqualTo("Bugun juda samarali kun boʻldi!");
    }

    @Test
    void goalWeightedProgressAndHabitStreak() {
        Goal parent = new Goal();
        Goal c1 = new Goal();
        c1.setWeight(new BigDecimal("2"));
        c1.setProgress(new BigDecimal("100.00"));
        Goal c2 = new Goal();
        c2.setWeight(new BigDecimal("1"));
        c2.setProgress(new BigDecimal("10.00"));

        BigDecimal progress = PlanningCalculator.computeWeightedGoalProgress(parent, List.of(c1, c2), List.of());
        assertThat(progress).isEqualByComparingTo("70.00");

        Task t1 = new Task();
        t1.setStatus(Task.Status.DONE);
        Task t2 = new Task();
        t2.setStatus(Task.Status.TODO);
        assertThat(PlanningCalculator.computeWeightedGoalProgress(parent, List.of(), List.of(t1, t2)))
                .isEqualByComparingTo("50.00");

        LocalDate today = LocalDate.of(2026, 11, 23);
        HabitLog l1 = new HabitLog(); l1.setLogDate(today); l1.setStatus(HabitLog.Status.DONE);
        HabitLog l2 = new HabitLog(); l2.setLogDate(today.minusDays(1)); l2.setStatus(HabitLog.Status.FROZEN);
        HabitLog l3 = new HabitLog(); l3.setLogDate(today.minusDays(2)); l3.setStatus(HabitLog.Status.DONE);
        assertThat(PlanningCalculator.computeCurrentStreak(List.of(l1, l2, l3))).isEqualTo(3);
    }

    @Test
    void savingsGoalComputesMonthlyAmount() {
        SavingsGoal sg = new SavingsGoal();
        sg.setTargetAmount(new BigDecimal("12000000"));
        sg.setCurrentAmount(new BigDecimal("2000000"));
        sg.setDueDate(LocalDate.of(2027, 9, 1));
        BigDecimal monthly = sg.requiredMonthlyAmount(LocalDate.of(2026, 11, 23));
        assertThat(monthly).isEqualByComparingTo("1000000.00");
    }
}
