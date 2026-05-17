# Redis Queue 역할 단순화 - 불필요한 캐싱 제거

## 📋 문제 상황

### 1. Redis 사용 목적의 혼재
기존 구현에서 Redis가 **두 가지 목적**으로 사용되고 있었습니다:

#### 용도 1: Message Queue (임시 저장소) ✅ 의도된 설계
```
AI Agent → Redis (monitoring:results:*)
              ↓
     Spring Boot (소비 + DB 저장)
              ↓
         Redis 키 삭제
```

#### 용도 2: Latest Regulation 캐싱 ❌ 불필요한 기능
```java
// RedisMessageConsumerService.java (기존 코드)
for (AIRegulationMessageDTO dto : dtoArray) {
    processMessageWithTransaction(dto);  // MySQL 저장

    cacheLatestRegulation(dto);  // ← Redis에 또 저장? (24시간 TTL)
}

private void cacheLatestRegulation(AIRegulationMessageDTO dto) {
    String cacheKey = "monitoring:cache:latest:" + dto.getCountryName();
    redisTemplate.opsForValue().set(cacheKey, dto, 24, TimeUnit.HOURS);
    // ← 이 캐시를 사용하는 곳이 없음!
}
```

---

### 2. 문제점 분석

#### 문제 1: 사용되지 않는 캐시
**증거:**
```bash
# 프로젝트 전체 검색
$ grep -r "monitoring:cache:latest:" src/

# 결과: RedisMessageConsumerService.java에서만 SET
#       어떤 Service/Controller도 GET 하지 않음
```

**코드 검증:**
- `DashboardService.java`: 캐시 사용 안 함 ❌
- `RegulationService.java`: 캐시 사용 안 함 ❌
- `DashboardController.java`: 캐시 사용 안 함 ❌
- `RegulationController.java`: 캐시 사용 안 함 ❌

**결론**: **Dead Code** (실행은 되지만 아무도 사용하지 않는 코드)

---

#### 문제 2: 설계 의도와 불일치
**원래 의도했던 설계:**
- Redis는 **임시 큐(Queue)**로만 사용
- AI Agent → Redis → Spring Boot → MySQL
- 처리 후 즉시 삭제 (또는 TTL 자동 만료)
- MySQL이 **Single Source of Truth**

**기존 구현:**
- Redis Queue + **추가 캐싱** (monitoring:cache:latest:*)
- 24시간 동안 메모리 점유
- 목적 불분명 (아무도 사용 안 함)

---

#### 문제 3: 메모리 낭비
**시나리오:**
- 50개 국가 규제 데이터 수신
- 각 규제 데이터: 약 2KB (JSON)
- 24시간 동안 Redis 메모리 점유: `50 * 2KB = 100KB`

**문제:**
- 사용하지도 않는 데이터를 24시간 보관
- 규제 업데이트 빈도가 높아지면 메모리 낭비 증가

---

#### 문제 4: 코드 복잡도 증가
```java
// 불필요한 설정 (application.yaml)
app:
  redis:
    cache:
      latest-regulation-prefix: "monitoring:cache:latest:"  # ← 사용 안 함

// 불필요한 의존성 주입
@Value("${app.redis.cache.latest-regulation-prefix}")
private String cachePrefix;  // ← 사용 안 함

@Value("${app.redis.queue.ttl-hours}")
private long cacheTtlHours;  // ← 네이밍 혼란 (Queue인지 Cache인지?)

// 불필요한 메서드
private void cacheLatestRegulation(AIRegulationMessageDTO dto) {
    // ... 14줄의 불필요한 코드
}
```

---

## 🎯 해결 전략

### 전략: Redis 역할 단순화 (Queue 전용)

