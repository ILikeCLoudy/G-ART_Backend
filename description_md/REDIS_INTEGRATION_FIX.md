# Redis Integration Fix - AI Agent 통신 개선

**작성일**: 2025-11-17
**작성자**: 이정엽
**관련 이슈**: Redis Queue 데이터 소비 실패

---

## 1. 문제 상황 (Problem Statement)

### 문제 발견
- **시간**: 2025-11-17 05:23:28
- **현상**: AI Agent가 Redis에 규제 데이터를 전송했으나 Backend가 소비하지 못함
- **영향**: AI Agent → Backend 간 실시간 데이터 동기화 실패

### 근본 원인 분석

#### 1) Redis 키 패턴 불일치 ❌
```yaml
# Backend 설정 (기존)
app.redis.queue.key: "grit:ai:regulations"

# AI Agent 실제 사용 (2025-11-17)
key: "monitoring:results:monitoring_20251117_052328"

# AI Agent 최종 패턴 (2025-12-10)
key: "monitoring:{country}:{category}"
# 예: monitoring:Australia:tobacco, monitoring:Taiwan:tobacco
```
- Backend는 `grit:ai:regulations` 단일 키만 폴링
- AI Agent는 `monitoring:results:*` 패턴으로 타임스탬프별 키 생성 (2025-11-17)
- **최종**: `monitoring:{country}:{category}` 구조화된 패턴으로 개선 (2025-12-10)
- **결과**: Backend가 AI Agent 데이터를 찾지 못함

#### 2) Redis 데이터 구조 불일치 ❌
```java
// Backend 코드 (기존)
redisTemplate.opsForList().leftPop(queueKey);  // List 타입 기대

// AI Agent 코드 (실제)
self.client.set(key, value)  // String 타입 사용
```
- Backend는 LPOP으로 List에서 꺼내기 시도
- AI Agent는 SET으로 String 타입 저장
- **결과**: 데이터 타입 불일치로 읽기 실패

#### 3) Scheduler 로그 레벨 문제 ❌
```java
// RedisMessageScheduler.java:42
log.debug("Polling Redis queue for new messages...");

// logback-spring.xml
<root level="INFO">
```
- Scheduler 로그가 DEBUG 레벨
- 루트 로거는 INFO 레벨
- **결과**: Scheduler 실행 여부를 로그로 확인 불가

---

## 2. 해결 전략 (Solution Strategy)

### 선택한 방향: **방법 A - Backend를 AI Agent 규칙에 맞게 수정**

#### 선택 이유
1. **AI Agent 안정성**: 이미 운영 중인 AI Agent 코드 변경 최소화
2. **확장성**: 여러 Backend 서비스가 동일한 AI Agent 사용 가능
3. **유연성**: Backend가 AI Agent 키 패턴에 적응

#### 대안 비교
| 방법 | 장점 | 단점 | 선택 |
|------|------|------|------|
| A. Backend 수정 | AI Agent 안정성 유지 | Backend 수정 필요 | ✅ 선택 |
| B. AI Agent 수정 | Backend 규칙 유지 | AI Agent 재배포 필요 | ❌ |
| C. Bridge 서비스 | 양쪽 독립성 보장 | 추가 인프라 필요 | ❌ |

---

## 3. 구현 내용 (Implementation Details)

### 3.1 설정 파일 변경

#### application.yaml
```yaml
# 변경 전
app:
  redis:
    queue:
      key: "grit:ai:regulations"

# 변경 후 (2025-11-17)
app:
  redis:
    queue:
      key-pattern: "monitoring:results:*"  # 패턴 매칭 방식으로 변경

# 최종 (2025-12-10)
app:
  redis:
    queue:
      key-pattern: "monitoring:*:*"  # monitoring:{country}:{category} 패턴
```

**변경 사항**:
- `key` → `key-pattern`으로 프로퍼티명 변경
- 고정 키에서 와일드카드 패턴으로 변경
- **2025-12-10**: `monitoring:results:*` → `monitoring:*:*` 패턴으로 개선 (국가/카테고리 구조화)

---

### 3.2 RedisMessageConsumerService 개선

#### src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java

**주요 변경 사항**:

##### 1) 메서드 시그니처 변경
```java
// 변경 전
public boolean consumeMessage()

// 변경 후
public boolean consumeMessage(String key)
```
- Scheduler에서 스캔한 키를 인자로 받음

##### 2) Redis 데이터 읽기 방식 변경
```java
// 변경 전: List 타입 (LPOP)
Object message = redisTemplate.opsForList().leftPop(queueKey);

// 변경 후: String 타입 (GET)
String messageJson = (String) redisTemplate.opsForValue().get(key);
```

