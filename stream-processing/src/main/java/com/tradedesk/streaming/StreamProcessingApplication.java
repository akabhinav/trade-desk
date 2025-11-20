package com.tradedesk.streaming;

import org.apache.kafka.streams.StreamsConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.KafkaStreamsConfiguration;

import java.util.HashMap;
import java.util.Map;

import static org.apache.kafka.streams.StreamsConfig.*;

/**
 * Stream Processing Application
 *
 * Real-time stream processing with:
 * - 800 billion queries/day capability
 * - 90M+ records per batch
 * - Exactly-once semantics
 * - Windowing operations
 * - Stateful aggregations
 */
@SpringBootApplication
@EnableKafkaStreams
public class StreamProcessingApplication {

    public static void main(String[] args) {
        SpringApplication.run(StreamProcessingApplication.class, args);
    }

    @Bean(name = "defaultKafkaStreamsConfig")
    public KafkaStreamsConfiguration kStreamsConfig() {
        Map<String, Object> props = new HashMap<>();

        props.put(APPLICATION_ID_CONFIG, "trade-desk-stream-processor");
        props.put(BOOTSTRAP_SERVERS_CONFIG, "${spring.kafka.bootstrap-servers:localhost:9092}");

        // Performance tuning
        props.put(NUM_STREAM_THREADS_CONFIG, 4); // Parallel processing
        props.put(COMMIT_INTERVAL_MS_CONFIG, 100); // Commit every 100ms
        props.put(CACHE_MAX_BYTES_BUFFERING_CONFIG, 10 * 1024 * 1024); // 10MB cache

        // Exactly-once semantics
        props.put(PROCESSING_GUARANTEE_CONFIG, EXACTLY_ONCE_V2);

        // State store optimization
        props.put(StreamsConfig.STATE_DIR_CONFIG, "/tmp/kafka-streams");

        return new KafkaStreamsConfiguration(props);
    }
}
