# Redis Stream Migration Summary - Spring Boot

**작성일**: 2025-12-10
**작성자**: Spring Boot Backend Team
**대상**: 내부 개발팀
**목적**: Redis Polling → Redis Stream 마이그레이션 완료 보고

---

## 📌 변경 요약

| 항목 | 기존 (Polling) | 변경 후 (Stream) |
|------|---------------|-----------------|
| **처리 방식** | 10초마다 `KEYS monitoring:*:*` 스캔 | 실시간 Stream Consumer |
| **지연 시간** | 최대 10초 | 즉시 (< 1초) |
| **Redis 부하** | 높음 (KEYS 스캔) | 낮음 (Stream만 읽기) |
| **메시지 보장** | ⚠️ 없음 (키 덮어쓰기 가능) | ✅ Consumer Group ACK |
| **멀티 인스턴스** | ❌ 중복 처리 가능 | ✅ Consumer Group 분산 |
| **장애 복구** | ❌ 메시지 손실 가능 | ✅ Pending Entries 재처리 |

---

## 🏗️ 아키텍처 변경

### Before (Polling)
```
FastAPI
  ↓ SET monitoring:Australia:tobacco
Redis
  ↓ (10초 후)
RedisMessageScheduler (KEYS monitoring:*:*)
  ↓
RedisRegulationConsumerService
  ↓
DB 저장
```

### After (Stream)
```
FastAPI
  ↓ XADD monitoring_result_stream
Redis Stream
  ↓ (즉시)
StreamMessageListenerContainer
  ↓
RedisStreamConsumerService (StreamListener)
  ↓
RedisRegulationConsumerService (재사용)
  ↓
DB 저장

[Fallback]
RedisMessageScheduler (10초 폴링) → 장애 시 백업
```

---

## 📂 변경된 파일 목록

### 1. **새로 생성된 파일**

#### `RedisStreamConsumerService.java` ⭐ NEW
- **위치**: `src/main/java/com/airegtracer/app/service/RedisStreamConsumerService.java`
- **역할**: Redis Stream 메시지 수신 및 처리
- **핵심 로직**:
  - `StreamListener<String, MapRecord>` 구현
  - FastAPI 옵션 A (key 참조) / 옵션 B (data 직접) 모두 지원
  - 기존 `RedisRegulationConsumerService.consumeAndSave()` 재사용

#### `REDIS_STREAM_MIGRATION_FASTAPI_SPEC.md` ⭐ NEW
- **위치**: `description_md/REDIS_STREAM_MIGRATION_FASTAPI_SPEC.md`
- **역할**: FastAPI 팀 전달용 스펙 문서
- **내용**:
  - Python 코드 예시 (옵션 A, B)
  - 테스트 체크리스트
  - 배포 시나리오
  - FAQ

---

### 2. **수정된 파일**

#### `application.yaml` ✏️ MODIFIED
```yaml
# 추가된 설정
app:
  redis:
    stream:
      name: "monitoring_result_stream"     # Stream 이름
      consumer-group: "grit-backend"       # Consumer Group
      consumer-name: "consumer-1"          # Consumer 이름
      batch-size: 10                       # 배치 크기
      poll-timeout-ms: 120000              # 폴링 타임아웃 (120초)
```

#### `RedisConfig.java` ✏️ MODIFIED
- **추가 내용**:
  - `StreamMessageListenerContainer` Bean 생성
  - Consumer Group 자동 생성
  - Stream Consumer 등록 및 시작
- **핵심 코드**:
  ```java
  @Bean
  public StreamMessageListenerContainer<String, ObjectRecord<String, String>>
      streamMessageListenerContainer(
          RedisConnectionFactory connectionFactory,
          RedisStreamConsumerService streamConsumerService) {

      // Consumer Group 생성
      redisTemplate.opsForStream().createGroup(streamName, consumerGroup);

      // Container 생성 및 Consumer 등록
      container.receive(
          Consumer.from(consumerGroup, consumerName),
          StreamOffset.create(streamName, ReadOffset.lastConsumed()),
          streamConsumerService
      );

      container.start();
      return container;
  }
  ```

#### `RedisMessageScheduler.java` ✏️ MODIFIED
- **변경 내용**:
  - 주석 업데이트: "PRIMARY: Stream, FALLBACK: Polling"
  - 로그 레벨 변경: `log.info()` → `log.debug()` (Fallback이므로)
  - 로그 메시지에 `[FALLBACK]` 태그 추가
- **역할 변경**: 실시간 처리 → 백업 처리

#### `REDIS_INTEGRATION_FIX.md` ✏️ MODIFIED
- **추가 내용**:
  - 키 패턴 변경 히스토리 추가 (2025-11-17 → 2025-12-10)
  - `monitoring:results:*` → `monitoring:*:*` 패턴 업데이트

---

### 3. **변경 없는 파일 (재사용)**

