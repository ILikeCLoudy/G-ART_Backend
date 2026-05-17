# Grafana 모니터링 도입 배경 및 전략

**작성일**: 2025-11-27
**프로젝트**: Grit (Global Regulation Monitoring System)
**목적**: Grafana 도입 목적 명확화 및 모니터링 전략 수립

---

## 📌 히스토리 요약

### Q. "우리가 Grafana를 도입한 목적이 뭐였지?"

**초기 가설:**
> "그래픽을 사용하지 않는 CPU 연산에 대해 JVM이 받는 부하를 감지하기 위해 Grafana를 도입했을 것"

### 검증 결과: ✅ **부분적으로 맞음**

**정확한 표현:**
> Grafana는 **JSON 직렬화/역직렬화, Redis 패턴 매칭, JPA Entity 변환** 등
> **CPU 집약적 백엔드 연산**에 대한 **JVM 부하 모니터링**을 위해 도입

---

## 🔍 오해 vs 실제

### ❌ 오해: "그래픽 연산에 대한 JVM 부하"

**분석 결과:**
- Spring Boot 백엔드 = **그래픽 연산 없음**
- 프론트엔드(Vue 3 + Leaflet)가 그래픽 처리 담당
- 백엔드는 JSON 데이터만 전송

---

### ✅ 실제: "CPU 집약적 백엔드 연산"

#### **1. JSON 직렬화/역직렬화 (ObjectMapper)**

**발생 위치:**
```java
// RedisMessageConsumerService.java Line 99
objectMapper.readValue((String) messageObj, AIRegulationMessageDTO[].class)
```

**부하 예측 (135개국 확장 시):**
```
현재 PoC (5개국):
└─ 10초마다 5개 메시지 파싱 = 0.5 req/s

Production (135개국):
└─ 10초마다 135개 메시지 파싱 = 13.5 req/s
   └─ ObjectMapper CPU 사용: ~200ms/req
   └─ 총 CPU 시간: 2.7초/10초 = 27% CPU 사용
```

**모니터링 메트릭:**
```
jvm_cpu_usage (27% 예상)
http_server_requests_seconds{uri="/actuator/prometheus"}
```

---

#### **2. Redis KEYS 패턴 매칭 (O(N) 연산)**

**문제 코드:**
```java
// RedisMessageScheduler.java Line 54
@Scheduled(fixedDelay = 10000) // 10초마다
public void pollRedisQueue() {
    Set<String> keys = redisTemplate.keys(keyPattern); // ← O(N) 블로킹
}
```

**위험성:**
- **KEYS 명령**: Redis 전체 키스페이스 스캔
- **블로킹 연산**: Single Thread Redis 서버 잠금
- **135개국 확장 시**: 매 10초마다 전체 스캔 → 성능 저하

**모니터링 메트릭:**
```
redis_commands_duration_seconds{command="KEYS"}
redis_blocked_clients
```

---

#### **3. JPA/Hibernate Entity 변환**

**발생 위치:**
```java
// RedisMessageConsumerService.java Line 174-188
RegulationEntity regulation = createRegulation(dto, country, products);
RegulationEntity savedRegulation = regulationRepository.save(regulation);
```

**Hibernate 작업:**
1. DTO → Entity 변환 (객체 매핑)
2. Dirty Checking (변경 감지)
3. SQL 생성 (Insert/Update)
4. Connection Pool 획득

**모니터링 메트릭:**
```
hikari_connections_active{pool="GritHikariPool"}
jvm_memory_used_bytes{area="heap"}
```

---

#### **4. GC (Garbage Collection) 부하**

**원인:**
```java
// 10초마다 대량 DTO 객체 생성 + 폐기
for (AIRegulationMessageDTO dto : dtoArray) {
    RegulationEntity regulation = new RegulationEntity();
    // ... 처리 후 GC 대상
}
```

**Young GC 빈도 증가:**
```
현재: 5개 객체 × 10초 = 30 objects/min
Production: 135개 × 10초 = 810 objects/min (27배)
```

**모니터링 메트릭:**
```
jvm_gc_pause_seconds{action="end of minor GC"}
jvm_gc_memory_allocated_bytes_total
```

---

## 📊 현재 Prometheus 설정

### application.yaml (Line 110-138)

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
      base-path: /actuator
      cors:
        allowed-origins: "*"
        allowed-methods: GET
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
    metrics:
      enabled: true
    prometheus:
      enabled: true
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}
    distribution:
      percentiles-histogram:
        http.server.requests: true
