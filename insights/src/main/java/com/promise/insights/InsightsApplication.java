package com.promise.insights;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class InsightsApplication {

    public static void main(String[] args) {
        SpringApplication.run(InsightsApplication.class, args);
    }

    /** All time comes from this clock, so deadlines can be tested. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
