package com.tradedesk.attribution;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Attribution Service
 *
 * Multi-touch attribution with:
 * - Graph-based conversion path tracking
 * - Multiple attribution models (first-click, last-click, linear, time-decay, position-based)
 * - Real-time attribution updates (sub-second)
 * - ML-based data-driven attribution
 * - Cross-device attribution
 */
@SpringBootApplication
@EnableKafka
@EnableAsync
@EnableScheduling
public class AttributionApplication {

    public static void main(String[] args) {
        SpringApplication.run(AttributionApplication.class, args);
    }
}