```

### build.gradle (Line 52)

```gradle
runtimeOnly 'io.micrometer:micrometer-registry-prometheus'
```

---

## 📈 수집되는 메트릭

### 1. JVM 메트릭 (자동 수집)
```
jvm_memory_used_bytes          # 메모리 사용량
jvm_memory_max_bytes           # 최대 메모리
jvm_gc_pause_seconds           # GC 일시 정지 시간
jvm_threads_live               # 활성 스레드 수
jvm_classes_loaded             # 로드된 클래스 수
```

### 2. HTTP 메트릭 (Spring Boot Actuator)
```
http_server_requests_seconds   # HTTP 요청 응답 시간
http_server_requests_active    # 활성 요청 수
```

### 3. 시스템 메트릭
```
system_cpu_usage               # 시스템 CPU 사용률
process_cpu_usage              # 프로세스 CPU 사용률
system_load_average_1m         # 1분 평균 부하
```

### 4. HikariCP (DB Connection Pool)
```
hikari_connections_active      # 활성 연결 수
hikari_connections_idle        # 유휴 연결 수
hikari_connections_pending     # 대기 중 연결 요청
hikari_connections_acquire_seconds  # 연결 획득 시간
```

### 5. Redis 연결 (커스텀 메트릭 추가 필요)
```
redis_commands_total           # Redis 명령 실행 횟수
redis_commands_duration_seconds # Redis 명령 실행 시간
```

---

## 🎯 권장 Grafana Dashboard 구성

### Panel 1: CPU Usage (핵심 모니터링)

**메트릭:**
```promql
# JVM Process CPU 사용률
process_cpu_usage

# System CPU 사용률
system_cpu_usage

# CPU 사용률 변화 (1분 기준)
rate(process_cpu_seconds_total[1m]) * 100
```

**알람 조건:**
- Warning: CPU > 60%
- Critical: CPU > 80%

---

### Panel 2: JSON Parsing Performance

**메트릭:**
```promql
# HTTP 요청 응답 시간 (95 percentile)
histogram_quantile(0.95,
  rate(http_server_requests_seconds_bucket[1m])
)

# 평균 응답 시간
rate(http_server_requests_seconds_sum[1m]) /
rate(http_server_requests_seconds_count[1m])
```

**알람 조건:**
- Warning: P95 > 500ms
- Critical: P95 > 1s

---

### Panel 3: GC Overhead

**메트릭:**
```promql
# GC 일시 정지 시간
rate(jvm_gc_pause_seconds_sum[1m])

# GC 빈도
rate(jvm_gc_pause_seconds_count[1m])

# Heap 메모리 사용률
jvm_memory_used_bytes{area="heap"} /
jvm_memory_max_bytes{area="heap"} * 100
```

**알람 조건:**
- Warning: GC 일시 정지 > 100ms
- Critical: Heap 사용률 > 85%

---

### Panel 4: Redis Operations

**메트릭:**
```promql
# Redis 명령 실행 시간 (커스텀 메트릭)
redis_command_duration_seconds{command="KEYS"}

# Redis Connection Pool
redis_connections_active
```

**알람 조건:**
- Warning: KEYS 명령 > 100ms
- Critical: Connection Pool 고갈

---

### Panel 5: DB Connection Pool (HikariCP)

**메트릭:**
```promql
# 활성 연결 수
hikari_connections_active{pool="GritHikariPool"}

# 대기 중인 연결 요청
hikari_connections_pending{pool="GritHikariPool"}

# Connection 획득 대기 시간
hikari_connections_acquire_seconds
```

**알람 조건:**
- Warning: 활성 연결 > 8 (max 10)
- Critical: 대기 요청 > 5

---

## ⚠️ 현재 구성의 문제점

### 1. Redis KEYS 명령 사용 (성능 저하 위험)

**문제 코드:**
```java
// RedisMessageScheduler.java Line 54
Set<String> keys = redisTemplate.keys("monitoring:results:*"); // ← O(N) 블로킹
```

**문제점:**
- Redis 전체 키스페이스 스캔 (O(N))
- Single Thread 서버 블로킹
- 135개국 확장 시 성능 저하

**개선 방안:**
1. ✅ **Redis Pub/Sub** 사용 (이벤트 기반)
2. ✅ **Redis Streams** 사용 (메시지 큐)
3. ✅ **SCAN 명령** (비블로킹 반복자)

**예시 코드 (SCAN):**
```java
ScanOptions options = ScanOptions.scanOptions()
    .match("monitoring:results:*")
    .count(10)
    .build();