#### `RedisRegulationConsumerService.java` ✅ NO CHANGE
- **이유**: Stream 방식이 기존 로직을 완벽히 재사용
- **메서드**: `consumeAndSave(String key)` - Stream과 Polling 모두 사용

---

## 🔄 데이터 플로우 상세

### Stream Consumer 동작 방식

1. **FastAPI가 Stream에 발행**:
   ```python
   redis_client.xadd(
       "monitoring_result_stream",
       {
           "key": "monitoring:Australia:tobacco",
           "country": "Australia",
           "category": "tobacco"
       }
   )
   ```

2. **Spring Boot Consumer가 즉시 수신**:
   ```java
   // RedisStreamConsumerService.onMessage() 자동 호출
   Map<String, String> messageBody = {
       "key": "monitoring:Australia:tobacco",
       "country": "Australia",
       "category": "tobacco"
   }
   ```

3. **기존 로직 재사용하여 처리**:
   ```java
   String redisKey = messageBody.get("key");
   regulationConsumerService.consumeAndSave(redisKey);
   // → Redis GET monitoring:Australia:tobacco
   // → JSON 파싱 → DB 저장 → Redis DELETE
   ```

4. **ACK 자동 처리**:
   - 처리 성공 시: StreamMessageListenerContainer가 자동 ACK
   - 처리 실패 시: ACK 안 됨 → Pending Entries에 남음 → 재처리 가능

---

## 🧪 테스트 방법

### 1. Redis Stream 수동 테스트

```bash
# Redis CLI 접속
redis-cli -h localhost -p 6378 -a redispass123 -n 5

# Consumer Group 확인
XINFO GROUPS monitoring_result_stream

# Stream에 테스트 메시지 발행 (옵션 A - Key 참조)
XADD monitoring_result_stream * key monitoring:TestCountry:tobacco country TestCountry category tobacco

# Stream 길이 확인
XLEN monitoring_result_stream

# Pending Entries 확인 (처리 안 된 메시지)
XPENDING monitoring_result_stream grit-backend

# Consumer 정보 확인
XINFO CONSUMERS monitoring_result_stream grit-backend
```

### 2. Spring Boot 로그 확인

애플리케이션 시작 시 다음 로그가 보여야 합니다:

```
[main] INFO  c.a.a.c.RedisConfig - Created Redis Stream Consumer Group: stream=monitoring_result_stream, group=grit-backend
[main] INFO  c.a.a.c.RedisConfig - Registered Redis Stream Consumer: stream=monitoring_result_stream, group=grit-backend, consumer=consumer-1
[main] INFO  c.a.a.c.RedisConfig - Started Redis Stream Message Listener Container
```

메시지 수신 시:
```
[stream-consumer-1] INFO  c.a.a.s.RedisStreamConsumerService - Received Redis Stream message: ID=1702234567890-0, Body={key=monitoring:Australia:tobacco, country=Australia, category=tobacco}
[stream-consumer-1] INFO  c.a.a.s.RedisStreamConsumerService - Processing Redis key from Stream: monitoring:Australia:tobacco
[stream-consumer-1] INFO  c.a.a.s.RedisRegulationConsumerService - Processing Redis key: monitoring:Australia:tobacco
[stream-consumer-1] INFO  c.a.a.s.RedisStreamConsumerService - Successfully processed message from Stream: ID=1702234567890-0, key=monitoring:Australia:tobacco
```

### 3. Fallback 동작 확인

Stream이 동작 중이면 Polling은 거의 작동 안 함:
```
[scheduling-1] DEBUG c.a.a.s.RedisMessageScheduler - Polling Redis monitoring:* keys (Fallback mode)...
[scheduling-1] DEBUG c.a.a.s.RedisMessageScheduler - [FALLBACK] No monitoring keys to process in this polling cycle
```

---

## 🚀 배포 가이드

### 배포 전 체크리스트

- [ ] Redis 버전 확인 (≥ 5.0.0, Stream 지원 필요)
- [ ] FastAPI 팀과 배포 일정 조율
- [ ] `.env` 파일에 Redis 설정 확인
- [ ] `application.yaml`에 Stream 설정 추가 확인
- [ ] 빌드 테스트: `./gradlew clean build`
- [ ] Redis CLI로 Consumer Group 생성 가능 여부 확인

### 배포 시나리오 (FastAPI와 협업)

#### 옵션 1: 점진적 마이그레이션 (권장) ✅

1. **Day 1**: Spring Boot 배포
   - Stream Consumer 활성화
   - Polling Fallback 유지
   - 상태: Stream 대기 중, Polling 작동 중

2. **Day 2**: FastAPI 배포 (옵션 A - SET + XADD)
   - 기존 SET 유지
   - XADD 추가
   - 상태: Stream 처리 시작, Polling은 중복 처리 방지

