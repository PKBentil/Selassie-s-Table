package com.selassies.table.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    // Injected rather than calling Instant.now() directly, so tests can control the time.
    @Bean
    public Clock clock(@Value("${restaurant.time-zone}") ZoneId restaurantZone) {
        return Clock.system(restaurantZone);
    }
}
