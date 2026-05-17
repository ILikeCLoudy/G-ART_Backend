# Frontend-Backend 통합 가이드

## 📋 문서 개요
- **작업 기간:** 2025-11-14
- **작업 범위:** Vue3 Frontend (Grit-front-main) ↔ Spring Boot Backend 통합
- **주요 목적:** Frontend-Backend 호환성 확보 및 데이터 흐름 구축

---

## 🎯 프로젝트 아키텍처

### 전체 시스템 구조
```
┌─────────────────────────────────────────────────────────────┐
│                     Grit AI Regulation Tracker              │
└─────────────────────────────────────────────────────────────┘

[Python AI Agent] ─────┐
                       │
                       ↓
                  ┌─────────┐
                  │  Redis  │
                  └─────────┘
                       │
                       ├─ monitoring:jobs (List) ───────────────┐
                       │   - job_id: "monitoring_YYYYMMDD_HHMMSS"│
                       │                                          │
                       └─ monitoring:results:{job_id} (String) ──┤
                           - JSON 배열: [{...규제 데이터...}]   │
                                                                  │
                                                                  ↓
┌──────────────────────────────────────────────────────────────────┐
│                     Spring Boot Backend                          │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │  @Scheduled Polling (5초마다)                              │ │
│  │  MonitoringResultConsumerService                           │ │
│  │    ↓                                                        │ │
│  │  1. LPOP monitoring:jobs → job_id                          │ │
│  │  2. GET monitoring:results:{job_id} → JSON                 │ │
│  │  3. Parse JSON → RegulationEntity                          │ │
│  │  4. Save to MySQL                                          │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │  REST API Controllers                                      │ │
│  │    - DashboardController: /api/dashboard/statistics        │ │
│  │    - RegulationController: /api/regulations/{country}      │ │
│  └────────────────────────────────────────────────────────────┘ │
│                           │                                      │
│                           ↓                                      │
│                      ┌─────────┐                                │
│                      │  MySQL  │                                │
│                      └─────────┘                                │
└──────────────────────────────────────────────────────────────────┘
                           │
                           │ HTTP (CORS: localhost:5173)
                           ↓
┌──────────────────────────────────────────────────────────────────┐
│                     Vue3 Frontend (Vite)                         │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │  Dashboard.vue                                             │ │
│  │    - 통계 카드 (Countries, Critical Alerts, Changes)       │ │
│  │    - Recent Updates 테이블                                 │ │
│  │    - Leaflet 지도 (국가별 Risk Score)                      │ │
│  └────────────────────────────────────────────────────────────┘ │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │  CountryDetail.vue                                         │ │
│  │    - 규제 상세 정보 (Summary, Tax, Tariff, Diff)          │ │
│  │    - 날짜별 필터링                                         │ │
│  └────────────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────────────┘
```

---

## 📊 Q&A 기반 설계 결정사항

### Q1: FastAPI 서버를 별도로 분리할 것인가?
**답변:** ✅ **예, 분리**

**이유:**
- FastAPI는 Python AI 모델 실행 전용 (LangChain, OpenAI API 호출)
- Spring Boot는 비즈니스 로직 및 데이터 관리 전용
- 각 서버가 독립적으로 스케일링 가능

**구현:**
```yaml
# Frontend .env
VITE_API_BASE_URL=http://localhost:8085/api        # Spring Boot
VITE_FASTAPI_BASE_URL=http://localhost:8000/api    # FastAPI (Python)
```

**FastAPI 역할:**
- `/monitoring` - AI 모델 실행 및 결과 Redis 저장
- Redis에 데이터 적재 후 Spring Boot가 소비

**Spring Boot 역할:**
- Redis 데이터 polling 및 MySQL 저장
- Frontend API 제공

---

### Q2: Login API 구현 방법 (JWT vs Session)
**답변:** ⏸️ **보류 (현재 미구현)**

**이유:**
- 초기 MVP 단계에서는 인증 불필요
- Dashboard 및 Regulation 조회 기능 우선 개발
- 추후 JWT 기반 인증 추가 예정

**추천 방식 (향후):**
```java
// Spring Security + JWT
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        return http
            .csrf().disable()
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
```

---

### Q3: Dashboard Route 구조 (Dashboard 단독 vs Country 하위)
**답변:** ✅ **Dashboard 단독 Route**

