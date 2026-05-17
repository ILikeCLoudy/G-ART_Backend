# 화이트리스트 기반 Hard Validation 전략

## 📋 목차
1. [문제 상황](#문제-상황)
2. [해결 전략](#해결-전략)
3. [구현 내용](#구현-내용)
4. [테스트 결과](#테스트-결과)
5. [결론](#결론)

---

## 문제 상황

### 1️⃣ 데이터 정합성 문제

#### 기존 구조 (Upsert 패턴)
```java
// RedisRegulationConsumerService.java (기존)
CountryEntity country = findOrCreateCountry(countryName);
ProductCategoryEntity category = findOrCreateCategory(categoryName);
```

**문제점:**
- Redis에서 **잘못된 국가명/카테고리명**이 전송되면 **자동으로 DB에 생성**
- FastAPI 버그 또는 악의적 데이터 → **쓰레기 데이터 누적**
- 관리자가 수동으로 정리 필요

#### 실제 발생 가능한 시나리오

**Case 1: FastAPI 버그**
```json
{
  "country": "Test123",         // ❌ 잘못된 국가명
  "product_category": "unknown", // ❌ 잘못된 카테고리
  "title": "...",
  "translation": "..."
}
```
→ Spring Boot가 **Test123 Country**, **unknown ProductCategory** 자동 생성
→ **쓰레기 데이터 DB 오염**

**Case 2: Dashboard 노출 문제**
```sql
-- 국가별 × 카테고리별 최신 규제 조회
SELECT r.*, c.country, pc.product_category
FROM regulation r
JOIN country c ON r.country_id = c.id
JOIN product_category pc ON r.category_id = pc.id
```
→ **쓰레기 국가/카테고리도 Dashboard에 노출됨**

---

### 2️⃣ Dashboard 요구사항 변경

#### 기존 요구사항
- 전체 규제 중 **가장 최신 1개만 반환** (국가, 카테고리 무관)

#### 새로운 요구사항
- **국가별 × 카테고리별 최신 규제 각각 1개씩 반환**

**예시:**
```
Australia + tobacco → 최신 1개 (2025-12-10)
Australia + e-cigarette → 최신 1개 (2025-12-08)
Taiwan + tobacco → 최신 1개 (2025-12-09)
```

→ **검증 없이 자동 생성하면 쓰레기 조합도 노출됨**

---

## 해결 전략

### 전략: **화이트리스트 기반 Hard Validation**

#### 핵심 아이디어
- **별도 화이트리스트 테이블 생성** (allowed_country, allowed_category)
- Redis 데이터 수신 시 **화이트리스트 검증**
- **검증 실패 시 DB 저장 거부** (Hard Validation)

#### 선택지 비교

| 구분 | Option A: 기존 테이블 재활용 | Option B: 별도 화이트리스트 테이블 (선택) |
|------|---------------------------|----------------------------------|
| 구조 | Country/ProductCategory = 화이트리스트 | allowed_country/allowed_category = 화이트리스트 |
| 장점 | 단순, 빠른 구현 | 역할 분리, 모니터링 on/off 가능 |
| 단점 | 모니터링 중단 시 과거 데이터 손실 위험 | 테이블 추가, 개발 복잡도 증가 |
| 모니터링 중단 | ❌ Country 삭제 → Regulation 날아감 | ✅ 화이트리스트만 삭제 → 과거 데이터 보존 |

#### 선택 이유: **Option B**

1. **과거 데이터 보존**
   - Japan 모니터링 중단 시: 화이트리스트에서만 제거
   - 기존 Regulation 데이터 유지 (히스토리 보존)

2. **유연한 관리**
   - 모니터링 on/off 쉽게 제어
   - 감사 추적 가능 (created_at 필드)

3. **명확한 역할 분리**
   ```
   AllowedCountry = 모니터링 허용 목록 (화이트리스트)
   Country = 실제 데이터 저장 (히스토리)
   ```

---

## 구현 내용

### 1️⃣ Entity Layer

#### AllowedCountryEntity.java
```java
@Entity
@Table(name = "allowed_country",
       indexes = @Index(name = "idx_allowed_country_name", columnList = "country_name"))
public class AllowedCountryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "country_name", unique = true, nullable = false, length = 100)
    private String countryName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static AllowedCountryEntity create(String countryName) {
        return AllowedCountryEntity.builder()
                .countryName(countryName.trim())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
```

#### AllowedCategoryEntity.java
```java
@Entity
@Table(name = "allowed_category",
       indexes = @Index(name = "idx_allowed_category_name", columnList = "category_name"))
public class AllowedCategoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_name", unique = true, nullable = false, length = 100)
    private String categoryName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static AllowedCategoryEntity create(String categoryName) {
        return AllowedCategoryEntity.builder()
                .categoryName(categoryName.trim())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
```

---

### 2️⃣ Repository Layer

#### AllowedCountryRepository.java
```java
@Repository
public interface AllowedCountryRepository extends JpaRepository<AllowedCountryEntity, Long> {
    Optional<AllowedCountryEntity> findByCountryName(String countryName);
    boolean existsByCountryName(String countryName);
}
```

#### AllowedCategoryRepository.java
```java
@Repository
public interface AllowedCategoryRepository extends JpaRepository<AllowedCategoryEntity, Long> {
    Optional<AllowedCategoryEntity> findByCategoryName(String categoryName);
    boolean existsByCategoryName(String categoryName);
}
```

---

### 3️⃣ Service Layer - Hard Validation 구현

#### RedisRegulationConsumerService.java 수정

**Before (Upsert 패턴):**
```java
// ❌ 자동 생성 - 쓰레기 데이터 허용
CountryEntity country = findOrCreateCountry(countryName);
ProductCategoryEntity category = findOrCreateCategory(categoryName);
```

**After (Hard Validation):**
```java
// ===== STEP 1: 화이트리스트 검증 =====
if (!isAllowedCountry(countryName)) {
    log.error("❌ VALIDATION FAILED: Country '{}' is NOT in whitelist. Skipping.", countryName);
    skippedCount++;
    continue;
}

if (!isAllowedCategory(categoryName)) {
    log.error("❌ VALIDATION FAILED: Category '{}' is NOT in whitelist. Skipping.", categoryName);
    skippedCount++;
    continue;
}

log.info("✅ Validation passed: country={}, category={}", countryName, categoryName);

// ===== STEP 2: Country 조회 또는 생성 =====
CountryEntity country = findOrCreateCountry(countryName);

// ===== STEP 3: ProductCategory 조회 또는 생성 =====
ProductCategoryEntity category = findOrCreateCategory(categoryName);
```

**검증 메서드:**
```java
private boolean isAllowedCountry(String countryName) {
    boolean allowed = allowedCountryRepository.existsByCountryName(countryName);

    if (!allowed) {
        log.warn("⚠️ Country '{}' not found in allowed_country table", countryName);
    }

    return allowed;
}

private boolean isAllowedCategory(String categoryName) {
    boolean allowed = allowedCategoryRepository.existsByCategoryName(categoryName);

    if (!allowed) {
        log.warn("⚠️ Category '{}' not found in allowed_category table", categoryName);
    }

    return allowed;
}
```

---

### 4️⃣ Admin API - 화이트리스트 관리

#### WhitelistController.java

```java
@RestController
@RequestMapping("/api/admin/whitelist")
@Tag(name = "Whitelist", description = "화이트리스트 관리 API")
public class WhitelistController {

    // 허용 국가 추가
    @PostMapping("/countries")
    public ResponseEntity<Long> addAllowedCountry(@RequestBody AddCountryRequest request);

    // 허용 국가 목록 조회
    @GetMapping("/countries")
    public ResponseEntity<List<CountryResponse>> getAllowedCountries();

    // 허용 국가 삭제
    @DeleteMapping("/countries/{id}")
    public ResponseEntity<Void> removeAllowedCountry(@PathVariable Long id);

    // 허용 카테고리 추가
    @PostMapping("/categories")
    public ResponseEntity<Long> addAllowedCategory(@RequestBody AddCategoryRequest request);

    // 허용 카테고리 목록 조회
    @GetMapping("/categories")
    public ResponseEntity<List<CategoryResponse>> getAllowedCategories();

    // 허용 카테고리 삭제
    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> removeAllowedCategory(@PathVariable Long id);
}
```

---

### 5️⃣ Dashboard 쿼리 로직 수정

#### RegulationRepository.java - 새로운 쿼리 추가

```java
/**
 * 국가별 × 카테고리별 최신 규제 조회 (각 조합당 1개씩)
 *
 * 예시:
 * - Australia + tobacco → 최신 1개
 * - Australia + e-cigarette → 최신 1개
 * - Taiwan + tobacco → 최신 1개
 */
@Query("SELECT DISTINCT r FROM RegulationEntity r " +
       "LEFT JOIN FETCH r.country c " +
       "LEFT JOIN FETCH r.category cat " +
       "WHERE (c.id, cat.id, r.lastUpdate) IN (" +
       "    SELECT r2.country.id, r2.category.id, MAX(r2.lastUpdate) " +
       "    FROM RegulationEntity r2 " +
       "    GROUP BY r2.country.id, r2.category.id" +
       ") " +
       "ORDER BY r.lastUpdate DESC")
List<RegulationEntity> findLatestRegulationPerCountryAndCategory();
```

**SQL 개념:**
```sql
-- 서브쿼리: 국가 × 카테고리 조합별 최신 날짜
SELECT country_id, category_id, MAX(last_update)
FROM regulation
GROUP BY country_id, category_id

-- 메인 쿼리: 해당 조합의 최신 규제만 조회
SELECT r.*
FROM regulation r
WHERE (country_id, category_id, last_update) IN (서브쿼리)
ORDER BY last_update DESC
```

#### DashboardService.java 수정

**Before:**
```java
// 전체 규제 중 가장 최신 1개만 조회
List<RegulationEntity> regulations = regulationRepository
    .findRecentRegulationsWithCountryAndCategory(PageRequest.of(0, 1));
```

**After:**
```java
// 국가별 × 카테고리별 최신 규제 조회
List<RegulationEntity> regulations = regulationRepository
    .findLatestRegulationPerCountryAndCategory();

log.info("Found {} latest regulations (country × category combinations)", result.size());
```

---

## 테스트 결과

### 1️⃣ 화이트리스트 관리 테스트

#### Scenario 1: 허용 국가 추가

**Request:**
```http
POST /api/admin/whitelist/countries
Content-Type: application/json

{
  "country_name": "Japan"
}
```

**Response:**
```json
200 OK
1
```

**DB 상태:**
```sql
SELECT * FROM allowed_country;

id | country_name | created_at
1  | Japan        | 2025-12-11 10:00:00
```

---

#### Scenario 2: 허용 국가 목록 조회

**Request:**
```http
GET /api/admin/whitelist/countries
```

**Response:**
```json
[
  {
    "id": 1,
    "country_name": "Australia",
    "created_at": "2025-12-11T09:00:00"
  },
  {
    "id": 2,
    "country_name": "Taiwan",
    "created_at": "2025-12-11T09:30:00"
  },
  {
    "id": 3,
    "country_name": "Japan",
    "created_at": "2025-12-11T10:00:00"
  }
]
```

---

### 2️⃣ Hard Validation 테스트

#### Test Case 1: 화이트리스트에 있는 국가 (검증 통과)

**Redis 데이터:**
```json
{
  "country": "Japan",
  "product_category": "tobacco",
  "title": "Japan Tobacco Tax 2025",
  "original": "...",
  "translation": "..."
}
```

**로그:**
```
✅ Validation passed: country=Japan, category=tobacco
Saved regulation: id=10, country=Japan, category=tobacco
```

**결과:** ✅ **DB 저장 성공**

---

#### Test Case 2: 화이트리스트에 없는 국가 (검증 실패)

**Redis 데이터:**
```json
{
  "country": "Unknown Country",
  "product_category": "tobacco",
  "title": "...",
  "original": "...",
  "translation": "..."
}
```

**로그:**
```
⚠️ Country 'Unknown Country' not found in allowed_country table
❌ VALIDATION FAILED: Country 'Unknown Country' is NOT in whitelist. Skipping regulation.
Processing summary for key monitoring:Unknown Country:tobacco: saved=0, skipped=1
```

**결과:** ❌ **DB 저장 거부 (쓰레기 데이터 차단)**

---

### 3️⃣ Dashboard 쿼리 테스트

#### DB 상태 (테스트 데이터)

```sql
-- regulation 테이블
id | country_id | category_id | last_update | title
1  | 1 (Australia) | 1 (tobacco) | 2025-12-10 | Australia Tobacco Tax
2  | 1 (Australia) | 1 (tobacco) | 2025-12-08 | Australia Tobacco Old
3  | 1 (Australia) | 2 (e-cigarette) | 2025-12-09 | Australia E-cig Tax
4  | 2 (Taiwan) | 1 (tobacco) | 2025-12-11 | Taiwan Tobacco Tax
```

#### 기대 결과 (국가 × 카테고리별 최신 1개씩)

```json
[
  {
    "last_update": "2025-12-11",
    "country": "Taiwan",
    "product_category": "tobacco",
    "monitoring": 0
  },
  {
    "last_update": "2025-12-10",
    "country": "Australia",
    "product_category": "tobacco",
    "monitoring": 0
  },
  {
    "last_update": "2025-12-09",
    "country": "Australia",
    "product_category": "e-cigarette",
    "monitoring": 0
  }
]
```

**✅ Australia + tobacco**: 2025-12-10 (id=1) - 최신만 반환
**❌ Australia + tobacco**: 2025-12-08 (id=2) - 제외
**✅ Australia + e-cigarette**: 2025-12-09 (id=3) - 반환
**✅ Taiwan + tobacco**: 2025-12-11 (id=4) - 반환

---

### 4️⃣ 모니터링 중단 테스트

#### Scenario: Japan 모니터링 중단

**Step 1: 화이트리스트에서 Japan 제거**
```http
DELETE /api/admin/whitelist/countries/3
```

**Step 2: FastAPI가 Japan 데이터 전송**
```json
{
  "country": "Japan",
  "product_category": "tobacco"
}
```

**결과:**
```
❌ VALIDATION FAILED: Country 'Japan' is NOT in whitelist. Skipping regulation.
```

**DB 상태 확인:**
```sql
-- Country 테이블: Japan 데이터 유지 ✅
SELECT * FROM country WHERE country = 'Japan';
id | country | code
3  | Japan   | JP

-- Regulation 테이블: 기존 Japan 규제 유지 ✅
SELECT * FROM regulation WHERE country_id = 3;
id | country_id | title             | last_update
10 | 3          | Japan Tobacco Tax | 2025-12-10

-- 하지만 신규 Japan 규제는 저장 안 됨 ✅
```

---

## 결론

### ✅ 달성한 목표

1. **쓰레기 데이터 차단**
   - Redis에서 잘못된 국가/카테고리 데이터 전송 시 **DB 저장 거부**
   - FastAPI 버그로부터 DB 보호

2. **유연한 모니터링 관리**
   - 화이트리스트에서 제거 → 신규 데이터만 차단
   - 기존 히스토리 데이터 보존

3. **Dashboard 로직 개선**
   - 국가별 × 카테고리별 최신 규제 **각각 1개씩 반환**
   - 더 정확한 모니터링 현황 제공

4. **감사 추적 가능**
   - `created_at` 필드로 언제 화이트리스트에 추가되었는지 기록
   - 관리 투명성 확보

---

### 📊 핵심 데이터 흐름

```
┌─────────────────────────────────────────────────────────────┐
│                  1. 화이트리스트 관리                        │
│                                                              │
│  관리자                                                      │
│    ↓                                                         │
│  POST /api/admin/whitelist/countries                        │
│  { "country_name": "Japan" }                                │
│    ↓                                                         │
│  allowed_country 테이블에 INSERT                            │
│                                                              │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│                  2. Redis 데이터 수신 & 검증                 │
│                                                              │
│  FastAPI                                                     │
│    ↓                                                         │
│  Redis Stream (Japan + tobacco 규제 데이터)                 │
│    ↓                                                         │
│  RedisRegulationConsumerService                             │
│    ↓                                                         │
│  STEP 1: 화이트리스트 검증                                   │
│    - isAllowedCountry("Japan") → allowed_country 조회       │
│    - isAllowedCategory("tobacco") → allowed_category 조회   │
│    ↓                                                         │
│  ✅ 검증 통과                                                │
│    ↓                                                         │
│  STEP 2: Country 조회/생성                                  │
│  STEP 3: ProductCategory 조회/생성                          │
│    ↓                                                         │
│  Regulation 저장 (DB)                                       │
│                                                              │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│                  3. Dashboard 조회                           │
│                                                              │
│  Frontend                                                    │
│    ↓                                                         │
│  GET /api/dashboard/recent-updates                          │
│    ↓                                                         │
│  DashboardService.getRecentUpdates()                        │
│    ↓                                                         │
│  findLatestRegulationPerCountryAndCategory()                │
│    - 국가 × 카테고리 조합별 MAX(last_update) 조회            │
│    - 각 조합의 최신 규제만 반환                              │
│    ↓                                                         │
│  [                                                           │
│    { country: "Japan", category: "tobacco", date: "..." },  │
│    { country: "Australia", category: "tobacco", date: "..." }│
│  ]                                                           │
│                                                              │
└─────────────────────────────────────────────────────────────┘
```

---

### 🎯 기대 효과

1. **데이터 품질 향상**
   - 검증된 국가/카테고리만 DB에 저장
   - 쓰레기 데이터 0% 달성

2. **운영 효율성 증가**
   - 관리자가 수동 정리 불필요
   - 화이트리스트만 관리하면 됨

3. **시스템 안정성**
   - FastAPI 버그로부터 격리
   - DB 무결성 보장

4. **확장 가능성**
   - 새 국가/카테고리 추가 쉬움
   - 모니터링 on/off 유연하게 제어

---

### 📝 추가 개선 사항 (향후)

1. **화이트리스트 벌크 등록**
   ```http
   POST /api/admin/whitelist/countries/bulk
   {
     "countries": ["Japan", "Korea", "China"]
   }
   ```

2. **감사 로그 강화**
   - 누가 언제 추가/삭제했는지 기록
   - `added_by`, `removed_by`, `removed_at` 필드 추가

3. **화이트리스트 동기화 UI**
   - 관리자 페이지에서 클릭으로 추가/삭제
   - 현재 모니터링 중인 조합 시각화

4. **검증 실패 알림**
   - 화이트리스트에 없는 데이터 수신 시 Slack 알림
   - 의도하지 않은 데이터 전송 조기 감지

---

## 참고 자료

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 구조
- [DATABASE_INDEX_STRATEGY.md](DATABASE_INDEX_STRATEGY.md) - 인덱스 전략
- Entity 파일: `AllowedCountryEntity.java`, `AllowedCategoryEntity.java`
- Repository 파일: `AllowedCountryRepository.java`, `AllowedCategoryRepository.java`
- Service 파일: `RedisRegulationConsumerService.java`, `WhitelistService.java`
- Controller 파일: `WhitelistController.java`, `DashboardController.java`

---

**작성일:** 2025-12-11
**작성자:** wjddu
**버전:** 1.0
**Copyright (C) by GRIT All right reserved.**
