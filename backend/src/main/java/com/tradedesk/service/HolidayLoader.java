package com.tradedesk.service;

import java.time.LocalDate;
import java.util.HashSet;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class HolidayLoader {

    @Bean
    ApplicationRunner loadHolidays(JdbcTemplate jdbc) {
        return args -> BusinessDayCalculator.setHolidays(new HashSet<>(
                jdbc.queryForList("SELECT holiday_date FROM market_holidays", LocalDate.class)));
    }
}