**구현:**
```typescript
// Frontend Router
const routes = [
  {
    path: '/',
    redirect: '/dashboard'  // 기본 페이지
  },
  {
    path: '/dashboard',
    component: Dashboard   // 전체 국가 통계
  },
  {
    path: '/country/:id',
    component: CountryDetail  // 국가별 상세
  }
]
```

**API 구조:**
```
GET /api/dashboard/statistics           # Dashboard 통계
GET /api/regulations/{country}          # 국가별 상세
GET /api/regulations/{country}?date=... # 특정 날짜 규제
```

---

### Q4: DTO JSON 필드명 규칙 (camelCase vs snake_case)
**답변:** ✅ **snake_case (Frontend 기준)**

**이유:**
- Frontend (Vue3)가 snake_case 사용 중
- Backend에서 `@JsonProperty` 어노테이션으로 변환
- API 일관성 유지

**구현 예시:**
```java
// DashboardDTO.java
@Builder
public record DashboardDTO(
    @JsonProperty("total_countries")
    long totalCountries,

    @JsonProperty("high_risk_countries")
    long highRiskCountries,

    @JsonProperty("total_regulations")
    long totalRegulations,

    @JsonProperty("last_received_date")
    LocalDateTime lastReceivedDate,

    @JsonProperty("recent_updates")
    List<RecentUpdateItemDTO> recentUpdates
) {}
```

**JSON 응답:**
```json
{
  "total_countries": 12,
  "high_risk_countries": 3,
  "total_regulations": 45,
  "last_received_date": "2025-11-14T10:30:00",
  "recent_updates": [...]
}
```

---

### Q5: Regulation 상세 페이지 날짜 필터 구현
**답변:** ✅ **Query Parameter 방식**

**구현:**
```java
// RegulationController.java
@GetMapping("/{countryName}")
public ResponseEntity<RegulationDetailDTO> getRegulationDetail(
    @PathVariable String countryName,
    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
) {
    RegulationDetailDTO detail = regulationService.getRegulationDetail(countryName, date);
    return ResponseEntity.ok(detail);
}
```

**Frontend 호출:**
```typescript
// CountryDetail.vue
const loadRegulation = async (country: string, date?: string) => {
  const params = date ? { date } : {}
  const response = await api.get(`/regulations/${country}`, { params })
  return response.data
}

// 사용 예시
loadRegulation('Taiwan')                      // 오늘 날짜
loadRegulation('Taiwan', '2025-11-07')       // 특정 날짜
```

**날짜별 데이터 출처:**
- **date = null (오늘):** Redis 캐시 우선 → MySQL fallback
- **date = 과거:** MySQL에서 직접 조회

---

### Q6: Redis 데이터 구조 (Message Queue vs Pub/Sub)
**답변:** ✅ **List 기반 Message Queue**

**이유:**
- Job 순차 처리 보장 (FIFO)
- 처리 실패 시 재시도 가능
- Pub/Sub은 메시지 유실 가능성 (구독자 없을 때)

**Redis 구조:**
```redis
# 1. Python AI가 데이터 저장
SET "monitoring:results:monitoring_20251114_120000" '[{...JSON 배열...}]'
LPUSH "monitoring:jobs" "monitoring_20251114_120000"

# 2. Spring Boot가 소비
LPOP "monitoring:jobs"
# → "monitoring_20251114_120000"

GET "monitoring:results:monitoring_20251114_120000"
# → [{...JSON 배열...}]
```

**Java 구현:**
```java
@Service
public class MonitoringResultConsumerService {
    private final StringRedisTemplate stringRedisTemplate;

    @Scheduled(fixedDelay = 5000)  // 5초마다
    public void consumeMonitoringJobs() {
        // 1. Job ID 가져오기
        String jobId = stringRedisTemplate.opsForList().leftPop("monitoring:jobs");
        if (jobId == null) return;

        // 2. 결과 데이터 가져오기
        String resultsJson = stringRedisTemplate.opsForValue()
            .get("monitoring:results:" + jobId);

        // 3. JSON 파싱 및 DB 저장
        List<MonitoringResultDTO.RegulationResult> results =
            objectMapper.readValue(resultsJson, ...);

        results.forEach(this::processRegulation);
    }
}
```

---

### Q7: Dashboard 통계 기준 (24시간 vs 실시간)
**답변:** ✅ **24시간 기준 + Redis 캐싱**