##### 3) JSON 파싱 로직 개선
```java
// AI Agent는 배열로 전송
AIRegulationMessageDTO[] dtoArray = objectMapper.readValue(
    messageJson,
    AIRegulationMessageDTO[].class
);

// 배열 내 각 메시지를 개별 처리
for (AIRegulationMessageDTO dto : dtoArray) {
    processMessageWithTransaction(dto);
    cacheLatestRegulation(dto);
}
```

##### 4) 처리 완료 후 자동 삭제
```java
// 모든 메시지 처리 성공 시 Redis 키 삭제
if (successCount == dtoArray.length) {
    redisTemplate.delete(key);
    log.info("Deleted processed Redis key: {} ({} messages)", key, successCount);
}
```

##### 5) 실패 처리 개선
```java
// 실패 시 재처리 키로 이동 (메시지 손실 방지)
String retryKey = key + ":retry";
redisTemplate.opsForValue().set(retryKey, messageJson, cacheTtlHours, TimeUnit.HOURS);
redisTemplate.delete(key);
```

---

### 3.3 RedisMessageScheduler 개선

#### src/main/java/com/airegtracer/app/scheduler/RedisMessageScheduler.java

**주요 변경 사항**:

##### 1) 패턴 매칭 스캔 추가
```java
@Value("${app.redis.queue.key-pattern}")
private String keyPattern;

private final RedisTemplate<String, Object> redisTemplate;
```

##### 2) 스케줄러 로직 전면 개편
```java
@Scheduled(fixedDelay = 10000)
public void pollRedisQueue() {
    log.info("Polling Redis keys matching pattern: {}", keyPattern);

    // 1. 패턴에 맞는 모든 키 조회
    Set<String> keys = redisTemplate.keys(keyPattern);

    if (keys == null || keys.isEmpty()) {
        log.debug("No Redis keys found matching pattern: {}", keyPattern);
        return;
    }

    log.info("Found {} Redis keys to process", keys.size());

    // 2. 각 키에 대해 메시지 소비
    int processedCount = 0;
    for (String key : keys) {
        // retry 키는 건너뛰기
        if (key.contains(":retry")) {
            log.debug("Skipping retry key: {}", key);
            continue;
        }

        if (consumerService.consumeMessage(key)) {
            processedCount++;
        }
    }

    if (processedCount > 0) {
        log.info("Successfully processed {} Redis keys", processedCount);
    }
}
```

##### 3) 로그 레벨 상향
```java
// 변경 전
log.debug("Polling Redis queue for new messages...");
log.debug("Redis message consumer health check - OK");

// 변경 후
log.info("Polling Redis keys matching pattern: {}", keyPattern);
log.info("Redis message consumer health check - OK");
```

---

## 4. 테스트 결과 (Test Results)

### 4.1 빌드 테스트 ✅
```bash
./gradlew clean build -x test
# BUILD SUCCESSFUL in 10s
```
- 컴파일 에러 없음
- 의존성 주입 정상

### 4.2 런타임 테스트 ⏸️ (보류)
```
원인: DB 연결 실패
상태: Redis 통합 코드는 완성, DB 재시작 후 테스트 예정
```

**예상 동작 흐름**:
1. ✅ Scheduler가 10초마다 `monitoring:*` 패턴 스캔
2. ✅ 매칭되는 키 발견 시 로그 출력: `Found N Redis keys to process`
3. ✅ 각 키에서 데이터 GET
4. ✅ JSON 배열 파싱 → DTO 변환
5. ✅ DB 저장 및 캐시 업데이트
6. ✅ 처리 완료 키 자동 삭제
7. ✅ 실패 시 `:retry` 키로 이동

### 4.3 로그 가시성 개선 ✅
**변경 전**:
```
(아무 로그도 안 보임 - DEBUG 레벨)
```

**변경 후 (예상)**:
```
2025-11-17 14:00:00.000 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Polling Redis keys matching pattern: monitoring:results:*
2025-11-17 14:00:00.050 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Found 1 Redis keys to process
2025-11-17 14:00:00.100 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Consumed message from Redis key: monitoring:results:monitoring_20251117_052328
2025-11-17 14:00:00.500 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Successfully processed message for country: Australia
2025-11-17 14:00:00.550 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Deleted processed Redis key: monitoring:results:monitoring_20251117_052328 (4 messages)
2025-11-17 14:00:00.600 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Successfully processed 1 Redis keys
```

---

