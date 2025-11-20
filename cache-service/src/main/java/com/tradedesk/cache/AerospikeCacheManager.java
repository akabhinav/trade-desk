package com.tradedesk.cache;

import com.aerospike.client.*;
import com.aerospike.client.policy.ClientPolicy;
import com.aerospike.client.policy.ReadPolicy;
import com.aerospike.client.policy.WritePolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradedesk.common.model.UserProfile;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.CompletableFuture;

/**
 * Aerospike Cache Manager
 *
 * Aerospike HMA (Hybrid Memory Architecture) provides:
 * - Sub-millisecond read latency (P99 < 1ms)
 * - Terabytes of data in memory
 * - Automatic replication and failover
 * - Linear scalability to 60-500+ nodes
 *
 * Primary use case: User profile caching for 5-10ms DMP retrieval requirement
 */
@Service
@Slf4j
public class AerospikeCacheManager {

    @Value("${aerospike.hosts:localhost:3000}")
    private String hosts;

    @Value("${aerospike.namespace:tradedesk}")
    private String namespace;

    @Value("${aerospike.user-profile-set:user_profiles}")
    private String userProfileSet;

    @Value("${aerospike.ttl-seconds:3600}")
    private int ttlSeconds;

    private AerospikeClient client;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    private WritePolicy writePolicy;
    private ReadPolicy readPolicy;

    public AerospikeCacheManager(ObjectMapper objectMapper, MeterRegistry meterRegistry) {
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    public void init() {
        try {
            ClientPolicy clientPolicy = new ClientPolicy();
            clientPolicy.timeout = 1000; // 1 second timeout
            clientPolicy.maxConnsPerNode = 300; // High concurrency
            clientPolicy.connPoolsPerNode = 4;

            // Parse hosts
            String[] hostArray = hosts.split(",");
            Host[] aerospikeHosts = new Host[hostArray.length];
            for (int i = 0; i < hostArray.length; i++) {
                String[] parts = hostArray[i].split(":");
                aerospikeHosts[i] = new Host(parts[0], Integer.parseInt(parts[1]));
            }

            this.client = new AerospikeClient(clientPolicy, aerospikeHosts);

            // Write policy - optimized for throughput
            this.writePolicy = new WritePolicy();
            this.writePolicy.expiration = ttlSeconds;
            this.writePolicy.sendKey = true;
            this.writePolicy.commitLevel = CommitLevel.COMMIT_MASTER; // Fast writes

            // Read policy - optimized for low latency
            this.readPolicy = new ReadPolicy();
            this.readPolicy.socketTimeout = 50; // 50ms timeout for sub-millisecond P99
            this.readPolicy.totalTimeout = 100;
            this.readPolicy.maxRetries = 2;

            log.info("Aerospike client initialized: namespace={}, hosts={}", namespace, hosts);

        } catch (Exception e) {
            log.error("Failed to initialize Aerospike client", e);
            throw new RuntimeException("Aerospike initialization failed", e);
        }
    }

    /**
     * Get user profile from Aerospike
     * Target: 5-10ms retrieval time
     */
    public CompletableFuture<UserProfile> getUserProfile(String userId) {
        Timer.Sample sample = Timer.start(meterRegistry);

        return CompletableFuture.supplyAsync(() -> {
            try {
                Key key = new Key(namespace, userProfileSet, userId);
                Record record = client.get(readPolicy, key);

                if (record != null) {
                    sample.stop(meterRegistry.timer("aerospike.read.duration", "status", "hit"));
                    meterRegistry.counter("aerospike.read", "status", "hit").increment();

                    String json = record.getString("profile");
                    return objectMapper.readValue(json, UserProfile.class);
                } else {
                    sample.stop(meterRegistry.timer("aerospike.read.duration", "status", "miss"));
                    meterRegistry.counter("aerospike.read", "status", "miss").increment();
                    return null;
                }

            } catch (Exception e) {
                sample.stop(meterRegistry.timer("aerospike.read.duration", "status", "error"));
                meterRegistry.counter("aerospike.read", "status", "error").increment();
                log.error("Failed to get user profile from Aerospike: {}", userId, e);
                throw new RuntimeException("Aerospike read failed", e);
            }
        });
    }

    /**
     * Put user profile in Aerospike
     * Target: Sub-millisecond write
     */
    public CompletableFuture<Void> putUserProfile(String userId, UserProfile profile) {
        Timer.Sample sample = Timer.start(meterRegistry);

        return CompletableFuture.runAsync(() -> {
            try {
                Key key = new Key(namespace, userProfileSet, userId);
                String json = objectMapper.writeValueAsString(profile);

                Bin profileBin = new Bin("profile", json);
                Bin updatedBin = new Bin("updated", System.currentTimeMillis());

                client.put(writePolicy, key, profileBin, updatedBin);

                sample.stop(meterRegistry.timer("aerospike.write.duration", "status", "success"));
                meterRegistry.counter("aerospike.write", "status", "success").increment();

            } catch (Exception e) {
                sample.stop(meterRegistry.timer("aerospike.write.duration", "status", "error"));
                meterRegistry.counter("aerospike.write", "status", "error").increment();
                log.error("Failed to put user profile in Aerospike: {}", userId, e);
                throw new RuntimeException("Aerospike write failed", e);
            }
        });
    }

    /**
     * Delete user profile (GDPR/CCPA compliance)
     */
    public CompletableFuture<Boolean> deleteUserProfile(String userId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Key key = new Key(namespace, userProfileSet, userId);
                boolean deleted = client.delete(writePolicy, key);

                meterRegistry.counter("aerospike.delete",
                        "status", deleted ? "success" : "not_found").increment();

                return deleted;

            } catch (Exception e) {
                meterRegistry.counter("aerospike.delete", "status", "error").increment();
                log.error("Failed to delete user profile from Aerospike: {}", userId, e);
                return false;
            }
        });
    }

    /**
     * Batch get user profiles
     * Optimized for high throughput (11M QPS)
     */
    public CompletableFuture<UserProfile[]> batchGetUserProfiles(String[] userIds) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Key[] keys = new Key[userIds.length];
                for (int i = 0; i < userIds.length; i++) {
                    keys[i] = new Key(namespace, userProfileSet, userIds[i]);
                }

                Record[] records = client.get(readPolicy, keys);
                UserProfile[] profiles = new UserProfile[records.length];

                for (int i = 0; i < records.length; i++) {
                    if (records[i] != null) {
                        String json = records[i].getString("profile");
                        profiles[i] = objectMapper.readValue(json, UserProfile.class);
                    }
                }

                meterRegistry.counter("aerospike.batch.read", "count", String.valueOf(userIds.length)).increment();
                return profiles;

            } catch (Exception e) {
                log.error("Failed to batch get user profiles", e);
                throw new RuntimeException("Aerospike batch read failed", e);
            }
        });
    }

    /**
     * Check if user profile exists
     */
    public CompletableFuture<Boolean> exists(String userId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Key key = new Key(namespace, userProfileSet, userId);
                return client.exists(readPolicy, key);
            } catch (Exception e) {
                log.error("Failed to check existence in Aerospike: {}", userId, e);
                return false;
            }
        });
    }

    @PreDestroy
    public void cleanup() {
        if (client != null) {
            client.close();
            log.info("Aerospike client closed");
        }
    }
}
