package com.tradedesk.benchmarks;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradedesk.common.model.BidRequestEvent;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.concurrent.TimeUnit;

/**
 * Serialization Performance Benchmarks
 *
 * Compares:
 * - JSON (Jackson)
 * - Protobuf (if implemented)
 * - Avro (if implemented)
 *
 * Tests serialization/deserialization latency
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(1)
@Warmup(iterations = 3)
@Measurement(iterations = 5)
public class SerializationBenchmark {

    private ObjectMapper objectMapper;
    private BidRequestEvent bidRequest;
    private String jsonString;

    @Setup
    public void setup() throws Exception {
        objectMapper = new ObjectMapper();

        bidRequest = BidRequestEvent.builder()
                .auctionId("auction-123")
                .userId("user-456")
                .campaignId("campaign-789")
                .build();

        jsonString = objectMapper.writeValueAsString(bidRequest);
    }

    /**
     * Benchmark JSON serialization
     */
    @Benchmark
    public void jsonSerialization(Blackhole blackhole) throws Exception {
        String json = objectMapper.writeValueAsString(bidRequest);
        blackhole.consume(json);
    }

    /**
     * Benchmark JSON deserialization
     */
    @Benchmark
    public void jsonDeserialization(Blackhole blackhole) throws Exception {
        BidRequestEvent event = objectMapper.readValue(jsonString, BidRequestEvent.class);
        blackhole.consume(event);
    }
}
