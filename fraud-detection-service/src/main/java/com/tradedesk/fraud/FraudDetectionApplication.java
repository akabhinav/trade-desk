package com.tradedesk.fraud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Fraud Detection Service
 *
 * Real-time fraud detection with:
 * - ML-based anomaly detection
 * - Rule-based fraud patterns
 * - IP/Device blacklisting
 * - Click fraud detection
 * - Impression fraud detection
 * - Bot detection
 * - Sub-millisecond scoring
 */
@SpringBootApplication
@EnableKafka
@EnableAsync
public class FraudDetectionApplication {

    public static void main(String[] args) {
        SpringApplication.run(FraudDetectionApplication.class, args);
    }
}