**통계 항목:**
1. `total_countries`: 전체 국가 수
2. `high_risk_countries`: 최근 24시간 내 위험도 2+ 규제 보유 국가 수
3. `total_regulations`: 최근 24시간 내 생성된 규제 수
4. `last_received_date`: 가장 최근 Regulation의 created_at

**캐싱 전략:**
```java
@Service
public class DashboardService {
    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${app.redis.cache.dashboard-ttl-minutes:10}")
    private long dashboardTtlMinutes;

    public DashboardDTO getDashboardStatistics() {
        String cacheKey = "grit:cache:dashboard";

        // 1. Redis 캐시 조회
        DashboardDTO cached = (DashboardDTO) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) return cached;

        // 2. MySQL 조회
        DashboardDTO result = queryFromDatabase();

        // 3. Redis 캐싱 (10분 TTL)
        redisTemplate.opsForValue().set(cacheKey, result,
            dashboardTtlMinutes, TimeUnit.MINUTES);

        return result;
    }
}
```

**쿼리 최적화:**
```java
// RegulationRepository.java
@Query("""
    SELECT COUNT(DISTINCT r.country.id)
    FROM RegulationEntity r
    WHERE r.createdAt > :since AND r.impactLevel >= 2
""")
long countDistinctCountriesWithHighRiskSince(LocalDateTime since);
```

---

### Q8: Recent Updates 테이블 데이터 구조
**답변:** ✅ **국가별 최신 규제 1건씩**

**요구사항:**
- 각 국가당 가장 최근 규제 1건
- 표시 항목: Country, Date, Status (Impact Level 기반)

**Backend 구현:**
```java
// RegulationRepository.java
@Query("""
    SELECT r
    FROM RegulationEntity r
    WHERE r.createdAt = (
        SELECT MAX(r2.createdAt)
        FROM RegulationEntity r2
        WHERE r2.country = r.country
    )
    ORDER BY r.createdAt DESC
""")
List<RegulationEntity> findLatestRegulationPerCountry();
```

**DTO 변환:**
```java
// DashboardService.java
List<RecentUpdateItemDTO> recentUpdates = regulationRepository
    .findLatestRegulationPerCountry()
    .stream()
    .map(reg -> RecentUpdateItemDTO.builder()
        .country(reg.getCountry().getName())
        .date(reg.getPublishedAt())
        .impactLevel(reg.getImpactLevel())
        .build())
    .collect(Collectors.toList());
```

**Frontend 표시:**
```typescript
// Dashboard.vue - Status 매핑
const impactStatusMap: Record<number, Country['status']> = {
  0: 'active',   // 초록색
  1: 'pending',  // 주황색
  2: 'revised'   // 빨간색
}
```

---

### Q9: Regulation Detail 페이지 데이터 조합 전략
**답변:** ✅ **최신 + 선택 날짜 혼합 조회**

**Image #2 (Taiwan Detail Page) 분석:**
- **좌단 (Summary):** 항상 오늘 날짜 기준 (최신 정보)
- **중단 (Diff):** 선택 날짜 기준 규제의 변경사항
- **우단 (Tax, Tariff 등):** 선택 날짜 기준 규제 정보

**구현 로직:**
```java
// RegulationService.java
private RegulationDetailDTO getFromDatabase(String countryName, LocalDate targetDate) {
    // 1. 최신 규제 조회 (오늘 기준 - 좌단 데이터)
    RegulationEntity latestRegulation = regulationRepository
        .findLatestByCountryNameWithProducts(countryName, PageRequest.of(0, 1))
        .get(0);

    // 2. 선택 날짜 기준 규제 조회 (우단 + 좌상단 데이터)
    RegulationEntity targetRegulation = regulationRepository
        .findByCountryNameAndDateWithProducts(countryName, targetDate.atStartOfDay(), PageRequest.of(0, 1))
        .get(0);

    // 3. 선택 날짜 기준 규제의 Diff 조회 (중단 데이터)
    DiffEntity latestDiff = diffRepository.findLatestByRegulationId(targetRegulation.getId());

    // 4. DTO 조합
    return RegulationDetailDTO.builder()
        .impactLevel(targetRegulation.getImpactLevel())  // 선택 날짜
        .summary(latestRegulation.getSummary())          // 최신
        .publishedAt(latestRegulation.getPublishedAt())  // 최신
        .oldValue(latestDiff != null ? latestDiff.getOldValue() : null)
        .newValue(latestDiff != null ? latestDiff.getNewValue() : null)
        .tax(targetRegulation.getTax())                  // 선택 날짜
        .tariff(targetRegulation.getTariff())            // 선택 날짜
        .productNames(targetRegulation.getProducts()     // 선택 날짜
            .stream().map(ProductEntity::getProductName).toList())
        .url(targetRegulation.getUrl())                  // 선택 날짜
        .build();
}
```

