# Redis 키 명명 규칙 통일 - monitoring:* 표준화

**작성일**: 2025-11-18
**작성자**: 이정엽
**관련 이슈**: Redis 키 명명 규칙 일관성 확보 및 유지보수성 향상

---

## 1. 문제 상황 (Problem Statement)

### 문제 발견
- **시간**: 2025-11-18
- **현상**: AI Agent와 Backend가 서로 다른 Redis 키 prefix 사용
- **영향**: 명명 규칙 불일치로 인한 혼란 및 유지보수 어려움

### 근본 원인 분석

#### 1) 일관성 없는 명명 규칙 ❌

**AI Agent (외부 시스템)**:
```
monitoring:results:monitoring_20251117_055642
monitoring:results:monitoring_20251118_120000
```
- Prefix: `monitoring:`
- 도메인 기반 명명 (모니터링 시스템)

**Backend (내부 캐시)**:
```
grit:cache:latest:Australia
grit:cache:latest:Taiwan
grit:cache:dashboard
```
- Prefix: `grit:`
- 프로젝트명 기반 명명

---

#### 2) 하드코딩된 캐시 키 ❌

**DashboardService.java (수정 전)**:
```java
public DashboardDTO getDashboardStatistics() {
    String cacheKey = "grit:cache:dashboard";  // ← 하드코딩
    // ...
}
```

**문제점**:
- application.yaml에 설정 없음
- 코드에 직접 작성
- 변경 시 코드 수정 필요

---

#### 3) 미사용 설정 존재 ❌

**application.yaml (수정 전)**:
```yaml
app:
  redis:
    cache:
      latest-regulation-prefix: "grit:cache:latest:"
      dashboard-ttl-minutes: 10  # ← TTL만 있고 키는 없음
    regulation:
      prefix: "grit:regulation:"  # ← 코드에서 사용 안함
```

**문제점**:
- `regulation.prefix`는 설정만 있고 사용 안함
- `dashboard` 키는 하드코딩
- 설정 파일과 코드 불일치

---

### 핵심 문제 정의

> **"같은 Redis 인스턴스를 사용하는데 왜 두 가지 명명 규칙이 혼재하는가?"**

**분석**:
- AI Agent와 Backend가 서로 다른 시점/개발자에 의해 개발됨
- 명명 규칙에 대한 사전 협의 없음
- 기술적 이유 전혀 없음 (단순 실수)

---

## 2. 해결 전략 (Solution Strategy)

### 선택한 방향: **Option B - monitoring:* 통일**

#### 아키텍처
```
Redis (단일 인스턴스)
├─ monitoring:results:*          (AI Agent → Backend 큐)
│   └─ monitoring:results:monitoring_YYYYMMDD_HHMMSS
│
└─ monitoring:cache:*             (Backend 캐시)
    ├─ monitoring:cache:latest:*  (국가별 최신 규제)
    │   ├─ monitoring:cache:latest:Australia
    │   └─ monitoring:cache:latest:Taiwan
    │
    └─ monitoring:cache:dashboard (Dashboard 통계)
```

---

### 설계 원칙

#### 1) 도메인 기반 명명
```
monitoring:{type}:{identifier}
```
- `monitoring`: 도메인 (모니터링 시스템)
- `{type}`: 데이터 타입 (results, cache 등)
- `{identifier}`: 세부 식별자 (국가명, job_id 등)

---

#### 2) 계층적 구조
```
Level 1: monitoring        (도메인)
Level 2: results, cache    (타입)
Level 3: latest, dashboard (카테고리)
Level 4: {countryName}     (식별자)
```

**예시**:
```
monitoring:results:monitoring_20251118_120000
monitoring:cache:latest:Australia
monitoring:cache:dashboard
```

---

#### 3) 설정 파일 중앙화
```yaml
# application.yaml
app:
  redis:
    cache:
      latest-regulation-prefix: "monitoring:cache:latest:"
      dashboard-key: "monitoring:cache:dashboard"
```

**장점**:
- 모든 키를 설정 파일에서 관리
- 하드코딩 제거
- 변경 시 재컴파일 불필요

---

### 대안 비교

| 방안 | Prefix | 장점 | 단점 | 선택 |
|------|--------|------|------|------|
| A. grit:* 통일 | `grit:` | 프로젝트명 명확 | AI Agent 수정 필요 | ❌ |
| B. monitoring:* 통일 | `monitoring:` | AI Agent 수정 불필요, 도메인 명확 | 프로젝트명 안 들어감 | ✅ 선택 |
| C. 계층적 구조 | `grit:input:`, `grit:cache:` | 가장 명확 | 키 길이 증가, 양쪽 수정 | ❌ |
| D. 현상 유지 | 혼재 | 수정 불필요 | 일관성 없음 | ❌ |

