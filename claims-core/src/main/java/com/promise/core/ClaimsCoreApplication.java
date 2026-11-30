package com.promise.core;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class ClaimsCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClaimsCoreApplication.class, args);
    }

    /** All time comes from this clock, so deadlines can be tested. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
