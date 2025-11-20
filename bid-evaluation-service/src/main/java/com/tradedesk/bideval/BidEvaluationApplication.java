package com.tradedesk.bideval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * Bid Evaluation Service
 *
 * Core RTB bidding engine with:
 * - 3-7ms bid decisioning
 * - AI/ML integration (Koa/Kokai)
 * - Granular bid factors
 * - Real-time budget management
 */
@SpringBootApplication
@EnableKafka
@ComponentScan(basePackages = {
    "com.tradedesk.bideval",
    "com.tradedesk.cache",
    "com.tradedesk.userprofile"
})
public class BidEvaluationApplication {

    public static void main(String[] args) {
        SpringApplication.run(BidEvaluationApplication.class, args);
    }
}