**선택 이유**:
- AI Agent는 외부 시스템이라 수정 어려움
- Backend만 수정하면 통일 가능
- 도메인 기반 명명이 의미상 명확

---

## 3. 구현 내용 (Implementation Details)

### 3.1 application.yaml 수정

#### src/main/resources/application.yaml (Line 99-106)

**변경 전**:
```yaml
app:
  redis:
    queue:
      key-pattern: "monitoring:results:*"
      ttl-hours: 24
    cache:
      latest-regulation-prefix: "grit:cache:latest:"  # ← 불일치
      dashboard-ttl-minutes: 10                       # ← 키 없음
    regulation:
      prefix: "grit:regulation:"                      # ← 미사용
```

**변경 후**:
```yaml
app:
  redis:
    queue:
      key-pattern: "monitoring:results:*"             # ← 유지
      ttl-hours: 24
    cache:
      latest-regulation-prefix: "monitoring:cache:latest:"  # ← 통일
      dashboard-key: "monitoring:cache:dashboard"           # ← 추가
      dashboard-ttl-minutes: 10
```

**변경 사항**:
1. `latest-regulation-prefix`: `grit:cache:latest:` → `monitoring:cache:latest:`
2. `dashboard-key`: 신규 추가 (하드코딩 제거)
3. `regulation.prefix`: 삭제 (미사용)

---

### 3.2 DashboardService.java 수정

#### src/main/java/com/airegtracer/app/service/DashboardService.java

**변경 전** (Line 30-39):
```java
@Value("${app.redis.cache.dashboard-ttl-minutes:10}")
private long dashboardTtlMinutes;

public DashboardDTO getDashboardStatistics() {
    String cacheKey = "grit:cache:dashboard";  // ← 하드코딩
    // ...
}
```

**변경 후** (Line 30-42):
```java
@Value("${app.redis.cache.dashboard-key}")
private String dashboardCacheKey;

@Value("${app.redis.cache.dashboard-ttl-minutes:10}")
private long dashboardTtlMinutes;

public DashboardDTO getDashboardStatistics() {
    String cacheKey = dashboardCacheKey;  // ← 설정값 사용
    // ...
}
```

**변경 사항**:
1. `dashboardCacheKey` 필드 추가
2. `@Value` 어노테이션으로 설정값 주입
3. 하드코딩 제거

---

### 3.3 RedisMessageConsumerService.java (변경 없음)

#### 이미 설정값 사용 중 ✅

```java
@Value("${app.redis.cache.latest-regulation-prefix}")
private String cachePrefix;  // "monitoring:cache:latest:" (자동 적용)

private void cacheLatestRegulation(AIRegulationMessageDTO dto) {
    String cacheKey = cachePrefix + dto.getCountryName();
    // → "monitoring:cache:latest:Australia"
    redisTemplate.opsForValue().set(cacheKey, dto, cacheTtlHours, TimeUnit.HOURS);
}
```

**특징**:
- 이미 설정값 사용 중
- application.yaml만 수정하면 자동 반영
- 코드 수정 불필요

---

## 4. 테스트 결과 (Test Results)

### 4.1 빌드 테스트 ✅

```bash
./gradlew clean build -x test
```

**결과**:
```
BUILD SUCCESSFUL in 10s
6 actionable tasks: 6 executed
```

**경고**:
- Lombok @Builder 관련 경고 3개 (기능 영향 없음)
- 컴파일 에러 없음

---

### 4.2 설정값 주입 검증 ✅

#### application.yaml 파싱
```yaml
app.redis.cache.latest-regulation-prefix = "monitoring:cache:latest:"
app.redis.cache.dashboard-key = "monitoring:cache:dashboard"
```

#### Spring Boot @Value 주입
```java
@Value("${app.redis.cache.latest-regulation-prefix}")
private String cachePrefix;
// → "monitoring:cache:latest:" ✅

@Value("${app.redis.cache.dashboard-key}")
private String dashboardCacheKey;
// → "monitoring:cache:dashboard" ✅
```

---

### 4.3 Redis 키 생성 시뮬레이션

#### Case 1: 국가별 최신 규제 캐시
```java
// RedisMessageConsumerService
String cacheKey = cachePrefix + "Australia";
// → "monitoring:cache:latest:Australia" ✅
```

**Redis 명령**:
```redis
SET "monitoring:cache:latest:Australia" "{...JSON...}" EX 86400
```

---

