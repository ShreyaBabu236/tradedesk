package com.tradedesk.service;

import java.time.DayOfWeek;
import java.time.LocalDate;

public final class BusinessDayCalculator {

    private BusinessDayCalculator() {}

    public static boolean isBusinessDay(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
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