## 5. 향후 개선사항 (Future Improvements)

### 5.1 성능 최적화

#### SCAN 명령어 도입 (프로덕션 필수) 🔴
```java
// 현재 (개발용)
Set<String> keys = redisTemplate.keys(keyPattern);  // ⚠️ O(N) - Redis 블로킹

// 개선 (운영용)
Set<String> keys = new HashSet<>();
ScanOptions scanOptions = ScanOptions.scanOptions()
    .match(keyPattern)
    .count(100)
    .build();

try (Cursor<byte[]> cursor = redisTemplate.getConnectionFactory()
        .getConnection()
        .scan(scanOptions)) {
    while (cursor.hasNext()) {
        keys.add(new String(cursor.next()));
    }
}
```

**변경 이유**:
- `KEYS *` 명령은 Redis 전체를 블로킹 (운영 환경에서 금지)
- `SCAN` 명령은 커서 기반으로 부분적으로 스캔 (안전)

---

### 5.2 동시성 제어

#### 분산 락 추가 (멀티 인스턴스 대비)
```java
@Scheduled(fixedDelay = 10000)
public void pollRedisQueue() {
    String lockKey = "grit:scheduler:lock";

    // Redisson 분산 락 사용
    RLock lock = redissonClient.getLock(lockKey);

    if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
        try {
            // 기존 폴링 로직
        } finally {
            lock.unlock();
        }
    } else {
        log.debug("Another scheduler instance is running, skipping...");
    }
}
```

**필요성**:
- 여러 Backend 인스턴스 실행 시 중복 처리 방지
- 현재는 단일 인스턴스만 가정

---

### 5.3 모니터링 강화

#### Custom Metrics 추가
```java
@Autowired
private MeterRegistry meterRegistry;

Counter processedKeysCounter = Counter.builder("grit.redis.keys.processed")
    .description("Number of Redis keys processed")
    .tag("status", "success")
    .register(meterRegistry);

Timer processingTimer = Timer.builder("grit.redis.processing.time")
    .description("Time taken to process Redis keys")
    .register(meterRegistry);
```

**Grafana 대시보드**:
- Redis 키 처리 성공/실패율
- 평균 처리 시간
- 재시도 큐 크기 모니터링

---

### 5.4 Retry 메커니즘 고도화

#### 지수 백오프 (Exponential Backoff) 추가
```java
// 현재: 단순 retry 큐 이동
String retryKey = key + ":retry";

// 개선: 재시도 횟수 추적
String retryKey = key + ":retry:" + retryCount;
long backoffSeconds = (long) Math.pow(2, retryCount) * 60;  // 1분, 2분, 4분, ...
redisTemplate.opsForValue().set(retryKey, messageJson, backoffSeconds, TimeUnit.SECONDS);
```

---

### 5.5 AI Agent 데이터 검증 강화

#### Schema Validation 추가
```java
// JSON Schema 검증 (org.everit.json:json-schema)
JSONObject schema = new JSONObject(new JSONTokener(
    getClass().getResourceAsStream("/schemas/ai-regulation-message.json")
));

Schema validationSchema = SchemaLoader.load(schema);
validationSchema.validate(new JSONObject(messageJson));  // ValidationException 발생 시 재시도 큐로
```

---

## 6. 배운 점 (Lessons Learned)

### 6.1 시스템 통합 시 우선 확인 사항
1. **데이터 구조 일치** - List vs String, JSON 배열 vs 단일 객체
2. **키 네이밍 규칙** - 고정 vs 동적 생성 패턴
3. **로그 레벨 설정** - 디버깅 가능성 확보

### 6.2 Redis 운영 모범 사례
- `KEYS` 명령은 개발 환경에서만 사용
- 프로덕션에서는 반드시 `SCAN` 사용
- TTL 설정으로 메모리 누수 방지

### 6.3 Scheduler 디버깅
- 로그가 안 보이면 먼저 로그 레벨 확인
- `@EnableScheduling` 누락 여부 확인
- DB 연결 실패 시 전체 애플리케이션 시작 실패

---

## 7. 관련 문서 (Related Documents)

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 개요 및 아키텍처
- [application.yaml](../src/main/resources/application.yaml) - Redis 설정
- [RedisMessageScheduler.java](../src/main/java/com/airegtracer/app/scheduler/RedisMessageScheduler.java)
- [RedisMessageConsumerService.java](../src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java)

---

## 8. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|-----|------|
| 2025-11-17 | 이정엽 | 초안 작성 - Redis 통합 문제 해결 |

---

**문서 종료**