3. **Day 7**: 모니터링 및 검증
   - Stream 처리 성공률 확인
   - Polling이 거의 작동 안 하는지 확인
   - Pending Entries 확인

4. **Day 14**: FastAPI 재배포 (옵션 B - XADD만)
   - SET 제거, XADD만 사용
   - 상태: Stream 완전 전환, Polling은 빈 상태

#### 옵션 2: 동시 배포 (빠르지만 리스크 있음)

1. **동시**: Spring Boot + FastAPI 동시 배포
   - FastAPI는 옵션 B (XADD만)
   - 상태: 즉시 Stream 전환

---

## 📊 모니터링 지표

### Prometheus Metrics (향후 추가 예정)

```java
// 추가 권장 메트릭
Counter streamMessagesProcessed = Counter.builder("grit.redis.stream.messages.processed")
    .description("Number of messages processed from Redis Stream")
    .tag("status", "success")
    .register(meterRegistry);

Timer streamProcessingTime = Timer.builder("grit.redis.stream.processing.time")
    .description("Time taken to process Stream messages")
    .register(meterRegistry);

Gauge streamPendingEntries = Gauge.builder("grit.redis.stream.pending.entries", () ->
    redisTemplate.opsForStream().pending(streamName, consumerGroup).getTotalPendingMessages()
).register(meterRegistry);
```

### Grafana 대시보드

- Stream 메시지 처리 성공률
- Stream vs Polling 처리 비율
- Pending Entries 수
- 평균 처리 시간

---

## 🔧 트러블슈팅

### 문제 1: Consumer Group 이미 존재 에러

**증상**:
```
BUSYGROUP Consumer Group name already exists
```

**해결**:
- 정상 동작입니다. 로그에 "Consumer Group already exists" 메시지 확인
- 기존 Consumer Group을 사용하므로 문제없음

---

### 문제 2: Stream 메시지가 수신되지 않음

**확인 사항**:
1. FastAPI가 실제로 XADD를 호출하고 있는지 확인
2. Redis Stream 이름이 일치하는지 확인 (`monitoring_result_stream`)
3. Consumer Group 상태 확인: `XINFO GROUPS monitoring_result_stream`
4. Spring Boot 로그에서 "Started Redis Stream Message Listener Container" 확인

---

### 문제 3: Pending Entries가 계속 증가

**원인**: 처리 중 예외 발생 → ACK 안 됨

**해결**:
1. Spring Boot 로그에서 예외 확인
2. 데이터 포맷 검증 (FastAPI 스펙 준수 여부)
3. Pending Entries 수동 ACK:
   ```bash
   XACK monitoring_result_stream grit-backend <message-id>
   ```

---

### 문제 4: 중복 처리 발생

**원인**: FastAPI 옵션 A (SET + XADD) 사용 시 Stream과 Polling 모두 처리

**해결**:
- 정상 동작입니다. RedisRegulationConsumerService가 중복 방지 로직 포함
- 처리 후 Redis 키를 DELETE하므로 Polling은 빈 키를 읽음
- FastAPI를 옵션 B (XADD만)로 전환하면 완전 해결

---

## 📝 호환성 보장

### 기존 코드 재사용

- `RedisRegulationConsumerService.consumeAndSave()` 메서드 재사용
- 데이터 파싱 로직 변경 없음
- DB 저장 로직 변경 없음
- Country/Category 조회 로직 변경 없음

### Fallback 메커니즘

- Stream 장애 시 자동으로 Polling으로 전환
- 두 방식 모두 동일한 `RedisRegulationConsumerService` 사용
- 데이터 손실 없음

---

## 🎯 다음 단계

### 단기 (1-2주)

- [ ] FastAPI 팀과 배포 일정 확정
- [ ] 스테이징 환경에서 통합 테스트
- [ ] Prometheus Metrics 추가
- [ ] Grafana 대시보드 구축

### 중기 (1개월)

- [ ] Pending Entries 자동 복구 로직 추가
- [ ] Consumer 인스턴스별 이름 자동 생성 (UUID)
- [ ] SCAN 명령어로 전환 (Polling Fallback 개선)

### 장기 (3개월)

- [ ] Redisson 분산 락 추가 (멀티 인스턴스 대비)
- [ ] Stream Trimming 정책 수립 (메모리 관리)
- [ ] Dead Letter Queue 추가 (재처리 실패 메시지)

---

## 📚 참고 문서

- [REDIS_STREAM_MIGRATION_FASTAPI_SPEC.md](./REDIS_STREAM_MIGRATION_FASTAPI_SPEC.md) - FastAPI 팀 전달용
- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - 기존 Polling 방식 문서
- [Spring Data Redis Streams](https://docs.spring.io/spring-data/redis/docs/current/reference/html/#redis.streams)
- [Redis Streams 공식 문서](https://redis.io/docs/data-types/streams/)

---

**문서 끝**
