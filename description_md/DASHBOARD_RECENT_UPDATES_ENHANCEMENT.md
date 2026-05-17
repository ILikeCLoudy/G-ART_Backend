# Dashboard Recent Updates 기능 개선

## 📋 문제 상황

### 1. 제품 정보 누락
기존 Dashboard의 Recent Updates 테이블에서는 다음 3가지 정보만 제공했습니다:
- `country`: 국가명
- `date`: 규제 발생 일시
- `impact_level`: 영향도 (0/1/2)

**문제점**: 사용자가 어떤 제품에 대한 규제인지 한눈에 파악할 수 없었습니다.

### 2. 국가별 단일 조회 방식의 한계
기존에는 각 국가별로 가장 최근 규제 1개씩만 조회하는 방식이었습니다.

**문제점**:
- 한 국가에서 여러 규제가 동시에 발생한 경우 나머지는 누락
- 전체 규제 동향을 파악하기 어려움
- 특정 국가에 규제가 없으면 빈 슬롯 발생

**기존 쿼리**:
```java
// 각 국가별 최신 규제 1개씩
regulationRepository.findLatestRegulationPerCountry()
```

---

## 🎯 해결 전략

### 1. 제품 정보 추가
`RecentUpdateItemDTO`에 다음 필드를 추가하여 제품 정보를 노출:
- `productName`: 제품명 (예: "IQOS")
- `productType`: 제품 타입 (예: "tobacco", "e-cigarette")

### 2. 전체 규제 기준 Top 30 조회로 변경
국가별 1개씩 조회하는 방식 대신, 전체 규제를 `publishedAt` 기준 최신순으로 정렬하여 상위 30개를 조회하는 방식으로 변경.

**장점**:
- 최근 발생한 모든 규제를 시간순으로 파악 가능
- 규제 활동이 활발한 국가를 자연스럽게 우선 노출
- 빈 슬롯 없이 항상 30개 데이터 보장

---

## 🛠️ 구현 내용

### 1. RecentUpdateItemDTO 필드 추가

**파일**: `src/main/java/com/airegtracer/app/dto/RecentUpdateItemDTO.java`

**변경 내용**:
```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "최근 규제 업데이트 항목 - Recent Regulatory Updates 테이블의 각 행 데이터")
public class RecentUpdateItemDTO {

    @Schema(description = "국가명", example = "Australia")
    private String country;

    @Schema(description = "해당 국가의 가장 최근 규제 발생 일시", example = "2025-11-02T00:00:00")
    private LocalDateTime date;

    @Schema(
        description = "해당 국가의 가장 최근 규제 영향도 (0: active/초록, 1: pending/주황, 2: revised/빨강)",
        example = "2",
        allowableValues = {"0", "1", "2"}
    )
    @JsonProperty("impact_level")
    private int impactLevel;

    // ✅ 신규 추가
    /**
     * 제품명
     */
    @Schema(description = "제품명", example = "IQOS")
    @JsonProperty("product_name")
    private String productName;

    // ✅ 신규 추가
    /**
     * 제품 타입
     */
    @Schema(description = "제품 타입 (tobacco, e-cigarette 등)", example = "tobacco")
    @JsonProperty("product_type")
    private String productType;
}
```

**특징**:
- `@JsonProperty` 어노테이션으로 snake_case 응답 보장
- `@Schema` 어노테이션으로 OpenAPI 문서 자동 생성
- Nullable 허용 (제품 정보가 없는 규제도 존재 가능)

---

### 2. RegulationRepository 쿼리 추가

**파일**: `src/main/java/com/airegtracer/app/repository/RegulationRepository.java`

**변경 내용**:
```java
/**
 * 최근 규제 30개 조회 (Dashboard용)
 * - country, products Fetch Join으로 N+1 문제 방지
 * - publishedAt 기준 최신순 정렬
 * - 상위 30개 제한
 */
@Query("SELECT DISTINCT r FROM RegulationEntity r " +
       "LEFT JOIN FETCH r.country " +
       "LEFT JOIN FETCH r.products " +
       "ORDER BY r.publishedAt DESC")
List<RegulationEntity> findTop30ByOrderByPublishedAtDescWithCountryAndProducts();
```

**특징**:
- `LEFT JOIN FETCH`: N+1 문제 방지를 위한 Fetch Join 사용
- `DISTINCT`: Fetch Join으로 인한 중복 제거
- `ORDER BY r.publishedAt DESC`: 최신 규제 우선 정렬

**N+1 문제 해결**:
```java
// ❌ N+1 발생 (기존 방식)
List<RegulationEntity> regulations = repository.findAll();
for (RegulationEntity r : regulations) {
    r.getCountry().getName();  // 추가 쿼리 발생
    r.getProducts().get(0);     // 추가 쿼리 발생
}

// ✅ N+1 해결 (Fetch Join 방식)
List<RegulationEntity> regulations = repository.findTop30ByOrderByPublishedAtDescWithCountryAndProducts();
// 1개 쿼리로 country, products 모두 조회 완료
```

---

### 3. DashboardService 로직 변경

