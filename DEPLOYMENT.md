# Deployment Guide

## Prerequisites

### Development Environment

- **Java**: OpenJDK 21 or Oracle JDK 21
- **Maven**: 3.9 or higher
- **Docker**: 20.10 or higher
- **Docker Compose**: 2.0 or higher
- **Git**: 2.30 or higher

### Production Environment

- **Kubernetes**: 1.28 or higher
- **Helm**: 3.12 or higher
- **Kafka**: 3.7 or higher
- **Aerospike**: 7.0 or higher
- **Redis**: 7.0 or higher (alternative to Aerospike)

## Local Development Setup

### 1. Clone Repository

```bash
git clone https://github.com/your-org/trade-desk-platform.git
cd trade-desk-platform
```

### 2. Build All Services

```bash
# Build all modules
mvn clean install -DskipTests

# Build with tests
mvn clean install
```

### 3. Start Infrastructure with Docker Compose

```bash
# Start all infrastructure services
docker-compose up -d

# Check services are running
docker-compose ps

# View logs
docker-compose logs -f kafka
```

### 4. Start Application Services

#### Option A: Run from IDE
- Import project as Maven project
- Run each service's main application class:
  - `EventIngestionApplication`
  - `BidEvaluationApplication`
  - `UserProfileApplication`
  - `StreamProcessingApplication`

#### Option B: Run from Command Line

```bash
# Terminal 1: Event Ingestion Service (Port 8080)
cd event-ingestion-service
mvn spring-boot:run

# Terminal 2: Bid Evaluation Service (Port 8081)
cd bid-evaluation-service
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081

# Terminal 3: User Profile Service (Port 8082)
cd user-profile-service
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8082

# Terminal 4: Stream Processing (Port 8083)
cd stream-processing
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8083
```

### 5. Verify Deployment

```bash
# Check Event Ingestion Service
curl http://localhost:8080/api/v1/events/health

# Check metrics
curl http://localhost:8080/actuator/prometheus

# Check Kafka topics
docker exec -it kafka kafka-topics --bootstrap-server localhost:9092 --list

# Check Redis
docker exec -it redis redis-cli ping
```

## Production Deployment

### Kubernetes Deployment

#### 1. Build Docker Images

```bash
# Build all service images
./build-docker-images.sh

# Tag for registry
docker tag event-ingestion-service:1.0.0 your-registry.io/event-ingestion:1.0.0
docker tag bid-evaluation-service:1.0.0 your-registry.io/bid-evaluation:1.0.0
docker tag user-profile-service:1.0.0 your-registry.io/user-profile:1.0.0
docker tag stream-processing:1.0.0 your-registry.io/stream-processing:1.0.0

# Push to registry
docker push your-registry.io/event-ingestion:1.0.0
docker push your-registry.io/bid-evaluation:1.0.0
docker push your-registry.io/user-profile:1.0.0
docker push your-registry.io/stream-processing:1.0.0
```

#### 2. Create Kubernetes Namespace

```bash
kubectl create namespace trade-desk-prod
```

#### 3. Deploy Services

```bash
# Deploy Event Ingestion Service
kubectl apply -f k8s/event-ingestion-deployment.yaml
kubectl apply -f k8s/event-ingestion-service.yaml
kubectl apply -f k8s/event-ingestion-hpa.yaml

# Deploy Bid Evaluation Service
kubectl apply -f k8s/bid-evaluation-deployment.yaml
kubectl apply -f k8s/bid-evaluation-service.yaml
kubectl apply -f k8s/bid-evaluation-hpa.yaml

# Deploy User Profile Service
kubectl apply -f k8s/user-profile-deployment.yaml
kubectl apply -f k8s/user-profile-service.yaml

# Deploy Stream Processing
kubectl apply -f k8s/stream-processing-deployment.yaml
```

#### 4. Configure Ingress

```bash
kubectl apply -f k8s/ingress.yaml
```

#### 5. Monitor Deployment

```bash
# Check pod status
kubectl get pods -n trade-desk-prod

# Check logs
kubectl logs -f deployment/event-ingestion-service -n trade-desk-prod

# Check HPA status
kubectl get hpa -n trade-desk-prod

# Watch autoscaling
kubectl get hpa event-ingestion-hpa -n trade-desk-prod --watch
```

## Configuration Management

### Environment Variables