Cursor<String> cursor = redisTemplate.scan(options);
while (cursor.hasNext()) {
    String key = cursor.next();
    consumerService.consumeMessage(key);
}
```

---

### 2. 고정 10초 폴링 (비효율)

**문제:**
```java
@Scheduled(fixedDelay = 10000) // 10초마다 무조건 실행
```

**문제점:**
- 데이터 없어도 KEYS 스캔 실행
- CPU 낭비

**개선 방안:**
1. **Redis Pub/Sub** 이벤트 기반 처리
   ```java
   @RedisListener(topics = "monitoring:events")
   public void onMessage(String message) {
       consumerService.processMessage(message);
   }
   ```

2. **Exponential Backoff** (동적 폴링 간격)
   ```java
   private long delay = 10000; // 초기 10초

   if (keys.isEmpty()) {
       delay = Math.min(delay * 2, 60000); // 최대 60초
   } else {
       delay = 10000; // 데이터 있으면 초기화
   }
   ```

---

### 3. 커스텀 메트릭 부재

**현재 상황:**
- ObjectMapper 처리 시간 측정 안 됨
- Redis 명령별 성능 추적 안 됨

**개선 방안:**
```java
// RedisMessageConsumerService.java
@Timed(value = "redis.message.processing", description = "Redis 메시지 처리 시간")
public boolean consumeMessage(String key) {
    // ...
}

@Timed(value = "json.deserialization", description = "JSON 역직렬화 시간")
private AIRegulationMessageDTO[] parseMessage(String json) {
    return objectMapper.readValue(json, AIRegulationMessageDTO[].class);
}
```

---

## 🚀 다음 작업 제안

### Phase 1: Grafana Dashboard 구축 (즉시)

**작업:**
1. Prometheus 데이터 소스 연결
2. 5개 핵심 Panel 구성 (위 참고)
3. Alert Rule 설정 (Slack/Email 연동)

**예상 시간:** 2-3시간

---

### Phase 2: Redis KEYS 제거 (성능 개선)

**작업:**
1. KEYS → SCAN 명령 변경
2. 또는 Redis Pub/Sub 도입 검토
3. 부하 테스트 (Before/After 비교)

**예상 시간:** 4-6시간

---

### Phase 3: 커스텀 메트릭 추가

**작업:**
1. `@Timed` 어노테이션 추가
   - JSON 직렬화/역직렬화
   - Redis 명령별 실행 시간
   - JPA Entity 변환 시간

2. Prometheus Gauge/Counter 추가
   - 처리된 메시지 수
   - 실패한 메시지 수

**예상 시간:** 3-4시간

---

### Phase 4: Alert 설정

**Alert Rule 예시:**
```yaml
groups:
  - name: grit-backend
    interval: 30s
    rules:
      - alert: HighCPUUsage
        expr: process_cpu_usage > 0.8
        for: 5m
        annotations:
          summary: "JVM CPU 사용률 80% 초과"

      - alert: HighGCPause
        expr: rate(jvm_gc_pause_seconds_sum[1m]) > 0.1
        for: 2m
        annotations:
          summary: "GC 일시 정지 100ms 초과"

      - alert: RedisKeysBlocking
        expr: redis_command_duration_seconds{command="KEYS"} > 0.1
        for: 1m
        annotations:
          summary: "Redis KEYS 명령 100ms 초과 (SCAN으로 변경 필요)"
```

**예상 시간:** 2시간

---

## 📚 참고 자료

### Prometheus Query 예제

**CPU 사용률 추이 (1시간):**
```promql
avg_over_time(process_cpu_usage[1h])
```

**GC 빈도 비교 (Young vs Old):**
```promql
rate(jvm_gc_pause_seconds_count{action=~"end of minor GC"}[5m])
rate(jvm_gc_pause_seconds_count{action=~"end of major GC"}[5m])
```

**HikariCP Connection Pool 사용률:**
```promql
hikari_connections_active / hikari_connections_max * 100
```

---

## ✅ 체크리스트

### 현재 완료된 작업
- [x] Spring Boot Actuator 설정
- [x] Prometheus 메트릭 노출 (`/actuator/prometheus`)
- [x] Micrometer Registry 의존성 추가
- [x] HTTP 요청 히스토그램 활성화

### 미완료 작업
- [ ] Grafana Dashboard 구축
- [ ] Redis KEYS → SCAN 변경
- [ ] 커스텀 메트릭 추가 (`@Timed`)
- [ ] Alert Rule 설정
- [ ] Slack/Email 알람 연동
- [ ] 부하 테스트 (135개국 시뮬레이션)

---

## 🎯 우선순위

**긴급도:**
1. **High**: Redis KEYS 제거 (성능 저하 위험)
2. **Medium**: Grafana Dashboard 구축 (현재 모니터링 불가)
3. **Low**: 커스텀 메트릭 추가 (세밀한 분석)

**작업 순서 권장:**
1. Redis KEYS → SCAN 변경 (성능 개선)
2. Grafana Dashboard 구축 (가시성 확보)
3. Alert 설정 (장애 조기 감지)
4. 커스텀 메트릭 추가 (세부 분석)

---

**작성자**: 이정엽
**문서 종료**
**다음 리뷰 예정일**: 135개국 확장 전