#### Case 2: Dashboard 캐시
```java
// DashboardService
String cacheKey = dashboardCacheKey;
// → "monitoring:cache:dashboard" ✅
```

**Redis 명령**:
```redis
SET "monitoring:cache:dashboard" "{...JSON...}" EX 600
```

---

### 4.4 예상 Redis 상태 (런타임)

```redis
# KEYS monitoring:*
1) "monitoring:results:monitoring_20251118_120000"
2) "monitoring:cache:latest:Australia"
3) "monitoring:cache:latest:Taiwan"
4) "monitoring:cache:latest:Japan"
5) "monitoring:cache:dashboard"
```

**통일성 확인** ✅:
- 모든 키가 `monitoring:` prefix 사용
- 계층적 구조 명확
- AI Agent와 Backend 통일

---

## 5. 향후 개선사항 (Future Improvements)

### 5.1 Redis Key Pattern 문서화

#### Redis 키 명명 규칙 가이드 작성
```markdown
# Redis Key Naming Convention

## 1. 기본 원칙
- Domain: `monitoring`
- Format: `monitoring:{type}:{category}:{identifier}`

## 2. 타입 정의
- `results`: AI Agent → Backend 큐
- `cache`: Backend 캐시

## 3. 카테고리
- `latest`: 국가별 최신 규제
- `dashboard`: Dashboard 통계

## 4. 예시
monitoring:results:monitoring_20251118_120000
monitoring:cache:latest:Australia
monitoring:cache:dashboard
```

---

### 5.2 Redis Key TTL 최적화

#### 현재 TTL 설정
```yaml
queue:
  ttl-hours: 24            # AI Agent 큐: 24시간
cache:
  dashboard-ttl-minutes: 10  # Dashboard: 10분
```

**개선 방안**:
```yaml
cache:
  latest-regulation-ttl-hours: 24   # 국가별 최신 규제: 24시간
  dashboard-ttl-minutes: 10         # Dashboard: 10분
  diff-ttl-days: 30                 # Diff 캐시: 30일 (추가)
```

**장점**:
- 데이터별 TTL 세분화
- 메모리 사용 최적화
- 캐시 히트율 향상

---

### 5.3 Redis Namespace 분리

#### 환경별 Prefix 추가
```yaml
# application-dev.yaml
app:
  redis:
    namespace: "dev"
    cache:
      latest-regulation-prefix: "${app.redis.namespace}:monitoring:cache:latest:"
      dashboard-key: "${app.redis.namespace}:monitoring:cache:dashboard"
```

**결과**:
```
dev:monitoring:cache:latest:Australia     (개발 환경)
staging:monitoring:cache:latest:Australia (스테이징 환경)
monitoring:cache:latest:Australia         (운영 환경)
```

**장점**:
- 환경별 데이터 격리
- 같은 Redis 인스턴스 공유 가능
- 운영/개발 데이터 혼재 방지

---

### 5.4 Redis Key 모니터링

#### Actuator Endpoint 추가
```java
@RestController
@RequestMapping("/actuator/redis")
public class RedisMonitoringController {

    @GetMapping("/keys")
    public Map<String, Long> getKeyStatistics() {
        return Map.of(
            "monitoring:results:*", countKeys("monitoring:results:*"),
            "monitoring:cache:latest:*", countKeys("monitoring:cache:latest:*"),
            "monitoring:cache:dashboard", existsKey("monitoring:cache:dashboard") ? 1L : 0L
        );
    }
}
```

**제공 정보**:
- 키 개수 통계
- 메모리 사용량
- TTL 평균값
- 히트/미스 비율

---

### 5.5 Redis Key 자동 정리

#### Scheduled Job
```java
@Scheduled(cron = "0 0 3 * * *")  // 매일 새벽 3시
public void cleanupExpiredKeys() {
    // 1. TTL 만료된 키 조회
    Set<String> expiredKeys = redisTemplate.keys("monitoring:results:*")
        .stream()
        .filter(key -> redisTemplate.getExpire(key) < 0)
        .collect(Collectors.toSet());

    // 2. 만료된 키 삭제
    if (!expiredKeys.isEmpty()) {
        redisTemplate.delete(expiredKeys);
        log.info("Cleaned up {} expired Redis keys", expiredKeys.size());
    }
}
```

**장점**:
- 메모리 누수 방지
- 오래된 데이터 정리
- Redis 성능 유지

---

### 5.6 Redis Key 버전 관리

#### Versioning 추가
```yaml
app:
  redis:
    version: "v1"
    cache:
      latest-regulation-prefix: "monitoring:cache:${app.redis.version}:latest:"
      dashboard-key: "monitoring:cache:${app.redis.version}:dashboard"
```