**파일**: `src/main/java/com/airegtracer/app/service/DashboardService.java`

**변경 내용**:

#### (1) 쿼리 메서드 변경 (Line 108-114)
```java
// ❌ 기존: 국가별 최신 1개씩
List<RecentUpdateItemDTO> recentUpdates = regulationRepository
    .findLatestRegulationPerCountry()
    .stream()
    .map(this::convertToRecentUpdateItemDTO)
    .collect(Collectors.toList());

// ✅ 변경: 전체 규제 Top 30
List<RecentUpdateItemDTO> recentUpdates = regulationRepository
    .findTop30ByOrderByPublishedAtDescWithCountryAndProducts()
    .stream()
    .limit(30)  // JPQL에서 LIMIT을 지원하지 않으므로 Stream에서 제한
    .map(this::convertToRecentUpdateItemDTO)
    .collect(Collectors.toList());
```

#### (2) 제품 정보 추출 로직 추가 (Line 128-146)
```java
/**
 * RegulationEntity를 RecentUpdateItemDTO로 변환
 */
private RecentUpdateItemDTO convertToRecentUpdateItemDTO(RegulationEntity regulation) {
    // ✅ Product 정보 추출 (첫 번째 제품 사용, 없으면 null)
    String productName = null;
    String productType = null;

    if (regulation.getProducts() != null && !regulation.getProducts().isEmpty()) {
        var product = regulation.getProducts().get(0);  // 첫 번째 제품
        productName = product.getProductName();
        productType = product.getProductType();
    }

    return RecentUpdateItemDTO.builder()
        .country(regulation.getCountry().getName())
        .date(regulation.getPublishedAt())
        .impactLevel(regulation.getImpactLevel())
        .productName(productName)    // ✅ 신규 추가
        .productType(productType)    // ✅ 신규 추가
        .build();
}
```

**로직 특징**:
- 하나의 규제가 여러 제품과 연관된 경우, 첫 번째 제품 정보를 사용
- 제품 정보가 없는 경우 `null` 반환 (Frontend에서 처리)
- Null-safe 처리로 `NullPointerException` 방지

---

## ✅ 테스트 결과

### 1. 빌드 테스트
```bash
> Task :compileJava
> Task :processResources
> Task :classes

BUILD SUCCESSFUL in 11s
6 actionable tasks: 2 executed, 4 up-to-date
```

**결과**: ✅ 성공

### 2. 컴파일 검증
- RecentUpdateItemDTO 필드 추가: ✅ 정상
- RegulationRepository 쿼리 추가: ✅ 정상
- DashboardService 로직 변경: ✅ 정상

### 3. 예상 API 응답 구조

**엔드포인트**: `GET /api/dashboard`

**응답 예시**:
```json
{
  "total_countries": 50,
  "high_risk_countries": 12,
  "total_regulations": 89,
  "last_received_date": "2025-11-18T10:30:00",
  "recent_updates": [
    {
      "country": "Australia",
      "date": "2025-11-18T00:00:00",
      "impact_level": 2,
      "product_name": "IQOS",
      "product_type": "tobacco"
    },
    {
      "country": "Taiwan",
      "date": "2025-11-17T15:20:00",
      "impact_level": 1,
      "product_name": "Vape Pen",
      "product_type": "e-cigarette"
    },
    {
      "country": "Korea",
      "date": "2025-11-17T12:00:00",
      "impact_level": 0,
      "product_name": null,
      "product_type": null
    }
    // ... 총 30개 항목
  ]
}
```

---

## 🔄 변경 사항 요약

| 항목 | 기존 | 변경 후 |
|------|------|---------|
| **DTO 필드** | 3개 (country, date, impact_level) | 5개 (+ product_name, product_type) |
| **조회 방식** | 국가별 최신 1개씩 | 전체 규제 Top 30 |
| **정렬 기준** | 국가별 그룹핑 후 publishedAt | publishedAt 최신순 |
| **반환 개수** | 국가 수만큼 (가변) | 30개 고정 |
| **N+1 문제** | Fetch Join 사용 | Fetch Join 사용 (동일) |

---

## 🚀 향후 개선사항

### 1. 여러 제품 정보 지원
**현재 제한사항**: 하나의 규제가 여러 제품과 연관된 경우, 첫 번째 제품만 표시

**개선 방안**:
```java
// Option A: 제품 목록을 배열로 반환
@Schema(description = "관련 제품 목록")
@JsonProperty("products")
private List<ProductInfoDTO> products;

// Option B: 제품명을 콤마로 연결
@Schema(description = "제품명 (복수 제품은 콤마로 구분)", example = "IQOS, Vape Pen")
private String productNames;  // "IQOS, Vape Pen, ..."
```

**장점**: 규제의 전체 영향 범위를 파악 가능
**단점**: API 응답 크기 증가, Frontend 렌더링 복잡도 증가

---

### 2. 페이지네이션 지원
**현재 제한사항**: 상위 30개 고정 반환

