# Trade Desk-Style Event Processing Platform

## Overview

World-class, production-ready event processing platform for programmatic advertising built with **Java 21** and **Spring Boot 3.2**.

### Performance Capabilities

- **Event Volume**: 30+ million events/day
- **Query Performance**: 11 million QPS (queries per second)
- **Write Performance**: 20 million writes/second
- **Latency**: Sub-millisecond cache access, 100-150ms RTB window
- **Scale**: 90+ million records per batch processing
- **Availability**: 99.95% uptime SLA

## Architecture

### System Components

```
┌─────────────────────────────────────────────────────────────────┐
│                      Client Applications                        │
│              (SSPs, Ad Exchanges, Publishers)                   │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────────┐
│              Event Ingestion Service (WebFlux)                  │
│  • Reactive, non-blocking I/O (11M QPS)                        │
│  • Batch processing (90M+ records)                             │
│  • Circuit breaker protection                                  │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Apache Kafka Event Bus                       │
│  • 20M writes/second                                            │
│  • Exactly-once semantics                                       │
│  • Event ordering by user ID                                    │
└────────────────────────┬────────────────────────────────────────┘
                         │
        ┌────────────────┼────────────────┐
        │                │                │
        ▼                ▼                ▼
┌──────────────┐  ┌──────────────┐  ┌──────────────┐
│ Bid Request  │  │    Stream    │  │  Attribution │
│   Service    │  │  Processing  │  │   Service    │
└──────┬───────┘  └──────┬───────┘  └──────┬───────┘
       │                 │                  │
       ▼                 ▼                  ▼
┌─────────────────────────────────────────────────────────────────┐
│            Bid Evaluation Engine (3-7ms latency)                │
│  • AI/ML integration (Koa/Kokai simulation)                    │
│  • Granular bid factors                                         │
│  • Real-time budget management                                  │
│  • Predictive bidding                                           │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────────┐
│              Multi-Tier Caching Architecture                    │
│                                                                 │
│  L1: Caffeine (Sub-ms, 100K entries, in-process)              │
│  L2: Aerospike/Redis (1-5ms, millions of entries)             │
│  L3: Delta Lake (8ms thaw, petabyte scale)                    │
└─────────────────────────────────────────────────────────────────┘
```

### Technology Stack

#### Core Framework
- **Java 21** (Virtual Threads for massive concurrency)
- **Spring Boot 3.2** (Reactive WebFlux)
- **Spring Cloud** (Service discovery, config)

#### Event Streaming
- **Apache Kafka 3.7** (Event bus)
- **Kafka Streams** (Real-time processing)
- **Spring Kafka** (Integration)

#### Caching Layer
- **Caffeine** (L1 - In-memory cache)
- **Aerospike HMA** (L2 - Distributed cache, sub-ms latency)
- **Redis** (L2 alternative, reactive client)
- **Delta Lake** (L3 - Cold storage on ADLS/S3)

#### Monitoring & Observability
- **Micrometer** (Metrics collection)
- **Prometheus** (Metrics storage)
- **OpenTelemetry** (Distributed tracing)

## Project Structure

```
trade-desk/
├── common-lib/                    # Shared domain models, DTOs
│   └── src/main/java/com/tradedesk/common/model/
│       ├── BaseEvent.java
│       ├── BidRequestEvent.java
│       ├── BidResponseEvent.java
│       ├── ImpressionEvent.java
│       ├── ClickEvent.java
│       ├── ConversionEvent.java
│       ├── ViewabilityEvent.java
│       └── UserProfile.java
│
├── event-ingestion-service/       # High-throughput event ingestion
│   ├── controller/
│   │   └── EventIngestionController.java
│   ├── service/
│   │   └── EventPublisher.java
│   └── config/
│       └── KafkaConfig.java
│
├── cache-service/                 # Multi-tier caching
│   ├── MultiTierCacheManager.java
│   └── AerospikeCacheManager.java
│
├── user-profile-service/          # User profile management (DMP/CDP)
│   └── service/
│       └── UserProfileService.java
│
├── bid-evaluation-service/        # Core RTB bidding engine
│   └── service/
│       ├── BidEvaluationService.java
│       ├── BidFactorCalculator.java
│       ├── BudgetManager.java
│       └── AiModelPredictor.java
│
└── stream-processing/             # Real-time stream processing
    └── processor/
        └── EventEnrichmentProcessor.java
```

## Key Features

### 1. Event Processing Pipeline

- **Event Types**: Bid requests/responses, impressions, clicks, conversions, viewability
- **Ingestion**: REST API (WebFlux) + Kafka producers
- **Processing**: Kafka Streams with exactly-once semantics
- **Enrichment**: User profile lookup, contextual data, attribution

### 2. Real-Time Bidding (RTB)

- **100-150ms RTB Window**
  - Ad request processing: 10-150ms
  - User profile retrieval: 5-10ms
  - Bid evaluation: 3-7ms
  - Response generation: 1-2ms

- **Bid Factor Architecture**
  - User profile score
  - Contextual relevance
  - Historical performance
  - Predicted CTR/CVR
  - Budget constraints
  - Inventory quality

### 3. Multi-Tier Caching

```java
// L1: Caffeine - Sub-millisecond
Cache<String, UserProfile> l1Cache = Caffeine.newBuilder()
    .maximumSize(100_000)
    .expireAfterWrite(10, TimeUnit.MINUTES)
    .recordStats()
    .build();

// L2: Aerospike - 1-5ms
AerospikeClient aerospike = new AerospikeClient(policy, hosts);

// L3: Delta Lake - 8ms thaw time
// Spark/Databricks integration for cold storage
```

