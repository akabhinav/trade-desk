package com.tradedesk.attribution.service;

import com.tradedesk.attribution.model.Conversion;
import com.tradedesk.attribution.model.TouchPoint;
import com.tradedesk.common.model.ConversionEvent;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Attribution Service
 *
 * Calculates attribution weights using multiple models:
 * - First-Click: 100% to first touch
 * - Last-Click: 100% to last touch
 * - Linear: Equal weight across all touches
 * - Time-Decay: Exponential decay based on time to conversion
 * - Position-Based: 40% first, 40% last, 20% distributed middle
 * - Data-Driven: ML-based custom weighting
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttributionService {

    private final AttributionGraphService graphService;
    private final MeterRegistry meterRegistry;

    /**
     * Process conversion event and calculate attribution
     * Target: Sub-second attribution updates
     */
    public Mono<ConversionEvent> processConversion(ConversionEvent conversionEvent) {
        Timer.Sample sample = Timer.start(meterRegistry);

        return graphService.getConversionPath(conversionEvent.getUserId(), conversionEvent.getTimestamp())
                .flatMap(touchPoints -> {
                    // Apply attribution model
                    applyAttributionModel(touchPoints, conversionEvent, AttributionModel.TIME_DECAY);

                    // Store conversion in graph
                    return graphService.storeConversion(conversionEvent, touchPoints)
                            .map(stored -> {
                                sample.stop(meterRegistry.timer("attribution.processing.duration",
                                    "status", "success"));
                                meterRegistry.counter("attribution.conversion.processed",
                                    "model", "time_decay").increment();

                                log.info("Attributed conversion {} to {} touchpoints",
                                    conversionEvent.getEventId(), touchPoints.size());

                                return conversionEvent;
                            });
                })
                .doOnError(error -> {
                    sample.stop(meterRegistry.timer("attribution.processing.duration",
                        "status", "error"));
                    log.error("Failed to process attribution for conversion: {}",
                        conversionEvent.getEventId(), error);
                });
    }

    /**
     * First-Click Attribution: 100% to first touch
     */
    public void applyFirstClickAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        touchPoints.get(0).setAttributionWeight(1.0);
        for (int i = 1; i < touchPoints.size(); i++) {
            touchPoints.get(i).setAttributionWeight(0.0);
        }
    }

    /**
     * Last-Click Attribution: 100% to last touch
     */
    public void applyLastClickAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        for (int i = 0; i < touchPoints.size() - 1; i++) {
            touchPoints.get(i).setAttributionWeight(0.0);
        }
        touchPoints.get(touchPoints.size() - 1).setAttributionWeight(1.0);
    }

    /**
     * Linear Attribution: Equal weight across all touches
     */
    public void applyLinearAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        double weight = 1.0 / touchPoints.size();
        for (TouchPoint touchPoint : touchPoints) {
            touchPoint.setAttributionWeight(weight);
        }
    }

    /**
     * Time-Decay Attribution: Exponential decay based on time to conversion
     * More recent touches get higher weight
     */
    public void applyTimeDecayAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        // Half-life of 7 days (touches lose half their value every 7 days)
        final long HALF_LIFE_DAYS = 7;
        final double DECAY_CONSTANT = Math.log(2) / HALF_LIFE_DAYS;

        Instant conversionTime = conversion.getTimestamp();
        double totalWeight = 0.0;

        // Calculate weights
        List<Double> weights = new ArrayList<>();
        for (TouchPoint touchPoint : touchPoints) {
            long daysSinceTouchpoint = Duration.between(touchPoint.getTimestamp(), conversionTime).toDays();
            double weight = Math.exp(-DECAY_CONSTANT * daysSinceTouchpoint);
            weights.add(weight);
            totalWeight += weight;
        }

        // Normalize to sum to 1.0
        for (int i = 0; i < touchPoints.size(); i++) {
            touchPoints.get(i).setAttributionWeight(weights.get(i) / totalWeight);
        }
    }

    /**
     * Position-Based Attribution (U-Shaped)
     * 40% to first touch, 40% to last touch, 20% distributed across middle
     */
    public void applyPositionBasedAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        if (touchPoints.size() == 1) {
            touchPoints.get(0).setAttributionWeight(1.0);
            return;
        }

        if (touchPoints.size() == 2) {
            touchPoints.get(0).setAttributionWeight(0.5);
            touchPoints.get(1).setAttributionWeight(0.5);
            return;
        }

        // First and last get 40% each
        touchPoints.get(0).setAttributionWeight(0.4);
        touchPoints.get(touchPoints.size() - 1).setAttributionWeight(0.4);

        // Middle touches share 20%
        double middleWeight = 0.2 / (touchPoints.size() - 2);
        for (int i = 1; i < touchPoints.size() - 1; i++) {
            touchPoints.get(i).setAttributionWeight(middleWeight);
        }
    }

    /**
     * Data-Driven Attribution using ML
     * Uses historical conversion data to assign weights
     */
    public void applyDataDrivenAttribution(List<TouchPoint> touchPoints, ConversionEvent conversion) {
        if (touchPoints.isEmpty()) return;

        // In production, this would use a trained ML model
        // For now, use a heuristic-based approach

        double totalScore = 0.0;
        List<Double> scores = new ArrayList<>();

        for (TouchPoint touchPoint : touchPoints) {
            double score = calculateTouchPointScore(touchPoint, conversion);
            scores.add(score);
            totalScore += score;
        }

        // Normalize scores to weights
        for (int i = 0; i < touchPoints.size(); i++) {
            touchPoints.get(i).setAttributionWeight(scores.get(i) / totalScore);
        }
    }

    /**
     * Calculate score for a touch point (for data-driven attribution)
     */
    private double calculateTouchPointScore(TouchPoint touchPoint, ConversionEvent conversion) {
        double score = 1.0;

        // Channel effectiveness (display < social < search < email)
        switch (touchPoint.getChannel()) {
            case "email" -> score *= 1.5;
            case "search" -> score *= 1.3;
            case "social" -> score *= 1.1;
            case "display" -> score *= 0.9;
            case "video" -> score *= 1.2;
        }

        // Event type (impression < view < click)
        switch (touchPoint.getEventType()) {
            case "click" -> score *= 2.0;
            case "view" -> score *= 1.5;
            case "impression" -> score *= 1.0;
        }

        // Time decay (more recent = higher score)
        long daysSinceTouchpoint = Duration.between(touchPoint.getTimestamp(), conversion.getTimestamp()).toDays();
        score *= Math.exp(-0.05 * daysSinceTouchpoint); // Gradual decay

        // Cross-device bonus (if device differs from conversion device)
        // This indicates multi-device journey which often indicates higher intent
        if (!touchPoint.getDeviceType().equals(conversion.getMetadata().get("deviceType"))) {
            score *= 1.2;
        }

        return score;
    }

    /**
     * Apply the specified attribution model
     */
    private void applyAttributionModel(List<TouchPoint> touchPoints,
                                       ConversionEvent conversion,
                                       AttributionModel model) {
        switch (model) {
            case FIRST_CLICK -> applyFirstClickAttribution(touchPoints, conversion);
            case LAST_CLICK -> applyLastClickAttribution(touchPoints, conversion);
            case LINEAR -> applyLinearAttribution(touchPoints, conversion);
            case TIME_DECAY -> applyTimeDecayAttribution(touchPoints, conversion);
            case POSITION_BASED -> applyPositionBasedAttribution(touchPoints, conversion);
            case DATA_DRIVEN -> applyDataDrivenAttribution(touchPoints, conversion);
        }
    }

    /**
     * Calculate attributed value for each campaign
     * Returns map of campaignId -> attributed value
     */
    public Mono<java.util.Map<String, BigDecimal>> calculateAttributedValue(ConversionEvent conversion) {
        return graphService.getConversionPath(conversion.getUserId(), conversion.getTimestamp())
                .map(touchPoints -> {
                    applyAttributionModel(touchPoints, conversion, AttributionModel.TIME_DECAY);

                    java.util.Map<String, BigDecimal> attributedValues = new java.util.HashMap<>();
                    BigDecimal totalValue = conversion.getConversionValue();

                    for (TouchPoint touchPoint : touchPoints) {
                        String campaignId = touchPoint.getCampaignId();
                        BigDecimal weight = BigDecimal.valueOf(touchPoint.getAttributionWeight());
                        BigDecimal attributedValue = totalValue.multiply(weight);

                        attributedValues.merge(campaignId, attributedValue, BigDecimal::add);
                    }

                    return attributedValues;
                });
    }

    public enum AttributionModel {
        FIRST_CLICK,
        LAST_CLICK,
        LINEAR,
        TIME_DECAY,
        POSITION_BASED,
        DATA_DRIVEN
    }
}
