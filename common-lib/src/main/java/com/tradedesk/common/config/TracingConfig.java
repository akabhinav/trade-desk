package com.tradedesk.common.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.semconv.ResourceAttributes;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Distributed Tracing Configuration with OpenTelemetry
 *
 * Provides end-to-end request tracing:
 * - Trace propagation across services
 * - Latency breakdown by operation
 * - Error tracking
 * - Span attributes for debugging
 *
 * Supports: Jaeger, Zipkin, Datadog, New Relic
 */
@Configuration
public class TracingConfig {

    @Value("${spring.application.name}")
    private String serviceName;

    @Value("${tracing.otlp.endpoint:http://localhost:4317}")
    private String otlpEndpoint;

    @Value("${tracing.sampling.ratio:0.1}")
    private double samplingRatio;

    @Bean
    public OpenTelemetry openTelemetry() {
        // Resource attributes
        Resource resource = Resource.getDefault()
                .merge(Resource.create(Attributes.builder()
                        .put(ResourceAttributes.SERVICE_NAME, serviceName)
                        .put(ResourceAttributes.SERVICE_VERSION, "1.0.0")
                        .put(ResourceAttributes.DEPLOYMENT_ENVIRONMENT, "production")
                        .build()));

        // OTLP exporter (sends traces to collector)
        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
                .setEndpoint(otlpEndpoint)
                .build();

        // Batch processor for performance
        BatchSpanProcessor batchProcessor = BatchSpanProcessor.builder(spanExporter)
                .setMaxQueueSize(2048)
                .setMaxExportBatchSize(512)
                .setScheduleDelay(java.time.Duration.ofMillis(100))
                .build();

        // Tracer provider with sampling
        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
                .addSpanProcessor(batchProcessor)
                .setResource(resource)
                .setSampler(Sampler.traceIdRatioBased(samplingRatio))
                .build();

        // OpenTelemetry SDK
        return OpenTelemetrySdk.builder()
                .setTracerProvider(tracerProvider)
                .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                .buildAndRegisterGlobal();
    }

    /**
     * Custom span attributes for RTB context
     */
    public static class SpanAttributes {
        public static final String AUCTION_ID = "rtb.auction.id";
        public static final String USER_ID = "rtb.user.id";
        public static final String CAMPAIGN_ID = "rtb.campaign.id";
        public static final String BID_PRICE = "rtb.bid.price";
        public static final String BID_WON = "rtb.bid.won";
        public static final String CACHE_HIT = "cache.hit";
        public static final String CACHE_TIER = "cache.tier";
        public static final String FRAUD_SCORE = "fraud.score";
        public static final String ATTRIBUTION_MODEL = "attribution.model";
    }
}
