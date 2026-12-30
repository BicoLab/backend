package br.com.bicoja;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Import it in tests that move the time. Reset the clock after each test: the database is shared, so a clock
 * left in the future would let the scheduler expire other tests' charges.
 */
@TestConfiguration
public class TestTime {

    @Bean
    @Primary
    AdjustableClock adjustableClock() {
        return new AdjustableClock();
    }
}
