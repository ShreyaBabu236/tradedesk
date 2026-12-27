package com.tradedesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.tradedesk.service.BusinessDayCalculator;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BusinessDayCalculatorTest {

    @Test
    void nextBusinessDayAdvancesWeekdaysByOneDay() {
        LocalDate monday = LocalDate.of(2026, 12, 21);
        LocalDate thursday = LocalDate.of(2026, 12, 24);

        assertThat(BusinessDayCalculator.nextBusinessDay(monday)).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(BusinessDayCalculator.nextBusinessDay(thursday)).isEqualTo(LocalDate.of(2026, 12, 25));
    }

    @Test
    void nextBusinessDaySkipsWeekendsToMonday() {
        LocalDate friday = LocalDate.of(2026, 12, 25);
        LocalDate saturday = LocalDate.of(2026, 12, 26);
        LocalDate sunday = LocalDate.of(2026, 12, 27);
        LocalDate expectedMonday = LocalDate.of(2026, 12, 28);

        assertThat(expectedMonday.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(BusinessDayCalculator.nextBusinessDay(friday)).isEqualTo(expectedMonday);
        assertThat(BusinessDayCalculator.nextBusinessDay(saturday)).isEqualTo(expectedMonday);
        assertThat(BusinessDayCalculator.nextBusinessDay(sunday)).isEqualTo(expectedMonday);
    }

    @Test
    void skipsHoliday() {
        BusinessDayCalculator.setHolidays(Set.of(LocalDate.of(2027, 1, 1)));
        try {
            assertThat(BusinessDayCalculator.nextBusinessDay(LocalDate.of(2026, 12, 31)))
                    .isEqualTo(LocalDate.of(2027, 1, 4));
        } finally {
            BusinessDayCalculator.setHolidays(Set.of());
        }
    }
}