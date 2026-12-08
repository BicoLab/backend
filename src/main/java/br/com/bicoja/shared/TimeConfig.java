package br.com.bicoja.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    public static final ZoneId CUIABA = ZoneId.of("America/Cuiaba");

    /** Every time-based rule reads the time from this bean, so tests can control it. */
    @Bean
    Clock clock() {
        return Clock.system(CUIABA);
    }
}
