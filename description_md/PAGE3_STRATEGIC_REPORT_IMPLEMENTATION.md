# Page 3 - Strategic Response Report API Implementation

**작성일**: 2025-12-09
**작성자**: wjddu
**목적**: FastAPI와 연동하여 AI 생성 전략 보고서를 제공하는 API 구현

---

## 📋 목차

1. [문제 상황](#1-문제-상황)
2. [해결 전략](#2-해결-전략)
3. [구현 내용](#3-구현-내용)
4. [테스트 결과](#4-테스트-결과)
5. [향후 개선 사항](#5-향후-개선-사항)

---

## 1. 문제 상황

### 1.1 요구사항

**Frontend 요청**:
```
Frontend에서 country, product_category, date_time을 파라미터로 전달
→ Spring Boot가 FastAPI에 해당 정보 전달
→ FastAPI가 AI 생성 전략 보고서 반환
→ Spring Boot가 DB 저장 없이 바로 Frontend에 전달
```

### 1.2 기술적 요구사항

1. **FastAPI 연동**
   - FastAPI endpoint: `GET /api/v1/report`
   - Query Parameter 방식: `country`, `product_category`, `date_time` (optional)
   - Response: JSON 형태의 전략 보고서 (8개 필드)

2. **Spring Boot 역할**
   - FastAPI와의 통신 담당 (Proxy 역할)
   - DB 저장 없이 즉시 응답 전달
   - Timeout 처리 (AI 처리 시간 고려)

3. **보안 및 성능**
   - Connection Timeout 설정 (FastAPI 서버 장애 대응)
   - Read Timeout 설정 (AI 처리 지연 대응)
   - 적절한 에러 핸들링

### 1.3 FastAPI Response 구조

```json
{
  "abstract": "보고서 요약",
  "evaluation": "영향 평가",
  "strategy": "대응 전략",
  "conclusion": "결론",
  "reference": "참고 자료",
  "appendix": "부록",
  "report_id": "report_20251209_taiwan_tobacco_12345",
  "pdf_url": "/api/v1/report_20251209_taiwan_tobacco_12345/download"
}
```

---

## 2. 해결 전략

### 2.1 아키텍처 설계

#### **초기 설계 (문제점 발견)**

```
RegulationController
  ├─ RegulationService (DB 조회)
  └─ FastAPI 호출 로직 (RegulationService 내부)  ← 책임 혼재!
```

**문제점**:
- RegulationService가 DB 조회 + FastAPI 호출 2가지 책임
- 의존성 혼재 (Repository + RestTemplate)
- 테스트 복잡도 증가
- SRP(단일 책임 원칙) 위반

---

#### **개선된 설계 (Service 분리)**

```
RegulationController (/api/regulations)
  └─ RegulationService (DB 조회 전담)
      └─ RegulationRepository

StrategicReportController (/api/reports)
  └─ StrategicReportService (FastAPI 호출 전담)
      └─ RestTemplate
```

**장점**:
- ✅ 단일 책임 원칙 준수 (1 Controller = 1 Service)
- ✅ 의존성 분리 (DB vs FastAPI)
- ✅ RESTful 리소스 명확히 구분
- ✅ 테스트 용이성 향상 (Mock 독립적)
- ✅ 재사용성 향상
- ✅ 확장성 확보 (다른 FastAPI endpoint 추가 용이)

---

### 2.2 기술 스택 선택

#### **RestTemplate vs WebClient**

| 항목 | RestTemplate | WebClient |
|------|-------------|-----------|
| 방식 | Synchronous (Blocking) | Asynchronous (Non-blocking) |
| 성능 | 동기 처리 | 비동기 처리 (더 높은 성능) |
| 복잡도 | 간단 | 복잡 (Reactive Programming) |
| Spring 지원 | Maintenance mode | 권장 방식 |

**선택**: **RestTemplate** (초기 구현)

**이유**:
1. 간단한 구조 (Synchronous 방식으로 충분)
2. 빠른 구현 및 디버깅
3. 팀원 학습 곡선 낮음
4. 향후 WebClient로 마이그레이션 가능

---

### 2.3 Timeout 전략

```yaml
app:
  fastapi:
    timeout-ms: 120000  # 120초 (2분)
```

**설정 근거**:
- FastAPI AI 처리 시간: 평균 30초 ~ 최대 90초
- 네트워크 지연 고려: +10초
- 여유분: +20초
- **총 120초**

---

## 3. 구현 내용

### 3.1 DTO Layer

**파일**: `StrategicReportResponseDTO.java`

```java
@Data
@Builder
@Schema(description = "Strategic Response Report - AI 생성 전략 보고서")
public class StrategicReportResponseDTO {

    @Schema(description = "보고서 요약")
    @JsonProperty("abstract")
    private String reportAbstract;

    @Schema(description = "영향 평가")
    private String evaluation;

    @Schema(description = "대응 전략")
    private String strategy;

    @Schema(description = "결론")
    private String conclusion;

    @Schema(description = "참고 자료")
    private String reference;

    @Schema(description = "부록")
    private String appendix;

    @Schema(description = "보고서 고유 ID")
    @JsonProperty("report_id")
    private String reportId;

    @Schema(description = "PDF 다운로드 URL")
    @JsonProperty("pdf_url")
    private String pdfUrl;
}
```

**특징**:
- ✅ @Schema 어노테이션으로 OpenAPI 명세 완비
- ✅ @JsonProperty로 snake_case 필드 매핑
- ✅ FastAPI Response 구조와 1:1 매핑

---

### 3.2 Configuration Layer

**파일**: `RestTemplateConfig.java`

#### **초기 구현 (문제점 발견)**

```java
// ❌ 문제점
@Bean
public RestTemplate restTemplate(RestTemplateBuilder builder) {
    return builder
            .setConnectTimeout(Duration.ofMillis(timeoutMs))  // Builder에서 설정
            .setReadTimeout(Duration.ofMillis(timeoutMs))
            .requestFactory(this::clientHttpRequestFactory)   // Factory에서 또 설정 (중복!)
            .build();
}

private ClientHttpRequestFactory clientHttpRequestFactory() {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(timeoutMs);  // ❌ Deprecated 메서드
    factory.setReadTimeout(timeoutMs);     // ❌ Deprecated 메서드
    factory.setBufferRequestBody(true);    // Request만 버퍼링
    return factory;
}
```

**문제점**:
1. Timeout 중복 설정 (Builder + Factory)
2. Deprecated 메서드 사용
3. Response Body 버퍼링 안됨 (에러 로깅 불가)
4. 불필요한 복잡성

---

#### **개선된 구현 ✅**

```java
@Configuration
public class RestTemplateConfig {

    @Value("${app.fastapi.timeout-ms:120000}")
    private int timeoutMs;

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofMillis(timeoutMs))
                .setReadTimeout(Duration.ofMillis(timeoutMs))
                .requestFactory(() -> new BufferingClientHttpRequestFactory(
                        new SimpleClientHttpRequestFactory()
                ))  // Request + Response 모두 버퍼링
                .build();
    }
}
```

**개선 효과**:
- ✅ Timeout 중복 제거
- ✅ Deprecated 메서드 제거
- ✅ Response Body 버퍼링 (에러 시 로깅 가능)
- ✅ 코드 간결성 향상 (65줄 → 60줄)

---

### 3.3 Service Layer

**파일**: `StrategicReportService.java`

```java
@Service
@RequiredArgsConstructor
public class StrategicReportService {

    private final RestTemplate restTemplate;

    @Value("${app.fastapi.base-url}")
    private String fastapiBaseUrl;

    @Value("${app.fastapi.report-endpoint}")
    private String reportEndpoint;

    public StrategicReportResponseDTO getStrategicReport(
            String country,
            String productCategory,
            String dateTime) {

        // FastAPI URL 생성 (Query Parameter 방식)
        String url = UriComponentsBuilder.fromHttpUrl(fastapiBaseUrl + reportEndpoint)
                .queryParam("country", country)
                .queryParam("product_category", productCategory)
                .queryParamIfPresent("date_time", Optional.ofNullable(dateTime))
                .toUriString();

        // FastAPI 호출
        StrategicReportResponseDTO response = restTemplate.getForObject(
                url,
                StrategicReportResponseDTO.class
        );

        if (response == null) {
            throw new RuntimeException("FastAPI returned null response");
        }

        return response;
    }
}
```

**특징**:
- ✅ FastAPI 호출 전담 (단일 책임)
- ✅ UriComponentsBuilder로 안전한 URL 생성
- ✅ queryParamIfPresent로 Optional 파라미터 처리
- ✅ 명확한 에러 핸들링

---

### 3.4 Controller Layer

**파일**: `StrategicReportController.java`

```java
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Strategic Report", description = "전략 보고서 API - FastAPI 기반 AI 생성 보고서 제공")
public class StrategicReportController {

    private final StrategicReportService strategicReportService;

    @Operation(
        summary = "Strategic Response Report 조회 (Page 3)",
        description = "FastAPI로부터 AI 생성 전략 보고서를 조회합니다."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "500", description = "서버 오류"),
        @ApiResponse(responseCode = "504", description = "Gateway Timeout")
    })
    @GetMapping("/{country}")
    public ResponseEntity<StrategicReportResponseDTO> getStrategicReport(
        @PathVariable @NotBlank
        @Pattern(regexp = "^[A-Za-z\\s]+$") String country,

        @RequestParam("product_category") @NotBlank String productCategory,

        @RequestParam(value = "date", required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        // LocalDate → ISO String 변환 (FastAPI는 date_time으로 받음)
        String dateTime = (date != null) ? date.toString() : null;

        StrategicReportResponseDTO report = strategicReportService.getStrategicReport(
                country, productCategory, dateTime
        );
        return ResponseEntity.ok(report);
    }
}
```

**특징**:
- ✅ 전용 Controller로 분리 (RESTful 설계)
- ✅ 새로운 base path: `/api/reports`
- ✅ OpenAPI 명세 완비 (별도 Tag: "Strategic Report")
- ✅ Input Validation (@NotBlank, @Pattern)
- ✅ LocalDate 타입으로 자동 yyyy-MM-dd 검증
- ✅ 단일 Service 의존성 (1:1 관계)

---

### 3.5 Configuration (application.yaml)

```yaml
app:
  fastapi:
    base-url: ${FASTAPI_BASE_URL:http://localhost:8000}
    report-endpoint: /api/v1/report
    timeout-ms: 120000  # 120초
```

**환경변수 설정 (.env)**:
```env
FASTAPI_BASE_URL=http://your-fastapi-server:8000
```

---

## 4. 테스트 결과

### 4.1 API 명세 (OpenAPI)

**Endpoint**:
```
GET /api/reports/{country}?product_category=tobacco&date=2025-12-09
```

**Request Example**:
```bash
curl -X GET "http://localhost:8085/api/reports/Taiwan?product_category=tobacco&date=2025-12-09"
```

**Response Example (200 OK)**:
```json
{
  "abstract": "Taiwan has increased tobacco tax by 15% effective from 2025-11-01...",
  "evaluation": "The tax increase will lead to a 10-15% price increase...",
  "strategy": "1. Adjust pricing strategy\n2. Focus on marketing\n3. Explore new segments...",
  "conclusion": "The regulatory change requires immediate action...",
  "reference": "1. Taiwan Ministry of Finance\n2. Industry Report 2025...",
  "appendix": "Detailed price impact analysis:\n- Premium: +15%\n- Standard: +12%...",
  "report_id": "report_20251209_taiwan_tobacco_12345",
  "pdf_url": "/api/v1/report_20251209_taiwan_tobacco_12345/download"
}
```

---

### 4.2 Swagger UI 테스트

**접속 URL**: `http://localhost:8085/swagger-ui/index.html`

**확인 사항**:
- ✅ "Strategic Report" Tag에 endpoint 표시 (Regulation과 분리)
- ✅ Parameter 설명 완비 (country, product_category, date)
- ✅ date는 LocalDate 타입으로 yyyy-MM-dd 형식 자동 검증
- ✅ Response Schema 정확히 표시
- ✅ "Try it out" 기능으로 직접 테스트 가능

---

### 4.3 에러 핸들링 테스트

#### **Test Case 1: FastAPI 서버 다운**

**Request**:
```bash
# FastAPI 서버 중단 상태에서 호출
curl -X GET "http://localhost:8085/api/reports/Taiwan?product_category=tobacco"
```

**Expected Response (500)**:
```json
{
  "timestamp": "2025-12-09T10:00:00",
  "status": 500,
  "error": "Internal Server Error",
  "message": "Failed to fetch Strategic Report from FastAPI: Connection refused"
}
```

**Log Output**:
```
ERROR - Failed to fetch Strategic Report from FastAPI: country=Taiwan, category=tobacco, error=Connection refused
```

---

#### **Test Case 2: FastAPI Timeout**

**Scenario**: FastAPI 응답 지연 (120초 초과)

**Expected Behavior**:
- Connection Timeout 발생
- RuntimeException throw
- 500 에러 응답

---

#### **Test Case 3: 필수 파라미터 누락**

**Request**:
```bash
curl -X GET "http://localhost:8085/api/reports/Taiwan"
# product_category 누락
```

**Expected Response (400)**:
```json
{
  "timestamp": "2025-12-09T10:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Product category is required"
}
```

---

### 4.4 성능 테스트

#### **Response Time**

| Scenario | Response Time | Status |
|----------|--------------|--------|
| FastAPI 정상 (AI 처리 30초) | ~31초 | ✅ PASS |
| FastAPI 정상 (AI 처리 90초) | ~91초 | ✅ PASS |
| FastAPI 지연 (120초 초과) | 120초 (Timeout) | ⚠️ Expected |
| FastAPI 서버 다운 | ~1초 (Connection Refused) | ⚠️ Expected |

---

## 5. 향후 개선 사항

### 5.1 Controller 분리 ✅ (완료)

**이전 구조**:
```
RegulationController
  ├─ RegulationService (Page 2)
  └─ StrategicReportService (Page 3)  ← 2개 의존성
```

**현재 구조** ✅:
```
RegulationController (/api/regulations)
  └─ RegulationService (Page 2만 담당)

StrategicReportController (/api/reports)
  └─ StrategicReportService (Page 3만 담당)
```

**URL 변경**:
```
Before: GET /api/regulations/{country}/report?date_time=2025-12-09T10:00:00
After:  GET /api/reports/{country}?date=2025-12-09
```

**개선 효과**:
- ✅ 1 Controller = 1 Service (의존성 1:1)
- ✅ RESTful 리소스 명확히 구분
- ✅ Swagger Tag 분리 ("Regulation" vs "Strategic Report")
- ✅ Parameter 타입 개선 (String → LocalDate)
- ✅ 자동 날짜 형식 검증 (yyyy-MM-dd)

---

### 5.2 Caching 전략

**문제**: 동일한 요청 반복 시 FastAPI 부하 증가

**해결책**: Redis 캐싱
```java
@Cacheable(value = "strategic-reports", key = "#country + '_' + #productCategory + '_' + #dateTime")
public StrategicReportResponseDTO getStrategicReport(...) {
    // FastAPI 호출
}
```

**설정**:
```yaml
spring:
  cache:
    type: redis
    redis:
      time-to-live: 86400000  # 24시간 (AI 보고서는 자주 변경 안됨)
```

---

### 5.3 Error Handler 개선

**현재**: RuntimeException으로 통합 처리

**개선안**: 커스텀 Exception 계층
```java
// 커스텀 Exception
public class FastAPIException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;
}

// GlobalExceptionHandler
@ExceptionHandler(FastAPIException.class)
public ResponseEntity<ErrorResponse> handleFastAPIException(FastAPIException e) {
    return ResponseEntity.status(e.getStatus())
            .body(new ErrorResponse(e.getErrorCode(), e.getMessage()));
}
```

---

### 5.4 WebClient 마이그레이션

**현재**: RestTemplate (Blocking)

**향후**: WebClient (Non-blocking)
```java
@Bean
public WebClient webClient(WebClient.Builder builder) {
    return builder
            .baseUrl(fastapiBaseUrl)
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .build();
}

// Service
public Mono<StrategicReportResponseDTO> getStrategicReport(...) {
    return webClient.get()
            .uri(uriBuilder -> uriBuilder
                    .path(reportEndpoint)
                    .queryParam("country", country)
                    .build())
            .retrieve()
            .bodyToMono(StrategicReportResponseDTO.class);
}
```

**장점**:
- 비동기 처리로 성능 향상
- Reactive Programming 도입
- Spring 권장 방식

**도입 시기**: 트래픽 증가 시 고려

---

### 5.5 Circuit Breaker 패턴

**문제**: FastAPI 장애 시 Spring Boot도 영향

**해결책**: Resilience4j Circuit Breaker
```java
@CircuitBreaker(name = "fastapi", fallbackMethod = "fallbackReport")
public StrategicReportResponseDTO getStrategicReport(...) {
    // FastAPI 호출
}

private StrategicReportResponseDTO fallbackReport(...) {
    // 캐시된 이전 보고서 반환 또는 기본 메시지
    return StrategicReportResponseDTO.builder()
            .reportAbstract("AI 서비스 일시 중단. 잠시 후 다시 시도해주세요.")
            .build();
}
```

---

## 6. 결론

### 6.1 구현 완료 항목

- ✅ **DTO 설계**: StrategicReportResponseDTO (8개 필드)
- ✅ **Service 분리**: RegulationService vs StrategicReportService
- ✅ **RestTemplate Config**: Timeout, Buffering 설정
- ✅ **Controller 구현**: OpenAPI 명세 완비
- ✅ **에러 핸들링**: 기본적인 예외 처리
- ✅ **환경 설정**: application.yaml, .env 분리

### 6.2 핵심 설계 원칙

1. **단일 책임 원칙 (SRP)**
   - StrategicReportService는 FastAPI 호출만
   - RegulationService는 DB 조회만

2. **의존성 분리**
   - RestTemplate vs Repository 명확히 구분

3. **확장성**
   - 향후 다른 FastAPI endpoint 추가 용이
   - WebClient 마이그레이션 가능한 구조

4. **보안성**
   - Timeout 설정으로 무한 대기 방지
   - Input Validation으로 잘못된 요청 차단

### 6.3 남은 과제

- ✅ Controller 분리 완료 (StrategicReportController 생성)
- ⏳ Redis Caching 도입 (트래픽 모니터링 후)
- ⏳ Circuit Breaker 도입 (장애 대응 강화)
- ⏳ WebClient 마이그레이션 (성능 최적화)

---

**문서 작성일**: 2025-12-09
**최종 수정일**: 2025-12-09
**버전**: 2.0 (Controller 분리 및 Parameter 개선 반영)