#### Event Ingestion Service

```bash
# Kafka configuration
KAFKA_BOOTSTRAP_SERVERS=kafka-1:9092,kafka-2:9092,kafka-3:9092
KAFKA_PRODUCER_BATCH_SIZE=32768
KAFKA_PRODUCER_LINGER_MS=10
KAFKA_PRODUCER_COMPRESSION_TYPE=lz4

# Server configuration
SERVER_PORT=8080
SERVER_NETTY_WORKER_COUNT=200

# Resilience
RESILIENCE4J_CIRCUITBREAKER_INSTANCES_KAFKA_FAILURE_RATE_THRESHOLD=50
```

#### Bid Evaluation Service

```bash
# Cache configuration
CACHE_L1_MAX_SIZE=100000
CACHE_L1_TTL_MINUTES=10
CACHE_L2_TTL_MINUTES=60

# Aerospike configuration
AEROSPIKE_HOSTS=aerospike-1:3000,aerospike-2:3000,aerospike-3:3000
AEROSPIKE_NAMESPACE=tradedesk
AEROSPIKE_TTL_SECONDS=3600

# Redis configuration (alternative)
SPRING_REDIS_HOST=redis-master
SPRING_REDIS_PORT=6379
SPRING_REDIS_PASSWORD=your-password
```

#### User Profile Service

```bash
# DMP/CDP configuration
DMP_API_URL=https://dmp.example.com/api/v1
DMP_API_KEY=your-api-key
DMP_TIMEOUT_MS=10

# Privacy configuration
PRIVACY_GDPR_ENABLED=true
PRIVACY_CCPA_ENABLED=true
PRIVACY_DATA_RETENTION_DAYS=90
```

### Secrets Management

```bash
# Create Kubernetes secrets
kubectl create secret generic kafka-secrets \
  --from-literal=username=admin \
  --from-literal=password=your-password \
  -n trade-desk-prod

kubectl create secret generic redis-secrets \
  --from-literal=password=your-redis-password \
  -n trade-desk-prod

kubectl create secret generic aerospike-secrets \
  --from-literal=username=admin \
  --from-literal=password=your-aerospike-password \
  -n trade-desk-prod
```

## Performance Tuning

### JVM Options

#### For High Throughput Services (Event Ingestion, Bid Evaluation)

```bash
JAVA_OPTS="
  -Xms8g -Xmx8g
  -XX:+UseZGC
  -XX:+UnlockExperimentalVMOptions
  -XX:+UseJVMCICompiler
  -XX:+AlwaysPreTouch
  -XX:+DisableExplicitGC
  -XX:MaxGCPauseMillis=200
  -XX:ParallelGCThreads=8
  -XX:ConcGCThreads=2
  -Djava.awt.headless=true
  -Dfile.encoding=UTF-8
"
```

#### For Memory-Intensive Services (User Profile, Cache)

```bash
JAVA_OPTS="
  -Xms16g -Xmx16g
  -XX:+UseZGC
  -XX:+UnlockExperimentalVMOptions
  -XX:MaxGCPauseMillis=200
  -XX:+AlwaysPreTouch
  -XX:MaxDirectMemorySize=4g
"
```

### Kafka Tuning

#### Producer Configuration

```properties
# High throughput
batch.size=32768
linger.ms=10
compression.type=lz4
buffer.memory=67108864
acks=1

# Idempotence
enable.idempotence=true
max.in.flight.requests.per.connection=5
```

#### Consumer Configuration

```properties
# Performance
fetch.min.bytes=50000
fetch.max.wait.ms=500
max.poll.records=500

# Reliability
enable.auto.commit=false
auto.offset.reset=earliest
```

### Aerospike Tuning

```bash
# aerospike.conf
service {
    proto-fd-max 15000
    feature-key-file /etc/aerospike/features.conf
}

namespace tradedesk {
    replication-factor 2
    memory-size 100G
    default-ttl 1h

    storage-engine memory {
        data-in-memory true
    }
}

network {
    service {
        address any
        port 3000
        access-address 10.0.0.1
    }

    fabric {
        port 3001
    }

    info {
        port 3003
    }
}
```

## Monitoring Setup

### 1. Deploy Prometheus