---

### Q10: CORS 설정 범위
**답변:** ✅ **개발/운영 환경 모두 포함**

```java
// CorsConfig.java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
            .allowedOrigins(
                // Local development
                "http://localhost:3000", "http://127.0.0.1:3000",    // React/Next.js
                "http://localhost:5173", "http://127.0.0.1:5173",    // Vite (Frontend)
                "http://localhost:3000",                             // Grafana (추후)
                // Production
                "https://grit.skala25a.project.skala-ai.com",
                "http://grit.skala25a.project.skala-ai.com"
            )
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
            .allowedHeaders("*")
            .exposedHeaders("Authorization", "Location", "Content-Disposition")
            .allowCredentials(true)
            .maxAge(3600);
    }
}
```

---

### Q11: Redis 직렬화 방식 (Jackson vs String)
**답변:** ✅ **용도별 분리**

**2가지 RedisTemplate 사용:**

```java
// RedisConfig.java
@Configuration
public class RedisConfig {

    // 1. JSON 직렬화 (Dashboard 캐시용)
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        Jackson2JsonRedisSerializer<Object> serializer =
            new Jackson2JsonRedisSerializer<>(objectMapper, Object.class);

        template.setValueSerializer(serializer);
        return template;
    }

    // 2. String 직렬화 (Python 연동용)
    // Spring Boot가 자동 생성하는 StringRedisTemplate 사용
    // - Python이 저장한 plain string/JSON 문자열 읽기
}
```

**사용 구분:**
```java
// DashboardService.java - JSON 직렬화 필요
private final RedisTemplate<String, Object> redisTemplate;

redisTemplate.opsForValue().set("grit:cache:dashboard", dashboardDTO);
// Redis에 JSON으로 저장됨

// MonitoringResultConsumerService.java - String 전용
private final StringRedisTemplate stringRedisTemplate;

String jobId = stringRedisTemplate.opsForList().leftPop("monitoring:jobs");
String json = stringRedisTemplate.opsForValue().get("monitoring:results:" + jobId);
// Python이 저장한 plain string을 그대로 읽기
```

---

### Q12: Repository SQL Injection 방어
**답변:** ✅ **Named Parameters + Type Safety**

```java
// RegulationRepository.java
public interface RegulationRepository extends JpaRepository<RegulationEntity, Long> {

    // ✅ 안전: @Param으로 Named Parameter 사용
    @Query("""
        SELECT r FROM RegulationEntity r
        JOIN FETCH r.country c
        LEFT JOIN FETCH r.products
        WHERE c.name = :countryName
        AND r.createdAt >= :targetDateTime
        ORDER BY r.createdAt DESC
    """)
    List<RegulationEntity> findByCountryNameAndDateWithProducts(
        @Param("countryName") String countryName,
        @Param("targetDateTime") LocalDateTime targetDateTime,
        Pageable pageable
    );

    // ❌ 위험: String Concatenation
    // "WHERE c.name = '" + countryName + "'"  // SQL Injection 가능!
}
```

**Controller 입력 검증:**
```java
// RegulationController.java
@GetMapping("/{countryName}")
public ResponseEntity<RegulationDetailDTO> getRegulationDetail(
    @PathVariable String countryName,  // Path Variable은 자동 인코딩
    @RequestParam(required = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date  // Type Safety
) {
    // date는 LocalDate로 파싱되므로 SQL Injection 불가능
    RegulationDetailDTO detail = regulationService.getRegulationDetail(countryName, date);
    return ResponseEntity.ok(detail);
}
```

---

### Q13: OpenAPI/Swagger 문서화
**답변:** ✅ **SpringDoc OpenAPI 3.0**

```gradle
// build.gradle
dependencies {
    implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.7.0'
}
```

```java
// OpenApiConfig.java
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Grit API Documentation")
                .version("1.0")
                .description("Global Regulation Monitoring AI System"));
    }
}
```

