package com.tradedesk.userprofile;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * User Profile Service
 *
 * DMP/CDP integration with:
 * - 5-10ms retrieval time from cache
 * - Multi-tier caching (L1/L2/L3)
 * - UID2 identity resolution
 * - Privacy compliance (GDPR/CCPA)
 */
@SpringBootApplication
@ComponentScan(basePackages = {"com.tradedesk.userprofile", "com.tradedesk.cache"})
public class UserProfileApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserProfileApplication.class, args);
    }
}