```bash
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo update

helm install prometheus prometheus-community/kube-prometheus-stack \
  --namespace monitoring \
  --create-namespace \
  --set prometheus.prometheusSpec.retention=30d \
  --set prometheus.prometheusSpec.storageSpec.volumeClaimTemplate.spec.resources.requests.storage=100Gi
```

### 2. Deploy Grafana Dashboards

```bash
kubectl apply -f monitoring/grafana/dashboards/
```

### 3. Configure Alerts

```bash
kubectl apply -f monitoring/alerts/
```

### Key Metrics to Monitor

#### Application Metrics
- `event.ingestion.duration{quantile="0.99"}`
- `bid.evaluation.duration{quantile="0.99"}`
- `cache.hit{tier="l1"}` / `cache.miss{tier="l1"}`
- `userprofile.get.duration`

#### Infrastructure Metrics
- JVM heap usage
- GC pause time
- CPU utilization
- Network I/O
- Kafka lag
- Redis/Aerospike latency

#### Business Metrics
- Events per second
- Bid win rate
- Campaign spend rate
- CTR, CVR, ROAS

## Scaling Guidelines

### Horizontal Scaling Triggers

#### Event Ingestion Service
- Scale up when: CPU > 70% OR request queue > 1000
- Scale down when: CPU < 30% AND request queue < 100
- Min replicas: 10
- Max replicas: 100

#### Bid Evaluation Service
- Scale up when: CPU > 80% OR latency P99 > 10ms
- Scale down when: CPU < 40% AND latency P99 < 5ms
- Min replicas: 20
- Max replicas: 200

#### User Profile Service
- Scale up when: CPU > 70% OR cache miss rate > 30%
- Scale down when: CPU < 30% AND cache miss rate < 10%
- Min replicas: 10
- Max replicas: 50

### Vertical Scaling Guidelines

| Service | CPU (cores) | Memory (GB) | Disk (GB) |
|---------|------------|-------------|-----------|
| Event Ingestion | 2-4 | 4-8 | 10 |
| Bid Evaluation | 4-8 | 8-16 | 10 |
| User Profile | 2-4 | 8-16 | 10 |
| Stream Processing | 4-8 | 8-16 | 20 |

## Disaster Recovery

### Backup Strategy

```bash
# Kafka topic backup
kafka-reassign-partitions --zookeeper zk:2181 --generate \
  --topics-to-move-json-file topics.json \
  --broker-list "1,2,3"

# Aerospike backup
asbackup --namespace tradedesk --directory /backups/aerospike/

# Redis backup
redis-cli --rdb /backups/redis/dump.rdb
```

### Restore Procedure

```bash
# Restore Kafka topic
kafka-reassign-partitions --zookeeper zk:2181 --execute \
  --reassignment-json-file reassignment.json

# Restore Aerospike
asrestore --namespace tradedesk --directory /backups/aerospike/

# Restore Redis
redis-cli --rdb /backups/redis/dump.rdb
```

### Multi-Region Failover

```bash
# Enable Kafka MirrorMaker 2.0 for cross-region replication
kafka-mirror-maker --consumer.config consumer.properties \
  --producer.config producer.properties \
  --num.streams 4
```

## Troubleshooting

### Common Issues

#### High Latency

```bash
# Check JVM GC
kubectl exec -it pod-name -- jstat -gcutil 1 1000

# Check cache hit rate
curl http://localhost:8080/actuator/metrics/cache.hit

# Check Kafka lag
kafka-consumer-groups --bootstrap-server kafka:9092 --describe --group trade-desk-group
```

#### Out of Memory

```bash
# Get heap dump
kubectl exec -it pod-name -- jmap -dump:format=b,file=/tmp/heap.hprof 1

# Analyze with VisualVM or Eclipse MAT
```

#### Circuit Breaker Open

```bash
# Check circuit breaker status
curl http://localhost:8080/actuator/health | jq '.components.circuitBreakers'

# Reset circuit breaker
curl -X POST http://localhost:8080/actuator/circuitbreakers/kafka/reset
```

## Health Checks

### Liveness Probe

```yaml
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 60
  periodSeconds: 10
  timeoutSeconds: 5
  failureThreshold: 3
```

### Readiness Probe

```yaml
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  initialDelaySeconds: 30
  periodSeconds: 10
  timeoutSeconds: 5
  failureThreshold: 3
```

---

**For production support, contact**: devops@trade-desk.example.com
