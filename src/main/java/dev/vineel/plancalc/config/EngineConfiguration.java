package dev.vineel.plancalc.config;

import dev.vineel.plancalc.core.quote.QuoteEngine;
import dev.vineel.plancalc.core.rating.RateTableReader;
import dev.vineel.plancalc.core.rating.RateTableSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.ZoneId;

/** Wires the framework-free core into the Spring context. */
@Configuration(proxyBeanMethods = false)
public class EngineConfiguration {

    /** Clock used to decide "today" for the effective-date window; the zone is the business time zone. */
    @Bean
    Clock clock(@Value("${plancalc.time-zone:America/Toronto}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }

    /** Rate tables are read and validated once at start-up; a malformed file stops the application. */
    @Bean
    RateTableSet rateTableSet(ResourceLoader resourceLoader,
            @Value("${plancalc.rate-tables:classpath:rates/rate-tables.json}") String location) throws IOException {
        Resource resource = resourceLoader.getResource(location);
        try (InputStream in = resource.getInputStream()) {
            return RateTableReader.read(in);
        }
    }

    @Bean
    QuoteEngine quoteEngine(RateTableSet rateTableSet, Clock clock) {
        return QuoteEngine.withDefaults(rateTableSet, clock);
    }
}
