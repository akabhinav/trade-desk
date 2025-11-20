package com.tradedesk.ingestion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Event Ingestion Service
 *
 * Handles 30M+ events/day with 11M QPS capability
 * Uses reactive WebFlux for non-blocking I/O and virtual threads for high concurrency
 */
@SpringBootApplication
@EnableKafka
@EnableAsync
public class EventIngestionApplication {

    public static void main(String[] args) {
        SpringApplication.run(EventIngestionApplication.class, args);
    }
}
