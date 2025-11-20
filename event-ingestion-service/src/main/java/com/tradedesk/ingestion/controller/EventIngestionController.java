package com.tradedesk.ingestion.controller;

import com.tradedesk.common.model.*;
import com.tradedesk.ingestion.service.EventPublisher;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * High-performance event ingestion controller
 *
 * Performance targets:
 * - 11M QPS read capacity
 * - Sub-10ms p99 latency
 * - Reactive, non-blocking I/O
 */
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
@Slf4j
public class EventIngestionController {

    private final EventPublisher eventPublisher;
    private final MeterRegistry meterRegistry;

    /**
     * Ingest bid request event - most time-critical (100-150ms RTB window)
     */
    @PostMapping("/bid-requests")
    public Mono<ResponseEntity<IngestResponse>> ingestBidRequest(
            @Valid @RequestBody BidRequestEvent event) {

        return Timer.builder("event.ingestion.duration")
                .tag("type", "bid_request")
                .register(meterRegistry)
                .record(() -> {
                    enrichEvent(event);

                    return eventPublisher.publishBidRequest(event)
                            .doOnSuccess(result -> {
                                Counter.builder("event.ingestion.success")
                                        .tag("type", "bid_request")
                                        .register(meterRegistry)
                                        .increment();
                            })
                            .doOnError(error -> {
                                Counter.builder("event.ingestion.error")
                                        .tag("type", "bid_request")
                                        .register(meterRegistry)
                                        .increment();
                                log.error("Failed to ingest bid request: {}", event.getEventId(), error);
                            })
                            .map(result -> ResponseEntity.status(HttpStatus.ACCEPTED)
                                    .body(new IngestResponse(event.getEventId(), "ACCEPTED", Instant.now())))
                            .onErrorReturn(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                    .body(new IngestResponse(event.getEventId(), "FAILED", Instant.now())));
                });
    }

    /**
     * Ingest impression event
     */
    @PostMapping("/impressions")
    public Mono<ResponseEntity<IngestResponse>> ingestImpression(
            @Valid @RequestBody ImpressionEvent event) {

        enrichEvent(event);

        return eventPublisher.publishImpression(event)
                .map(result -> ResponseEntity.accepted()
                        .body(new IngestResponse(event.getEventId(), "ACCEPTED", Instant.now())))
                .doOnSuccess(r -> recordMetric("impression", true))
                .doOnError(e -> recordMetric("impression", false));
    }

    /**
     * Ingest click event
     */
    @PostMapping("/clicks")
    public Mono<ResponseEntity<IngestResponse>> ingestClick(
            @Valid @RequestBody ClickEvent event) {

        enrichEvent(event);

        return eventPublisher.publishClick(event)
                .map(result -> ResponseEntity.accepted()
                        .body(new IngestResponse(event.getEventId(), "ACCEPTED", Instant.now())))
                .doOnSuccess(r -> recordMetric("click", true))
                .doOnError(e -> recordMetric("click", false));
    }

    /**
     * Ingest conversion event - critical for attribution
     */
    @PostMapping("/conversions")
    public Mono<ResponseEntity<IngestResponse>> ingestConversion(
            @Valid @RequestBody ConversionEvent event) {

        enrichEvent(event);

        return eventPublisher.publishConversion(event)
                .map(result -> ResponseEntity.accepted()
                        .body(new IngestResponse(event.getEventId(), "ACCEPTED", Instant.now())))
                .doOnSuccess(r -> recordMetric("conversion", true))
                .doOnError(e -> recordMetric("conversion", false));
    }

    /**
     * Ingest viewability event
     */
    @PostMapping("/viewability")
    public Mono<ResponseEntity<IngestResponse>> ingestViewability(
            @Valid @RequestBody ViewabilityEvent event) {

        enrichEvent(event);

        return eventPublisher.publishViewability(event)
                .map(result -> ResponseEntity.accepted()
                        .body(new IngestResponse(event.getEventId(), "ACCEPTED", Instant.now())))
                .doOnSuccess(r -> recordMetric("viewability", true))
                .doOnError(e -> recordMetric("viewability", false));
    }

    /**
     * Batch ingestion endpoint for high throughput
     * Processes 90M+ records per batch
     */
    @PostMapping("/batch")
    public Mono<ResponseEntity<BatchIngestResponse>> ingestBatch(
            @Valid @RequestBody BatchEventRequest request) {

        long startTime = System.nanoTime();

        return eventPublisher.publishBatch(request.getEvents())
                .collectList()
                .map(results -> {
                    long duration = System.nanoTime() - startTime;
                    long successCount = results.stream().filter(r -> r).count();
                    long failureCount = results.size() - successCount;

                    return ResponseEntity.accepted()
                            .body(new BatchIngestResponse(
                                    request.getEvents().size(),
                                    successCount,
                                    failureCount,
                                    duration / 1_000_000 // convert to ms
                            ));
                });
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public Mono<ResponseEntity<String>> health() {
        return Mono.just(ResponseEntity.ok("OK"));
    }

    /**
     * Enrich event with metadata
     */
    private void enrichEvent(BaseEvent event) {
        if (event.getEventId() == null) {
            event.generateEventId();
        }
        if (event.getTimestamp() == null) {
            event.setCurrentTimestamp();
        }
        if (event.getSchemaVersion() == null) {
            event.setSchemaVersion("1.0");
        }
    }

    /**
     * Record metric
     */
    private void recordMetric(String eventType, boolean success) {
        Counter.builder("event.ingestion." + (success ? "success" : "error"))
                .tag("type", eventType)
                .register(meterRegistry)
                .increment();
    }

    // Response DTOs
    public record IngestResponse(String eventId, String status, Instant timestamp) {}

    public record BatchIngestResponse(int totalEvents, long successCount, long failureCount, long durationMs) {}

    public record BatchEventRequest(java.util.List<BaseEvent> events) {}
}