```java
// DashboardController.java
@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "대시보드 통계 API")
public class DashboardController {

    @GetMapping("/statistics")
    @Operation(summary = "대시보드 통계 조회",
               description = "최근 24시간 기준 통계 데이터 반환")
    @ApiResponse(responseCode = "200", description = "성공")
    public ResponseEntity<DashboardDTO> getDashboardStatistics() {
        // ...
    }
}
```

**접속 URL:**
- Swagger UI: `http://localhost:8085/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8085/v3/api-docs`

---

### Q14: Monitoring Job ID 형식 검증
**답변:** ✅ **정규식 기반 검증 + 길이 체크**

```java
// MonitoringResultConsumerService.java
private boolean isValidJobId(String jobId) {
    if (jobId == null || jobId.trim().isEmpty()) {
        return false;
    }

    // 1. 접두사 검증
    if (!jobId.startsWith("monitoring_")) {
        log.debug("job_id does not start with 'monitoring_': {}", jobId);
        return false;
    }

    // 2. 길이 검증: monitoring_20251112_005933 (26자)
    if (jobId.length() != 26) {
        log.debug("job_id length mismatch. Expected: 26, Actual: {}", jobId.length());
        return false;
    }

    // 3. 형식 검증: monitoring_YYYYMMDD_HHMMSS
    String[] parts = jobId.split("_");
    if (parts.length != 3) {
        return false;
    }

    String datePart = parts[1];  // 20251112
    String timePart = parts[2];  // 005933

    // 4. 숫자 검증
    if (!datePart.matches("\\d{8}") || !timePart.matches("\\d{6}")) {
        log.debug("job_id date/time parts are not numeric");
        return false;
    }

    return true;
}
```

**유효한 예시:**
```
✅ monitoring_20251114_120000
✅ monitoring_20251201_235959
❌ monitoring_invalid_format
❌ [{"country_name":"Australia",...}]  # JSON 전체 넣으면 안됨!
❌ monitoring:results:monitoring_20251114_120000  # Key 이름 넣으면 안됨!
```

---

## 🔧 주요 구현 파일

### Backend (Spring Boot)

#### DTOs (모든 필드에 `@JsonProperty` 추가)
```
src/main/java/com/airegtracer/app/dto/
├── DashboardDTO.java                # Dashboard 통계
├── RecentUpdateItemDTO.java         # 최근 업데이트 항목
├── RegulationDetailDTO.java         # 규제 상세 정보
├── MonitoringResultDTO.java         # AI 모델 결과
├── CountryDto.java                  # 국가 정보
└── ProductDto.java                  # 제품 정보
```

**예시 - DashboardDTO.java:**
```java
@Builder
public record DashboardDTO(
    @JsonProperty("total_countries")
    long totalCountries,

    @JsonProperty("high_risk_countries")
    long highRiskCountries,

    @JsonProperty("total_regulations")
    long totalRegulations,

    @JsonProperty("last_received_date")
    LocalDateTime lastReceivedDate,

    @JsonProperty("recent_updates")
    List<RecentUpdateItemDTO> recentUpdates
) {}
```

#### Controllers
```
src/main/java/com/airegtracer/app/controller/
├── DashboardController.java         # GET /api/dashboard/statistics
└── RegulationController.java        # GET /api/regulations/{country}?date=...
```

#### Services
```
src/main/java/com/airegtracer/app/service/
├── DashboardService.java                    # Dashboard 통계 로직 (Redis 캐싱)
├── RegulationService.java                   # 규제 상세 조회 로직 (Redis/MySQL)
└── MonitoringResultConsumerService.java     # Redis → MySQL 데이터 처리
```

#### Configuration
```
src/main/java/com/airegtracer/app/config/
├── RedisConfig.java                 # RedisTemplate + StringRedisTemplate
├── CorsConfig.java                  # CORS 설정
└── OpenApiConfig.java               # Swagger UI 설정
```

#### Repositories
```
src/main/java/com/airegtracer/app/repository/
├── RegulationRepository.java        # 규제 데이터 조회
├── CountryRepository.java           # 국가 데이터 조회
├── ProductRepository.java           # 제품 데이터 조회
└── DiffRepository.java              # 규제 변경사항 조회
```

---

### Frontend (Vue3 + Vite)

