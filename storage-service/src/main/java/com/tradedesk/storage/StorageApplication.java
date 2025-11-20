package com.tradedesk.storage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Storage Service
 *
 * Manages cold storage with Delta Lake:
 * - 8ms data thaw time (P99)
 * - Petabyte-scale storage
 * - ACID transactions
 * - Time travel (versioning)
 * - Schema evolution
 * - Z-ordering for performance
 * - Compaction optimization
 */
@SpringBootApplication
public class StorageApplication {

    public static void main(String[] args) {
        SpringApplication.run(StorageApplication.class, args);
    }
}
