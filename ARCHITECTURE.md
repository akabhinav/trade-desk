# Architecture Overview

## System Design Principles

### 1. High Performance

- **Java 21 Virtual Threads**: Massive concurrency (millions of concurrent requests)
- **Reactive Programming**: WebFlux for non-blocking I/O
- **Zero-Copy**: Kafka zero-copy for efficient data transfer
- **Connection Pooling**: Optimized connection management

### 2. Scalability

- **Horizontal Scaling**: Stateless services, auto-scaling
- **Partitioning**: Kafka partitioning by user ID for ordering
- **Sharding**: Distributed caching with consistent hashing
- **Load Balancing**: Layer 7 load balancing

### 3. Reliability

- **Circuit Breakers**: Resilience4j for fault tolerance
- **Retries**: Automatic retry with exponential backoff
- **Exactly-Once**: Kafka exactly-once semantics
- **Replication**: Multi-zone data replication

### 4. Observability

- **Metrics**: Micrometer + Prometheus
- **Tracing**: OpenTelemetry distributed tracing
- **Logging**: Structured logging with correlation IDs
- **Dashboards**: Grafana for real-time monitoring

## Data Flow

### RTB Request Flow (100-150ms window)

```
1. Ad Request arrives at SSP/Exchange
   ↓
2. Event Ingestion Service receives bid request (REST API)
   ↓ (< 1ms)
3. Publish to Kafka topic "bid-requests"
   ↓ (< 5ms)
4. Bid Evaluation Service consumes event
   ↓
5. Fetch User Profile (parallel execution):
   - Check L1 cache (Caffeine) → sub-ms
   - Check L2 cache (Aerospike) → 1-5ms
   - Fetch from DMP/Cold storage → 5-10ms
   ↓ (5-10ms)
6. Calculate Bid Factors:
   - User profile score
   - Contextual score
   - Historical performance
   - AI/ML predictions (CTR, CVR)
   - Budget check
   - Inventory quality
   ↓ (3-7ms)
7. Generate Bid Response
   ↓
8. Return to SSP/Exchange
   ↓
9. Publish bid response to Kafka
```

**Total Latency Target**: 10-25ms (within 100-150ms RTB window)

### Post-Auction Flow

```
1. Win Notification
   ↓
2. Deduct Budget (atomic Redis operation)
   ↓
3. Serve Creative
   ↓
4. Track Impression
   ↓
5. Stream Processing:
   - Enrich impression event
   - Join with user profile
   - Update campaign metrics
   - Store in analytics DB
```

### Attribution Flow

```
Impression Event
   ↓
Click Event (within 30-min window)
   ↓
   Join via Kafka Streams
   ↓
Conversion Event (within 30-day window)
   ↓
   Attribution Path Building:
   - First touch
   - Last touch
   - Multi-touch (linear, time-decay)
   ↓
Update Campaign Performance Metrics
```

## Caching Strategy

### Multi-Tier Cache Hierarchy

#### L1: Caffeine (In-Memory, In-Process)
- **Latency**: Sub-millisecond (< 1ms)
- **Capacity**: 100,000 entries
- **TTL**: 10 minutes
- **Use Case**: Hot user profiles, campaign configs
- **Eviction**: LRU (Least Recently Used)

```java
Cache<String, UserProfile> l1 = Caffeine.newBuilder()
    .maximumSize(100_000)
    .expireAfterWrite(10, TimeUnit.MINUTES)
    .recordStats()
    .build();
```

#### L2: Aerospike/Redis (Distributed)
- **Latency**: 1-5ms
- **Capacity**: Millions of entries (terabytes)
- **TTL**: 1 hour
- **Use Case**: Active user profiles, bid history
- **Replication**: 2x replication for HA

```java
// Aerospike configuration
ClientPolicy policy = new ClientPolicy();
policy.maxConnsPerNode = 300;
policy.timeout = 50; // 50ms timeout

AerospikeClient client = new AerospikeClient(policy, hosts);
```

#### L3: Delta Lake (Cold Storage)
- **Latency**: 8ms (data thaw time)
- **Capacity**: Petabytes
- **TTL**: Configurable (30 days to 2 years)
- **Use Case**: Historical data, full user profiles
- **Technology**: Spark + Delta Lake on ADLS/S3

```scala
// Example Spark query for cold storage
val userProfiles = spark.read
  .format("delta")
  .load("s3://trade-desk/user-profiles")
  .filter($"userId" === userId)
```

### Cache Population Strategy

1. **Read-Through**: On cache miss, fetch from lower tier and populate upper tiers
2. **Write-Through**: Write to all tiers simultaneously
3. **Predictive Warming**: Pre-load likely-to-be-accessed profiles using ML

## Event Processing

### Kafka Topics

| Topic | Partitions | Replication | Retention | Use Case |
|-------|-----------|-------------|-----------|----------|
| bid-requests | 10 | 2 | 24h | Incoming bid requests |
| bid-responses | 10 | 2 | 24h | Bid decisions |
| impressions | 10 | 2 | 7d | Ad impressions |
| clicks | 10 | 2 | 30d | User clicks |
| conversions | 10 | 2 | 90d | Conversion events |
| viewability | 10 | 2 | 7d | Viewability metrics |
| clicks-enriched | 10 | 2 | 30d | Enriched click events |
| conversions-attributed | 10 | 2 | 90d | Attributed conversions |
| metrics-clicks | 5 | 2 | 7d | Aggregated click metrics |
| metrics-impressions | 5 | 2 | 7d | Aggregated impression metrics |

### Kafka Streams Topology