#### Views
```
Grit-front-main/src/views/
├── Dashboard.vue                    # Dashboard 페이지 (통계 + 지도 + Recent Updates)
└── CountryDetail.vue                # 국가별 상세 페이지 (규제 정보 + 날짜 필터)
```

#### API Configuration
```
Grit-front-main/src/
├── axios.ts                         # Spring Boot API 클라이언트
├── axiosFast.ts                     # FastAPI 클라이언트
└── .env                             # 환경 변수
```

**axios.ts:**
```typescript
import axios from 'axios'

const apiRootRaw = import.meta.env.VITE_API_BASE_URL ?? ''
const apiRoot = apiRootRaw.replace(/\/$/, '')
const baseURL = apiRoot || '/api'

const api = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
})

export default api
```

**.env (로컬 개발):**
```bash
VITE_USE_MOCK=false
VITE_API_BASE_URL=http://localhost:8085/api        # Spring Boot
VITE_FASTAPI_BASE_URL=http://localhost:8000/api    # FastAPI
```

**.env (운영):**
```bash
VITE_USE_MOCK=false
VITE_API_BASE_URL=https://grit.skala25a.project.skala-ai.com/api
VITE_FASTAPI_BASE_URL=https://grit.skala25a.project.skala-ai.com/fastapi/
```

---

## 🐛 문제 해결 이력

### 문제 1: Redis JSON Deserialization Error
**증상:**
```
org.springframework.data.redis.serializer.SerializationException:
Could not read JSON: Unrecognized token 'monitoring'
```

**원인:**
- `RedisTemplate<String, Object>`가 Jackson 직렬화 사용
- Python이 저장한 plain string `"monitoring_20251114_120000"`을 JSON으로 파싱 시도

**해결:**
```java
// MonitoringResultConsumerService.java
- private final RedisTemplate<String, String> redisTemplate;
+ private final StringRedisTemplate stringRedisTemplate;  // String 전용

- String jobId = redisTemplate.opsForList().leftPop(MONITORING_JOBS_KEY);
+ String jobId = stringRedisTemplate.opsForList().leftPop(MONITORING_JOBS_KEY);
```

---

### 문제 2: Bean Definition Override Error
**증상:**
```
The bean 'stringRedisTemplate' could not be registered.
A bean with that name has already been defined
```

**원인:**
- Spring Boot가 `StringRedisTemplate`을 자동 생성 (`RedisAutoConfiguration`)
- `RedisConfig.java`에서 중복 Bean 정의

**해결:**
```java
// RedisConfig.java
- @Bean
- public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory factory) {
-     // ...
- }

+ /**
+  * StringRedisTemplate는 Spring Boot RedisAutoConfiguration이 자동 생성
+  * - 별도로 Bean을 생성하지 않아도 됨
+  * - 용도: monitoring:jobs (job_id 문자열 저장)
+  */
```

---

### 문제 3: Invalid job_id Format Errors
**증상:**
```
Invalid job_id format: [{"country_name":"Australia",...}]
Invalid job_id format: monitoring:results:monitoring_20251114_120000
Invalid job_id format: SET
```

**원인:**
- Redis에 잘못된 데이터 삽입
  - JSON 전체를 `monitoring:jobs`에 LPUSH
  - Key 이름을 LPUSH
  - Redis 명령어를 LPUSH

**해결:**
```bash
# ❌ 잘못된 방법
LPUSH "monitoring:jobs" '[{"country_name":"Australia",...}]'  # JSON 전체 X
LPUSH "monitoring:jobs" "monitoring:results:monitoring_20251114_120000"  # Key 이름 X
LPUSH "monitoring:jobs" "SET"  # 명령어 X

# ✅ 올바른 방법
# 1단계: 결과 데이터를 별도 키에 저장
SET "monitoring:results:monitoring_20251114_120000" '[{...JSON 배열...}]'

# 2단계: job_id만 큐에 추가
LPUSH "monitoring:jobs" "monitoring_20251114_120000"
```

---

### 문제 4: Frontend Dashboard 데이터 미표시
**증상:**
- Dashboard에 실제 API 데이터 대신 fallback 값 표시 (12, 3, 2)

**원인:**
```bash
# Frontend .env
VITE_API_BASE_URL=https://grit.skala25a.project.skala-ai.com/api  # Production
# 로컬 Spring Boot는 http://localhost:8085/api
```
- Frontend가 Production 서버 호출 시도 → 실패 → catch 블록의 fallback 데이터 표시

