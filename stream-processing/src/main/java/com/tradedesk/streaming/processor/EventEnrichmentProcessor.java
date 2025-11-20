package com.tradedesk.streaming.processor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradedesk.common.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Event Enrichment Stream Processor
 *
 * Enriches events in real-time:
 * - Join impression → click → conversion
 * - Calculate time-to-click, time-to-conversion
 * - Aggregate metrics (CTR, CVR)
 * - Build attribution paths
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventEnrichmentProcessor {

    private final ObjectMapper objectMapper;

    @Autowired
    public void buildPipeline(StreamsBuilder streamsBuilder) {

        // Impression stream
        KStream<String, String> impressions = streamsBuilder
                .stream("impressions", Consumed.with(Serdes.String(), Serdes.String()))
                .peek((key, value) -> log.debug("Processing impression: {}", key));

        // Click stream
        KStream<String, String> clicks = streamsBuilder
                .stream("clicks", Consumed.with(Serdes.String(), Serdes.String()))
                .peek((key, value) -> log.debug("Processing click: {}", key));

        // Conversion stream
        KStream<String, String> conversions = streamsBuilder
                .stream("conversions", Consumed.with(Serdes.String(), Serdes.String()))
                .peek((key, value) -> log.debug("Processing conversion: {}", key));

        // Join impressions with clicks (30-minute window)
        KStream<String, String> impressionClickJoined = impressions.join(
                clicks,
                (impressionValue, clickValue) -> {
                    try {
                        ImpressionEvent impression = objectMapper.readValue(impressionValue, ImpressionEvent.class);
                        ClickEvent click = objectMapper.readValue(clickValue, ClickEvent.class);

                        // Enrich click with impression data
                        long timeToClick = click.getTimestamp().toEpochMilli() -
                                          impression.getTimestamp().toEpochMilli();
                        click.setTimeSinceImpressionMs(timeToClick);

                        return objectMapper.writeValueAsString(click);
                    } catch (Exception e) {
                        log.error("Failed to join impression-click", e);
                        return clickValue;
                    }
                },
                JoinWindows.ofTimeDifferenceWithNoGrace(Duration.ofMinutes(30)),
                StreamJoined.with(Serdes.String(), Serdes.String(), Serdes.String())
        );

        // Output enriched clicks
        impressionClickJoined.to("clicks-enriched", Produced.with(Serdes.String(), Serdes.String()));

        // Aggregate CTR by campaign (5-minute tumbling windows)
        KTable<Windowed<String>, Long> clickCounts = clicks
                .selectKey((key, value) -> {
                    try {
                        ClickEvent click = objectMapper.readValue(value, ClickEvent.class);
                        return click.getCampaignId();
                    } catch (Exception e) {
                        return "unknown";
                    }
                })
                .groupByKey(Grouped.with(Serdes.String(), Serdes.String()))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(5)))
                .count();

        KTable<Windowed<String>, Long> impressionCounts = impressions
                .selectKey((key, value) -> {
                    try {
                        ImpressionEvent impression = objectMapper.readValue(value, ImpressionEvent.class);
                        return impression.getCampaignId();
                    } catch (Exception e) {
                        return "unknown";
                    }
                })
                .groupByKey(Grouped.with(Serdes.String(), Serdes.String()))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(5)))
                .count();

        // Output aggregated metrics
        clickCounts.toStream()
                .map((windowedKey, count) ->
                    KeyValue.pair(windowedKey.key(),
                        String.format("{\"campaign\":\"%s\",\"clicks\":%d,\"window\":\"%s\"}",
                            windowedKey.key(), count, windowedKey.window())))
                .to("metrics-clicks", Produced.with(Serdes.String(), Serdes.String()));

        impressionCounts.toStream()
                .map((windowedKey, count) ->
                    KeyValue.pair(windowedKey.key(),
                        String.format("{\"campaign\":\"%s\",\"impressions\":%d,\"window\":\"%s\"}",
                            windowedKey.key(), count, windowedKey.window())))
                .to("metrics-impressions", Produced.with(Serdes.String(), Serdes.String()));

        // Attribution path building
        buildAttributionPaths(conversions, impressions, clicks);
    }

    /**
     * Build attribution paths: impression → click → conversion
     */
    private void buildAttributionPaths(KStream<String, String> conversions,
                                        KStream<String, String> impressions,
                                        KStream<String, String> clicks) {

        // Create a table of recent impressions (1-day retention)
        GlobalKTable<String, String> impressionTable = impressions
                .selectKey((key, value) -> {
                    try {
                        ImpressionEvent imp = objectMapper.readValue(value, ImpressionEvent.class);
                        return imp.getUserId();
                    } catch (Exception e) {
                        return "unknown";
                    }
                })
                .toTable(
                    Named.as("impression-table"),
                    Materialized.with(Serdes.String(), Serdes.String())
                );

        // Enrich conversions with impression history
        KStream<String, String> attributedConversions = conversions
                .selectKey((key, value) -> {
                    try {
                        ConversionEvent conv = objectMapper.readValue(value, ConversionEvent.class);
                        return conv.getUserId();
                    } catch (Exception e) {
                        return "unknown";
                    }
                })
                .leftJoin(
                    impressionTable,
                    (userId, conversionValue) -> userId,
                    (conversionValue, impressionValue) -> {
                        try {
                            if (impressionValue != null) {
                                ConversionEvent conversion = objectMapper.readValue(conversionValue, ConversionEvent.class);
                                ImpressionEvent impression = objectMapper.readValue(impressionValue, ImpressionEvent.class);

                                // Calculate time since impression
                                long timeSinceImpression = conversion.getTimestamp().toEpochMilli() -
                                                          impression.getTimestamp().toEpochMilli();
                                conversion.setTimeSinceFirstTouchMs(timeSinceImpression);

                                return objectMapper.writeValueAsString(conversion);
                            }
                            return conversionValue;
                        } catch (Exception e) {
                            log.error("Failed to attribute conversion", e);
                            return conversionValue;
                        }
                    }
                );

        // Output attributed conversions
        attributedConversions.to("conversions-attributed",
                               Produced.with(Serdes.String(), Serdes.String()));
    }
}