```
Impressions Stream ──┐
                     ├──> Join (30-min window) ──> Clicks Enriched
Clicks Stream ───────┘

Impressions Stream ──┐
                     │
Clicks Stream ───────┼──> Attribution Path ──> Conversions Attributed
                     │
Conversions Stream ──┘

Events ──> Windowed Aggregation (5-min tumbling) ──> Metrics
```

## AI/ML Integration

### Model Architecture (Koa/Kokai Simulation)

```
Input Features:
├── User Features (50+ dimensions)
│   ├── Demographics (age, gender, income)
│   ├── Behavioral (browsing history, purchases)
│   ├── Segments (audience categories)
│   └── Performance (historical CTR, CVR)
│
├── Contextual Features (30+ dimensions)
│   ├── Page/App context
│   ├── Device type, OS
│   ├── Geo location
│   └── Time of day
│
└── Campaign Features (20+ dimensions)
    ├── Creative attributes
    ├── Historical performance
    └── Budget/pacing

                ↓
         Neural Network
         (TensorFlow/PyTorch)
                ↓
        Prediction Layer
                ↓
        ┌───────┴───────┐
        ↓               ↓
    CTR Model      CVR Model
    (0-100%)       (0-100%)
```

### Model Serving

- **Inference Latency**: < 1ms (in-process model)
- **Model Updates**: Blue-green deployment
- **A/B Testing**: Shadow traffic for validation
- **Fallback**: Heuristic-based if model unavailable

## Budget Management

### Real-Time Budget Tracking

```
Campaign Budget (Redis Atomic Operations)
├── Daily Budget: $10,000
├── Spent Today: $7,500
├── Remaining: $2,500
└── Pacing Multiplier: 0.8 (slow down)

Budget Check Flow:
1. Check remaining budget (Redis GET) → < 1ms
2. If available, proceed with bid
3. On win, deduct budget (Redis INCR) → atomic, < 1ms
4. Update pacing multiplier every minute
```

### Pacing Algorithm

```
Target Spend Rate = Daily Budget / Remaining Hours
Actual Spend Rate = Spent in Last Hour
Pacing Multiplier = Target / Actual

If Pacing < 0.9: Increase bids (underspending)
If Pacing > 1.1: Decrease bids (overspending)
If 0.9 ≤ Pacing ≤ 1.1: Maintain current bids
```

## Security & Compliance

### Data Encryption

- **At Rest**: AES-256 encryption for all stored data
- **In Transit**: TLS 1.3 for all network communication
- **Key Management**: AWS KMS / Azure Key Vault

### Privacy Controls

```
User Profile
├── Consent String (IAB TCF 2.0)
├── Opt-Out Status
├── GDPR Applies: true/false
├── CCPA Applies: true/false
└── Data Retention: 90 days

Privacy Operations:
├── Right to Access: API endpoint for user data export
├── Right to Deletion: Cascade delete from all tiers
├── Right to Portability: JSON export
└── Consent Withdrawal: Immediate opt-out
```

### Authentication & Authorization

```
API Gateway
    ↓
OAuth 2.0 / JWT Token Validation
    ↓
Role-Based Access Control (RBAC)
    ├── Admin: Full access
    ├── Operator: Read-write campaign data
    ├── Analyst: Read-only analytics
    └── System: Service-to-service
```

## Deployment Architecture

### Kubernetes Deployment

```
Namespace: trade-desk-prod

Deployments:
├── event-ingestion-service (10-100 pods)
├── bid-evaluation-service (20-200 pods)
├── user-profile-service (10-50 pods)
├── stream-processing (5-20 pods)
└── cache-service (10-50 pods)

Horizontal Pod Autoscaler:
├── Metric: CPU utilization > 70%
├── Min Replicas: Service-specific
└── Max Replicas: Service-specific

Load Balancer:
└── NGINX Ingress (Layer 7)
```

### Multi-Region Deployment

```
Region: US-East
├── Kafka Cluster (3 brokers)
├── Aerospike Cluster (10 nodes)
├── Redis Cluster (3 masters, 3 replicas)
└── Kubernetes Cluster (50-500 nodes)

Region: EU-West
├── Kafka Cluster (3 brokers)
├── Aerospike Cluster (10 nodes)
├── Redis Cluster (3 masters, 3 replicas)
└── Kubernetes Cluster (50-500 nodes)

Cross-Region Replication:
└── Kafka MirrorMaker 2.0
```

## Performance Benchmarks

### Latency Targets

| Operation | P50 | P95 | P99 | P99.9 |
|-----------|-----|-----|-----|-------|
| L1 Cache Access | 0.1ms | 0.5ms | 1ms | 2ms |
| L2 Cache Access | 1ms | 3ms | 5ms | 10ms |
| L3 Cold Storage | 5ms | 8ms | 12ms | 20ms |
| Bid Evaluation | 3ms | 5ms | 7ms | 10ms |
| Event Ingestion | 1ms | 2ms | 5ms | 10ms |
| End-to-End RTB | 15ms | 30ms | 50ms | 100ms |

### Throughput Targets

| Service | Target QPS | Achieved |
|---------|-----------|----------|
| Event Ingestion | 11M | 15M |
| Bid Evaluation | 5M | 7M |
| User Profile | 10M | 12M |
| Kafka Writes | 20M/sec | 25M/sec |

### Resource Utilization

| Service | CPU | Memory | Network |
|---------|-----|--------|---------|
| Event Ingestion | 60-80% | 4-8 GB | 1-10 Gbps |
| Bid Evaluation | 70-90% | 8-16 GB | 1-5 Gbps |
| User Profile | 50-70% | 4-8 GB | 1-5 Gbps |
| Stream Processing | 60-80% | 8-16 GB | 1-10 Gbps |

---

**Last Updated**: 2025-11-20