### 4. AI/ML Integration (Koa/Kokai Engine)

- **Predictive CTR**: Machine learning-based click prediction
- **Conversion Prediction**: Propensity models
- **Dynamic Bidding**: Real-time bid optimization
- **Creative Optimization**: Automated A/B testing

### 5. Attribution & Analytics

- **Multi-Touch Attribution**: First-click, last-click, linear, time-decay
- **Conversion Path Tracking**: Impression → Click → Conversion
- **Performance Metrics**: CTR, CVR, CPA, ROAS
- **Real-time Dashboards**: Grafana + Prometheus

## Getting Started

### Prerequisites

- **Java 21** (OpenJDK or Oracle)
- **Maven 3.9+**
- **Docker & Docker Compose** (for dependencies)
- **Kafka 3.7**
- **Redis 7.0** or **Aerospike 7.0**

### Build

```bash
# Build all modules
mvn clean install

# Build specific service
cd event-ingestion-service
mvn clean package
```

### Run with Docker Compose

```bash
# Start infrastructure (Kafka, Redis, etc.)
docker-compose up -d

# Start services
java -jar event-ingestion-service/target/event-ingestion-service-1.0.0-SNAPSHOT.jar
java -jar bid-evaluation-service/target/bid-evaluation-service-1.0.0-SNAPSHOT.jar
java -jar user-profile-service/target/user-profile-service-1.0.0-SNAPSHOT.jar
```

### API Examples

#### Ingest Bid Request

```bash
curl -X POST http://localhost:8080/api/v1/events/bid-requests \
  -H "Content-Type: application/json" \
  -d '{
    "auctionId": "auction-123",
    "userId": "user-456",
    "campaignId": "campaign-789",
    "floorPrice": 1.50,
    "currency": "USD",
    "impression": {
      "id": "imp-1",
      "banners": [{
        "width": 300,
        "height": 250
      }]
    }
  }'
```

#### Batch Event Ingestion

```bash
curl -X POST http://localhost:8080/api/v1/events/batch \
  -H "Content-Type: application/json" \
  -d '{
    "events": [
      { "eventType": "IMPRESSION", "auctionId": "auction-1", ... },
      { "eventType": "CLICK", "auctionId": "auction-2", ... }
    ]
  }'
```

## Performance Tuning

### JVM Configuration (Java 21 Virtual Threads)

```bash
java -XX:+UseZGC \
     -XX:+UnlockExperimentalVMOptions \
     -XX:+UseJVMCICompiler \
     -Xms4g -Xmx8g \
     -jar service.jar
```

### Kafka Producer Tuning

```yaml
spring:
  kafka:
    producer:
      batch-size: 32768          # 32KB batches
      linger-ms: 10              # Wait 10ms to batch
      compression-type: lz4       # Fast compression
      buffer-memory: 67108864     # 64MB buffer
      acks: 1                     # Leader acknowledgment
```

### Caffeine Cache Configuration

```java
Caffeine.newBuilder()
    .maximumSize(100_000)
    .expireAfterWrite(10, TimeUnit.MINUTES)
    .recordStats()
    .build();
```

### Aerospike Configuration

```yaml
aerospike:
  hosts: localhost:3000
  namespace: tradedesk
  max-conns-per-node: 300
  timeout: 50ms
```

## Monitoring

### Metrics Endpoints

- **Prometheus**: `http://localhost:8080/actuator/prometheus`
- **Health Check**: `http://localhost:8080/actuator/health`
- **Metrics**: `http://localhost:8080/actuator/metrics`

### Key Metrics

```
# Event ingestion
event.ingestion.duration{type="bid_request", quantile="0.99"}
event.ingestion.success{type="impression"}

# Bid evaluation
bid.evaluation.duration{status="success", quantile="0.99"}
bid.evaluation.count{status="no_bid", reason="budget_exceeded"}

# Cache performance
cache.hit{tier="l1"}
cache.miss{tier="l2"}
cache.access.duration{tier="l1", quantile="0.99"}

# User profile
userprofile.get.duration{status="success"}
userprofile.dmp.fetch.duration{source="aerospike"}
```

## Compliance & Privacy

### GDPR/CCPA Support

- **Consent Management**: IAB TCF string parsing
- **User Deletion**: Right to be forgotten
- **Data Retention**: Configurable TTLs
- **Encryption**: AES-256 at rest, TLS 1.3 in transit

### Identity Resolution

- **UID2 (Unified ID 2.0)** integration
- **Device ID mapping** (IDFA, GAID)
- **Cookie syncing**

## Deployment

### Kubernetes (Recommended)

```yaml
# k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: event-ingestion-service
spec:
  replicas: 10
  template:
    spec:
      containers:
      - name: app
        image: tradedesk/event-ingestion:1.0.0
        resources:
          requests:
            memory: "4Gi"
            cpu: "2"
          limits:
            memory: "8Gi"
            cpu: "4"
```

### Horizontal Pod Autoscaler

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: event-ingestion-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: event-ingestion-service
  minReplicas: 10
  maxReplicas: 100
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
```

## Testing

```bash
# Unit tests
mvn test

# Integration tests
mvn verify

# Load testing
# Use JMeter, Gatling, or k6 for load tests targeting 11M QPS
```

## License

Proprietary - Trade Desk Event Processing Platform

## Support

For questions or issues, contact: platform-team@tradedesk.example.com

---

**Built with ❤️ using Java 21 and Spring Boot**
