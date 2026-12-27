package com.tradedesk.service;
import java.util.Set;
import java.time.DayOfWeek;
import java.time.LocalDate;

public final class BusinessDayCalculator {

    private static volatile Set<LocalDate> holidays = Set.of();

    private BusinessDayCalculator() {}

    public static void setHolidays(Set<LocalDate> dates) {
        holidays = Set.copyOf(dates);
    }

    public static boolean isBusinessDay(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
                && !holidays.contains(date);
    }

    /**
     * T+1 settlement date skipping weekends (Saturday & Sunday).
     * Examples: Mon->Tue, Thu->Fri, Fri->Mon, Sat->Mon, Sun->Mon.
     */
    public static LocalDate nextBusinessDay(LocalDate tradeDate) {
        LocalDate candidate = tradeDate.plusDays(1);
        while (!isBusinessDay(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }
}