**개선 방안**:
```java
// Controller
@GetMapping
public ResponseEntity<DashboardDTO> getDashboard(
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "30") int size
) {
    return ResponseEntity.ok(dashboardService.getDashboardStatistics(page, size));
}

// Service
public DashboardDTO getDashboardStatistics(int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("publishedAt").descending());
    Page<RegulationEntity> regulations = regulationRepository.findAllWithCountryAndProducts(pageable);
    // ...
}
```

**장점**: 사용자가 원하는 만큼 조회 가능
**단점**: Redis 캐싱 전략 재설계 필요 (page별 캐시 키 관리)

---

### 3. Redis 캐싱 전략 개선
**현재**: Dashboard 전체를 하나의 키로 캐싱 (`monitoring:cache:dashboard`)

**개선 방안**:
```yaml
# application.yaml
app:
  redis:
    cache:
      dashboard-key: "monitoring:cache:dashboard"
      dashboard-ttl-minutes: 10
      # 신규 추가
      recent-updates-key-pattern: "monitoring:cache:recent-updates:page:{page}"
      recent-updates-ttl-minutes: 5
```

```java
// Service
private List<RecentUpdateItemDTO> getRecentUpdatesFromCache(int page) {
    String cacheKey = String.format("monitoring:cache:recent-updates:page:%d", page);
    return (List<RecentUpdateItemDTO>) redisTemplate.opsForValue().get(cacheKey);
}
```

**장점**:
- Recent Updates만 별도 캐싱 가능
- TTL을 더 짧게 설정하여 최신 데이터 보장
- 통계 데이터와 분리하여 캐시 무효화 전략 최적화

---

### 4. 필터링 기능 추가
**현재 제한사항**: 모든 규제를 무조건 반환

**개선 방안**:
```java
// Controller
@GetMapping
public ResponseEntity<DashboardDTO> getDashboard(
    @RequestParam(required = false) Integer impactLevel,
    @RequestParam(required = false) String productType,
    @RequestParam(required = false) String country
) {
    return ResponseEntity.ok(dashboardService.getDashboardStatistics(impactLevel, productType, country));
}

// Repository
@Query("SELECT DISTINCT r FROM RegulationEntity r " +
       "LEFT JOIN FETCH r.country c " +
       "LEFT JOIN FETCH r.products p " +
       "WHERE (:impactLevel IS NULL OR r.impactLevel = :impactLevel) " +
       "AND (:productType IS NULL OR p.productType = :productType) " +
       "AND (:country IS NULL OR c.name = :country) " +
       "ORDER BY r.publishedAt DESC")
List<RegulationEntity> findTop30WithFilters(
    @Param("impactLevel") Integer impactLevel,
    @Param("productType") String productType,
    @Param("country") String country
);
```

**사용 예시**:
- `GET /api/dashboard?impactLevel=2` - 고위험 규제만 조회
- `GET /api/dashboard?productType=tobacco` - 담배 관련 규제만 조회
- `GET /api/dashboard?country=Korea&impactLevel=1` - 한국의 주의 등급 규제 조회

**장점**: 사용자가 관심 있는 규제만 집중 모니터링 가능

---

### 5. Secure Coding - 입력 검증 강화
**현재**: 파라미터 검증 없음

**개선 방안**:
```java
// Controller
@GetMapping
public ResponseEntity<DashboardDTO> getDashboard(
    @RequestParam(required = false)
    @Min(value = 0, message = "Impact level must be between 0 and 2")
    @Max(value = 2, message = "Impact level must be between 0 and 2")
    Integer impactLevel,

    @RequestParam(required = false)
    @Pattern(regexp = "^(tobacco|e-cigarette|vape)$", message = "Invalid product type")
    String productType
) {
    // ...
}
```

**장점**:
- 잘못된 파라미터로 인한 SQL 오류 방지
- API 오용 방지
- 명확한 에러 메시지 제공

---

## 📝 관련 문서
- [Redis Key Naming Unification](./REDIS_KEY_NAMING_UNIFICATION.md) - Redis 키 명명 규칙 통일
- [Hibernate Detached Entity Fix](./HIBERNATE_DETACHED_ENTITY_FIX.md) - Hibernate Entity 생명주기 관리
- [Logging Migration](./LOGGING_MIGRATION.md) - log4j2 → slf4j 마이그레이션

---

## 📌 체크리스트

### 완료된 작업
- [x] RecentUpdateItemDTO에 productName, productType 필드 추가
- [x] RegulationRepository에 Top 30 조회 쿼리 추가
- [x] DashboardService 로직 변경 (국가별 → 전체 Top 30)
- [x] 제품 정보 추출 로직 구현
- [x] N+1 문제 방지 (Fetch Join 사용)
- [x] 빌드 테스트 성공
- [x] 문서화 완료

### 추후 고려사항
- [ ] 여러 제품 정보 지원 (배열 또는 콤마 연결)
- [ ] 페이지네이션 지원
- [ ] Recent Updates 별도 캐싱 전략
- [ ] 필터링 기능 추가 (impactLevel, productType, country)
- [ ] 입력 검증 어노테이션 추가 (@Min, @Max, @Pattern)

---

**문서 생성일**: 2025-11-18
**작성자**: 이정엽
**관련 이슈**: Dashboard Recent Updates 기능 개선