**해결:**
```bash
# Grit-front-main/.env (로컬 개발용)
VITE_API_BASE_URL=http://localhost:8085/api
```

**검증:**
```bash
# 1. Backend API 테스트
curl http://localhost:8085/api/dashboard/statistics
# → 200 OK, JSON 응답 확인

# 2. Frontend 재시작
cd Grit-front-main
npm run dev

# 3. Browser Console 확인
# [Dashboard] Statistics loaded: {total_countries: 1, ...}
```

---

## 📋 체크리스트

### Backend 설정
- [x] Redis 연결 설정 (host, port, password)
- [x] MySQL 연결 설정 (datasource)
- [x] CORS 설정 (localhost:5173 허용)
- [x] DTO `@JsonProperty` 추가 (snake_case)
- [x] RedisTemplate 2개 설정 (JSON + String)
- [x] Scheduled Task 설정 (MonitoringResultConsumerService)
- [x] Repository Named Parameters 사용 (SQL Injection 방어)
- [x] OpenAPI/Swagger 문서화

### Frontend 설정
- [x] `.env` 파일 환경별 분리
- [x] axios.ts baseURL 설정
- [x] Dashboard.vue API 연동 (`loadDashboardStatistics()`)
- [x] CountryDetail.vue 날짜 필터 구현
- [x] snake_case 필드명 사용

### Redis 데이터 구조
- [x] `monitoring:jobs` (List) - job_id만 저장
- [x] `monitoring:results:{job_id}` (String) - JSON 배열 저장
- [x] job_id 형식 검증 (`monitoring_YYYYMMDD_HHMMSS`)

### API Endpoints
- [x] `GET /api/dashboard/statistics` - Dashboard 통계
- [x] `GET /api/regulations/{country}` - 국가별 규제 상세
- [x] `GET /api/regulations/{country}?date=YYYY-MM-DD` - 날짜별 규제

---

## 🚀 다음 단계

### 1단계: 로컬 환경 검증
```bash
# 1. Spring Boot 실행
./gradlew bootRun

# 2. Frontend 실행
cd Grit-front-main
npm run dev

# 3. Dashboard 접속
# http://localhost:5173/dashboard

# 4. API 문서 확인
# http://localhost:8085/swagger-ui/index.html
```

### 2단계: Python AI Agent 연동 테스트
```bash
# Redis에 테스트 데이터 삽입
redis-cli
> SET "monitoring:results:monitoring_20251114_120000" '[{"country_name":"Australia","product_name":"Electronic Cigarette","product_type":"Vape","tax":"10%","tariff":"5%","impact_level":1,"summary":"New regulation on e-cigarettes","strategy":"Monitor compliance","url":"https://example.com","published_at":"2023-10-01","effective_at":"2024-01-01"}]'

> LPUSH "monitoring:jobs" "monitoring_20251114_120000"

# Spring Boot 로그 확인
# Processing job_id: monitoring_20251114_120000
# Saved regulation: country=Australia, product=Electronic Cigarette, impactLevel=1
```

### 3단계: 운영 배포
```bash
# Frontend .env 변경
VITE_API_BASE_URL=https://grit.skala25a.project.skala-ai.com/api

# Build
npm run build

# Deploy to server
```

---

## 📚 참고 자료

### 프로젝트 문서
- [CLAUDE.md](CLAUDE.md) - 프로젝트 전체 가이드
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Frontend 데이터 미표시 문제 해결

### 기술 스택 문서
- [Spring Boot CORS](https://docs.spring.io/spring-boot/docs/current/reference/html/web.html#web.cors)
- [Spring Data Redis](https://docs.spring.io/spring-data/redis/docs/current/reference/html/)
- [SpringDoc OpenAPI](https://springdoc.org/)
- [Vite Environment Variables](https://vitejs.dev/guide/env-and-mode.html)
- [Vue 3 Composition API](https://vuejs.org/guide/extras/composition-api-faq.html)

---

## ✍️ 작성 정보
- **작성자:** 이정엽
- **작성일:** 2025-11-14
- **문서 버전:** 1.0
- **검토 상태:** 초안

**Note:** 이 문서는 Frontend-Backend 통합 과정에서 내린 모든 설계 결정과 구현 방법을 기록한 것입니다. 새로운 팀원 온보딩이나 유사 프로젝트 진행 시 참고용으로 사용하시기 바랍니다.