**결과**:
```
monitoring:cache:v1:latest:Australia
monitoring:cache:v1:dashboard
```

**장점**:
- 스키마 변경 시 기존 데이터와 공존 가능
- Blue-Green 배포 지원
- 롤백 용이

---

## 6. 배운 점 (Lessons Learned)

### 6.1 명명 규칙의 중요성
- **사전 협의 필수**: 프로젝트 초기에 명명 규칙 확정
- **문서화**: Redis 키 패턴을 README에 명시
- **일관성 유지**: 새로운 키 추가 시 기존 패턴 따르기

### 6.2 하드코딩 제거
- **설정 파일 활용**: 모든 상수는 application.yaml에
- **환경 변수**: 민감 정보는 .env 파일로
- **@Value 주입**: Spring Boot의 설정 주입 기능 활용

### 6.3 외부 시스템 통합
- **AI Agent 의존성**: 외부 시스템 변경은 어려움
- **Backend 유연성**: 내부 시스템은 쉽게 변경 가능
- **통일 방향**: 변경 어려운 쪽에 맞추기

### 6.4 점진적 개선
- **단계별 접근**: 한 번에 모든 것 바꾸지 않기
- **하위 호환성**: 기존 데이터 고려
- **모니터링**: 변경 후 영향 확인

---

## 7. 관련 문서 (Related Documents)

- [DIFF_CHANGE_DETECTION.md](./DIFF_CHANGE_DETECTION.md) - Diff 변경 감지 구현
- [HIBERNATE_DETACHED_ENTITY_FIX.md](./HIBERNATE_DETACHED_ENTITY_FIX.md) - Hibernate 문제 해결
- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - Redis 통합 수정
- [LOGGING_MIGRATION.md](./LOGGING_MIGRATION.md) - 로깅 마이그레이션
- [CLAUDE.md](../CLAUDE.md) - 프로젝트 개요
- [application.yaml](../src/main/resources/application.yaml) - Redis 설정

---

## 8. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|--------|------|
| 2025-11-18 | wjddu | 초안 작성 - Redis 키 명명 규칙 monitoring:* 통일 |

---

## 9. 마이그레이션 가이드 (Migration Guide)

### 9.1 기존 데이터 마이그레이션 (필요 시)

#### Redis 키 변경 스크립트
```bash
#!/bin/bash
# migrate-redis-keys.sh

REDIS_HOST="localhost"
REDIS_PORT="6379"

# 1. 기존 grit:cache:latest:* 키 조회
OLD_KEYS=$(redis-cli -h $REDIS_HOST -p $REDIS_PORT KEYS "grit:cache:latest:*")

# 2. 각 키를 monitoring:cache:latest:*로 복사
for OLD_KEY in $OLD_KEYS; do
    NEW_KEY="${OLD_KEY//grit:cache:/monitoring:cache:}"

    # 데이터 복사
    redis-cli -h $REDIS_HOST -p $REDIS_PORT --raw DUMP "$OLD_KEY" | \
    redis-cli -h $REDIS_HOST -p $REDIS_PORT -x RESTORE "$NEW_KEY" 0

    # TTL 복사
    TTL=$(redis-cli -h $REDIS_HOST -p $REDIS_PORT TTL "$OLD_KEY")
    if [ $TTL -gt 0 ]; then
        redis-cli -h $REDIS_HOST -p $REDIS_PORT EXPIRE "$NEW_KEY" $TTL
    fi

    echo "Migrated: $OLD_KEY → $NEW_KEY"
done

# 3. grit:cache:dashboard 마이그레이션
redis-cli -h $REDIS_HOST -p $REDIS_PORT --raw DUMP "grit:cache:dashboard" | \
redis-cli -h $REDIS_HOST -p $REDIS_PORT -x RESTORE "monitoring:cache:dashboard" 0

echo "Migration completed!"
```

---

### 9.2 배포 순서

#### Blue-Green 배포 권장
```
1. 새 버전 배포 (monitoring:cache:* 사용)
2. 데이터 마이그레이션 실행
3. 기존 버전 종료
4. 구 키 삭제 (grit:cache:*)
```

---

### 9.3 롤백 계획

#### 만약 문제 발생 시
```yaml
# application.yaml (롤백)
app:
  redis:
    cache:
      latest-regulation-prefix: "grit:cache:latest:"
      dashboard-key: "grit:cache:dashboard"
```

**주의사항**:
- 롤백 시 기존 데이터 유지 확인
- 새로 생성된 `monitoring:cache:*` 키 정리 필요

---

**문서 종료**