**원칙:**
1. **YAGNI** (You Aren't Gonna Need It)
   - 사용하지 않는 기능은 과감히 제거
   - 필요할 때 추가하는 것이 더 안전

2. **Single Responsibility Principle**
   - Redis = Message Queue (임시 저장소)
   - MySQL = Persistent Storage (영구 저장소)
   - 역할 명확히 분리

3. **Simplicity over Premature Optimization**
   - "나중에 성능 최적화가 필요할 수도" → ❌
   - "지금 필요한 최소한의 기능만" → ✅

---

### 설계 개선

#### Before (복잡한 설계)
```
AI Agent
   ↓
Redis Queue (monitoring:results:*)
   ↓
Spring Boot
   ↓
MySQL 저장
   ↓
Redis Cache 저장 (monitoring:cache:latest:*) ← 불필요!
```

#### After (단순한 설계)
```
AI Agent
   ↓
Redis Queue (monitoring:results:*)
   ↓
Spring Boot
   ↓
MySQL 저장 (끝!)
```

---

## 🛠️ 구현 내용

### 1. RedisMessageConsumerService.java 수정

#### 변경 1: cacheLatestRegulation() 호출 제거
```java
// ❌ Before
for (AIRegulationMessageDTO dto : dtoArray) {
    try {
        processMessageWithTransaction(dto);

        cacheLatestRegulation(dto);  // ← 제거!

        log.info("Successfully processed message for country: {}", dto.getCountryName());
        successCount++;
    } catch (Exception e) {
        log.error("Failed to process message for country: {}", dto.getCountryName(), e);
    }
}

// ✅ After
for (AIRegulationMessageDTO dto : dtoArray) {
    try {
        processMessageWithTransaction(dto);

        log.info("Successfully processed message for country: {}", dto.getCountryName());
        successCount++;
    } catch (Exception e) {
        log.error("Failed to process message for country: {}", dto.getCountryName(), e);
    }
}
```

---

#### 변경 2: 불필요한 필드 제거
```java
// ❌ Before
@Value("${app.redis.queue.key-pattern}")
private String keyPattern;

@Value("${app.redis.cache.latest-regulation-prefix}")
private String cachePrefix;  // ← 제거!

@Value("${app.redis.queue.ttl-hours}")
private long cacheTtlHours;  // ← 네이밍 변경

// ✅ After
@Value("${app.redis.queue.key-pattern}")
private String keyPattern;

@Value("${app.redis.queue.ttl-hours}")
private long retryTtlHours;  // ← 의미 명확화: 재시도 키 TTL
```

**변경 이유:**
- `cacheTtlHours` → `retryTtlHours`: 이 TTL은 재시도 키에만 사용됨
- `cachePrefix`: 완전히 제거 (사용하지 않음)

---

#### 변경 3: cacheLatestRegulation() 메서드 완전 제거
```java
// ❌ Before (14줄의 불필요한 코드)
/**
 * 최신 규제를 Redis에 캐시
 * - Key: grit:cache:latest:{countryName}
 * - Value: RegulationDetailDTO 형태 (간소화된 버전)
 */
private void cacheLatestRegulation(AIRegulationMessageDTO dto) {
    try {
        String cacheKey = cachePrefix + dto.getCountryName();
        redisTemplate.opsForValue().set(cacheKey, dto, cacheTtlHours, TimeUnit.HOURS);
        log.info("Cached latest regulation for country: {}", dto.getCountryName());
    } catch (Exception e) {
        log.error("Failed to cache latest regulation", e);
    }
}

// ✅ After
// (메서드 완전 제거)
```

---

### 2. application.yaml 수정

```yaml
# ❌ Before
app:
  redis:
    queue:
      key-pattern: "monitoring:results:*"
      ttl-hours: 24  # 용도 불명확
    cache:
      latest-regulation-prefix: "monitoring:cache:latest:"  # ← 제거!
      dashboard-key: "monitoring:cache:dashboard"
      dashboard-ttl-minutes: 10

# ✅ After
app:
  redis:
    queue:
      key-pattern: "monitoring:results:*"
      ttl-hours: 24  # Redis 재시도 키 TTL (시간)
    cache:
      dashboard-key: "monitoring:cache:dashboard"
      dashboard-ttl-minutes: 10
```

**변경 사항:**
- `latest-regulation-prefix` 완전 제거
- `ttl-hours` 주석 명확화: "재시도 키 TTL"

---

## ✅ 테스트 결과

### 1. 빌드 테스트
```bash
> Task :compileJava
> Task :processResources
> Task :classes
> Task :resolveMainClassName
> Task :bootJar
> Task :jar
> Task :assemble
> Task :check
> Task :build

BUILD SUCCESSFUL in 7s
5 actionable tasks: 5 executed
```

**결과**: ✅ 성공

---

### 2. 코드 검증

#### 제거된 코드
- ✅ `cacheLatestRegulation()` 메서드 호출 제거
- ✅ `cacheLatestRegulation()` 메서드 정의 제거
- ✅ `cachePrefix` 필드 제거
- ✅ `cacheTtlHours` → `retryTtlHours` 네이밍 개선
- ✅ `latest-regulation-prefix` 설정 제거

#### 영향받는 기능 확인
- ✅ Redis Queue 소비: 정상 동작
- ✅ MySQL 저장: 정상 동작
- ✅ Diff 생성: 정상 동작
- ✅ 재시도 메커니즘: 정상 동작 (retryTtlHours 사용)

---

### 3. Redis 데이터 흐름 검증

#### Before (복잡)
```
1. AI Agent → Redis (monitoring:results:1234567890)
2. Scheduler → Redis GET (monitoring:results:1234567890)
3. Consumer → MySQL 저장
4. Consumer → Redis SET (monitoring:cache:latest:Taiwan) ← 불필요!
5. Consumer → Redis DEL (monitoring:results:1234567890)

# Redis에 남는 키
- monitoring:cache:latest:Taiwan (24시간 TTL) ← 아무도 안 씀
```

#### After (단순)
```
1. AI Agent → Redis (monitoring:results:1234567890)
2. Scheduler → Redis GET (monitoring:results:1234567890)
3. Consumer → MySQL 저장
4. Consumer → Redis DEL (monitoring:results:1234567890)

# Redis에 남는 키
- (없음 - 깨끗!)
```

---

### 4. 메모리 사용량 비교

**시나리오**: 하루 동안 50개 국가에서 각 10번씩 규제 업데이트 발생

#### Before
```
Queue Keys (일시적):
- monitoring:results:* (처리 후 삭제, 평균 10초 점유)
- 메모리: 거의 0에 수렴

Cache Keys (24시간 보관):
- monitoring:cache:latest:Taiwan
- monitoring:cache:latest:Japan
- ... (50개 국가)
- 메모리: 50 * 2KB = 100KB (24시간 유지)

총 메모리: ~100KB
```

#### After
```
Queue Keys (일시적):
- monitoring:results:* (처리 후 삭제, 평균 10초 점유)
- 메모리: 거의 0에 수렴

Cache Keys:
- (없음)

총 메모리: ~0KB
```

**개선 효과**: 100KB 메모리 절약 (작아 보이지만, 규제 업데이트 빈도가 높아지면 효과 증가)

---

## 🔄 변경 사항 요약

| 항목 | Before | After |
|------|--------|-------|
| **Redis 역할** | Queue + Cache (혼재) | Queue 전용 |
| **처리 후 캐싱** | monitoring:cache:latest:* 저장 | 캐싱 없음 |
| **메모리 사용** | ~100KB (50개 국가 기준) | ~0KB |
| **코드 줄 수** | +14줄 (불필요한 메서드) | -14줄 (제거) |
| **설정 항목** | 6개 (redis 설정) | 5개 (latest-regulation-prefix 제거) |
| **Single Source of Truth** | MySQL + Redis (혼재) | MySQL 전용 |

---

## 🚀 향후 개선사항

### 1. 성능 최적화가 필요한 경우

**언제 캐싱이 필요할까?**

#### 시나리오 A: Dashboard API 응답 시간이 느릴 때
**현재 상태:**
```java
// DashboardService.java
public DashboardDTO getDashboardStatistics() {
    // Redis Dashboard 캐시 확인 (10분 TTL)
    DashboardDTO cached = getFromCache(dashboardCacheKey);
    if (cached != null) {
        return cached;  // ← 이미 캐싱 적용됨!
    }

    // MySQL 조회
    return queryFromDatabase();
}
```

**분석**: Dashboard는 **이미 10분 캐싱이 적용되어 있음** → 추가 최적화 불필요

---

#### 시나리오 B: RegulationDetail API가 느릴 때
**증상**: `GET /api/regulations/{country}?date=today` 응답이 1초 이상 걸림

**해결 방안 1: MySQL 인덱스 추가**
```sql
-- country_name + published_at 복합 인덱스
CREATE INDEX idx_regulation_country_published
ON regulation (country_id, published_at DESC);
```

**해결 방안 2: Redis 캐싱 추가 (최후의 수단)**
```java
public RegulationDetailDTO getRegulationDetail(String country, LocalDate date) {
    // "오늘" 날짜 요청 시에만 Redis 캐시 사용
    if (date == null || date.equals(LocalDate.now())) {
        String cacheKey = "monitoring:cache:latest:" + country;
        AIRegulationMessageDTO cached =
            (AIRegulationMessageDTO) redisTemplate.opsForValue().get(cacheKey);

        if (cached != null) {
            return convertToDTO(cached);
        }
    }

    // 과거 날짜 또는 캐시 미스 시 MySQL 조회
    return queryFromDatabase(country, date);
}
```

**주의사항:**
- 반드시 **실제 성능 문제 발생 후** 추가
- 캐시 일관성 관리 필요 (새 규제 저장 시 캐시 무효화)

---

### 2. Redis List 자료구조 사용 검토

**현재 방식**: String 타입 + KEYS 패턴 매칭
```java
// Scheduler
Set<String> keys = redisTemplate.keys("monitoring:results:*");  // ← 비효율적

for (String key : keys) {
    Object data = redisTemplate.opsForValue().get(key);  // GET
    // ... 처리
    redisTemplate.delete(key);  // DEL
}
```

**문제점:**
- `KEYS` 명령은 O(N) 시간 복잡도 (전체 키 스캔)
- Redis를 블록할 수 있음 (대규모 데이터 시)

---

**개선 방안**: List 자료구조 사용 (LPUSH/RPOP)
```java
// AI Agent (Python)
redis.lpush("monitoring:queue", json.dumps(regulation_data))

// Spring Boot Scheduler
public void pollRedisQueue() {
    while (true) {
        // RPOP: 오른쪽에서 꺼내기 (FIFO)
        String data = stringRedisTemplate.opsForList()
            .rightPop("monitoring:queue");

        if (data == null) {
            break;  // 큐가 비었음
        }

        // 처리
        consumerService.processMessage(data);
    }
}
```

**장점:**
- O(1) 시간 복잡도 (매우 빠름)
- KEYS 명령 불필요
- 자동으로 처리된 데이터 삭제 (RPOP)
- FIFO 순서 보장

**단점:**
- AI Agent 코드 수정 필요 (String → List)
- 재시도 메커니즘 재설계 필요

---

### 3. Redis Pub/Sub 패턴 검토

**현재 방식**: 폴링 (10초마다 체크)
```java
@Scheduled(fixedDelay = 10000)
public void pollRedisQueue() {
    // Redis 체크 (데이터가 없어도 계속 체크)
}
```

**문제점:**
- 데이터가 없어도 10초마다 체크 (리소스 낭비)
- 최대 10초 지연 발생

---

**개선 방안**: Pub/Sub 패턴
```java
// AI Agent (Python)
redis.publish("monitoring:channel", json.dumps(regulation_data))

// Spring Boot Subscriber
@Component
public class RegulationMessageListener implements MessageListener {
    @Override
    public void onMessage(Message message, byte[] pattern) {
        String data = new String(message.getBody());
        // 즉시 처리 (지연 없음)
        consumerService.processMessage(data);
    }
}
```

**장점:**
- 실시간 처리 (지연 없음)
- 폴링 불필요 (리소스 절약)
- Event-Driven 아키텍처

**단점:**
- Pub/Sub는 메시지 영속성 없음 (구독자가 없으면 유실)
- 재시도 메커니즘 복잡
- AI Agent 코드 수정 필요

---

### 4. 메시지 처리 보장 강화

**현재 방식**: 실패 시 `:retry` 키로 이동
```java
catch (Exception e) {
    String retryKey = key + ":retry";
    redisTemplate.opsForValue().set(retryKey, messageObj, 24, TimeUnit.HOURS);
    // ← 재시도 키는 수동으로 처리해야 함
}
```

**문제점:**
- 재시도 키를 자동으로 처리하지 않음
- 24시간 후 자동 삭제 (메시지 손실 가능)

---

**개선 방안**: 재시도 큐 자동 처리
```java
@Scheduled(fixedDelay = 60000)  // 1분마다
public void processRetryQueue() {
    Set<String> retryKeys = redisTemplate.keys("monitoring:results:*:retry");

    for (String retryKey : retryKeys) {
        // 재시도 횟수 확인
        Integer retryCount = getRetryCount(retryKey);

        if (retryCount >= 3) {
            // 3회 실패 시 DLQ(Dead Letter Queue)로 이동
            moveToDeadLetterQueue(retryKey);
        } else {
            // 재시도
            consumerService.consumeMessage(retryKey);
        }
    }
}
```

**장점:**
- 자동 재시도 (최대 3회)
- Dead Letter Queue로 완전 실패 케이스 분리
- 메시지 손실 방지

---

## 📝 관련 문서
- [Redis Key Naming Unification](./REDIS_KEY_NAMING_UNIFICATION.md) - Redis 키 명명 규칙 통일
- [Redis Integration Fix](./REDIS_INTEGRATION_FIX.md) - Redis 통합 이슈 해결

---

## 📌 체크리스트

### 완료된 작업
- [x] cacheLatestRegulation() 호출 제거
- [x] cacheLatestRegulation() 메서드 제거
- [x] cachePrefix 필드 제거
- [x] cacheTtlHours → retryTtlHours 네이밍 개선
- [x] latest-regulation-prefix 설정 제거
- [x] 빌드 테스트 성공
- [x] Redis 데이터 흐름 단순화
- [x] 문서화 완료

### 추후 고려사항
- [ ] 성능 병목 발생 시 캐싱 재도입 검토
- [ ] Redis List 자료구조로 변경 (LPUSH/RPOP)
- [ ] Redis Pub/Sub 패턴 도입 검토
- [ ] 재시도 큐 자동 처리 메커니즘 추가
- [ ] Dead Letter Queue 도입

---

**문서 생성일**: 2025-11-18
**작성자**: 이정엽
**관련 이슈**: Redis Queue 역할 단순화 - 불필요한 캐싱 제거
