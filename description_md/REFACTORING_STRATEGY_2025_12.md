# Refactoring Strategy - 프로젝트 방향성 재설계 (2025-12-05)

## 목차
1. [배경 및 목적](#배경-및-목적)
2. [프로젝트 방향성 변경](#프로젝트-방향성-변경)
3. [ERD 변경사항](#erd-변경사항)
4. [페이지별 데이터 요구사항](#페이지별-데이터-요구사항)
5. [Entity 설계](#entity-설계)
6. [API 설계](#api-설계)
7. [데이터 플로우](#데이터-플로우)
8. [주요 설계 결정사항](#주요-설계-결정사항)

---

## 배경 및 목적

### 중간발표 이후 방향성 재정립

**기존 방향**:
- 담배 규제 전용 모니터링 시스템
- 담배 회사에 시스템 판매

**변경된 방향**:
- **범용 규제 모니터링 플랫폼**
- 담배 회사 → 주류 회사 → 제과 회사 등 다양한 산업으로 확장 가능
- 회사 내 다양한 상품 카테고리 분류 및 모니터링 지원

### 핵심 목표

> "어떤 회사든, 어느 국가의 규제든, 어떤 카테고리의 상품이든 모니터링할 수 있는 시스템"

**예시**:
- **담배 회사**: 일반 담배, 궐련형 담배, 전자담배
- **주류 회사**: 소주, 알코올, 위스키, 맥주
- **제과 회사**: 초콜릿, 캔디, 스낵 등

### Refactoring 범위

**유지**:
- ✅ 기술적 부분 (Redis, HikariCP, Config, Security 등)
- ✅ 인프라 구조 (AWS ELB, MariaDB, Prometheus 등)

**재설계**:
- 🔄 데이터 플로우 (Redis → DB 저장 로직)
- 🔄 ERD (테이블 추가/변경/삭제)
- 🔄 Entity 구조
- 🔄 DTO 설계
- 🔄 Service/Controller 로직

---

## 프로젝트 방향성 변경

### Before vs After

| 항목 | Before | After |
|------|--------|-------|
| **도메인** | 담배 규제 전용 | 범용 규제 모니터링 |
| **타겟 고객** | 담배 회사만 | 담배/주류/제과 등 모든 산업 |
| **상품 분류** | 하드코딩 | 관리자 페이지에서 동적 생성 |
| **확장성** | 제한적 | 무제한 확장 가능 |
| **데이터 모델** | 담배 중심 | 카테고리 중심 |

### 확장성 설계 원칙

1. **ProductCategory 테이블 도입**: 상품 분류 동적 관리
2. **관리자 페이지 연동**: 카테고리 CRUD 지원
3. **범용 필드명 사용**: `tobacco_tax` → `tax`, `tariff`
4. **국가 중립적 설계**: 모든 국가의 규제 추적 가능

---

## ERD 변경사항

### 1. 새로 추가된 테이블

#### **A. ProductCategory (제품 카테고리)**

```sql
CREATE TABLE product_category (
    id              INT             AUTO_INCREMENT PRIMARY KEY,
    product_category VARCHAR(100)    NOT NULL UNIQUE
);
```

**역할**:
- 회사 내 상품군 분류 (동적 생성)
- 관리자 페이지에서 CRUD 관리
- Regulation과 연결하여 규제 적용 범위 정의

**데이터 예시**:
```
| id | product_category         |
|----|--------------------------|
| 1  | 연초                     |
| 2  | 궐련형                   |
| 3  | 전자담배                 |
| 4  | 소주                     |
| 5  | 위스키                   |
```

---

#### **B. AffectedProduct (영향 받는 제품)**

```sql
CREATE TABLE affected_product (
    id              INT             AUTO_INCREMENT PRIMARY KEY,
    regulation_id   INT             NOT NULL,
    country_id      INT             NOT NULL,
    name            VARCHAR(50)     NOT NULL,
    before_price    VARCHAR(25)     NULL,
    after_price     VARCHAR(25)     NULL,

    FOREIGN KEY (regulation_id) REFERENCES regulation(id),
    FOREIGN KEY (country_id) REFERENCES country(id)
);
```

**역할**:
- 규제 변경으로 영향 받는 구체적인 제품 목록
- Redis에서 전달된 데이터 저장 (`modified=1`인 경우만)
- Product 테이블과는 별개 (현재 데이터 플로우에서 사용)

**데이터 예시**:
```
| id | regulation_id | country_id | name         | before_price | after_price |
|----|---------------|------------|--------------|--------------|-------------|
| 1  | 123           | 1          | ESSE prime   | 2000KRW      | 5000KRW     |
| 2  | 123           | 1          | Marlboro Red | 4500KRW      | 5200KRW     |
```

**설계 결정**:
- ❌ JSON 컬럼 사용 (비정규화)
- ✅ **정규화 구조** (각 제품 = 1 row)
- 가격 필드: `VARCHAR(25)` - "2000KRW" 형태로 저장 (향후 Parsing 가능)

**Product vs AffectedProduct**:
- **Product**: ERD상 존재, 현재 데이터 플로우 역할 없음, 향후 확장 대비
- **AffectedProduct**: 실제 규제 영향 데이터, Redis → DB 저장

---

### 2. 변경된 테이블

#### **A. Regulation (규제 정보)**

**변경 내용**:
```sql
-- 추가된 필드
title           TEXT            NOT NULL,       -- AI 생성 요약 제목
original        TEXT            NOT NULL,       -- 규제 원문
translation     TEXT            NOT NULL,       -- 국문 번역
category_id     INT             NOT NULL,       -- ProductCategory 외래키

-- 제거된 필드
summary         (삭제됨)

-- 변경된 필드
lastUpdate      Date            -- yyyy-MM-dd 형식
```

**Before**:
```java
@Entity
class RegulationEntity {
    Long id;
    String summary;  // AI 요약
    LocalDateTime detectedAt;
}
```

**After**:
```java
@Entity
class RegulationEntity {
    Long id;

    @ManyToOne CountryEntity country;
    @ManyToOne ProductCategoryEntity category;

    @Column(columnDefinition = "TEXT", nullable = false)
    String title;          // AI 생성 요약 제목

    @Column(columnDefinition = "TEXT", nullable = false)
    String original;       // 규제 원문

    @Column(columnDefinition = "TEXT", nullable = false)
    String translation;    // 국문 번역

    LocalDate lastUpdate;  // yyyy-MM-dd

    @OneToMany(mappedBy = "regulation", cascade = CascadeType.ALL)
    List<AffectedProductEntity> affectedProducts;
}
```

**설계 결정**:
- `title` 기본값: 없음 (NOT NULL만 적용)
- `TEXT` 타입: 글자 수 제한 없음
- `lastUpdate`: LocalDate로 시분초 제거

---

#### **B. Country (국가 정보)**

**간소화**:
```sql
-- Before: 많은 필드 존재
CREATE TABLE country (
    id      INT             AUTO_INCREMENT PRIMARY KEY,
    country VARCHAR(36)     NOT NULL UNIQUE,
    code    VARCHAR(2)      NOT NULL,
    ...     (기타 필드들)
);

-- After: 최소 필드만 유지
CREATE TABLE country (
    id      INT             AUTO_INCREMENT PRIMARY KEY,
    country VARCHAR(36)     NOT NULL UNIQUE,
    code    VARCHAR(2)      NOT NULL
);
```

**제거 이유**:
- 불필요한 필드 정리
- 국가명, 코드만으로 충분

---

### 3. 제거되지 않은 테이블

#### **Product (제품 마스터)**

```sql
CREATE TABLE product (
    id              INT             AUTO_INCREMENT PRIMARY KEY,
    country_id      INT             NOT NULL,
    category_id     INT             NOT NULL,  -- 연결 유지
    name            VARCHAR(30)     NOT NULL,
    price           VARCHAR(25)     NULL,
    code            VARCHAR(2)      NOT NULL,

    FOREIGN KEY (country_id) REFERENCES country(id),
    FOREIGN KEY (category_id) REFERENCES product_category(id)
);
```

**현재 역할**:
- ERD 및 코드상 존재
- **데이터 플로우 역할 없음**
- 향후 기능 추가 계획 있음 (확장성 고려)

**AffectedProduct와의 차이**:
- **개념적으로 유사**하지만 **논리적/물리적 설계 다름**
- Product: 제품 마스터 데이터 (정적)
- AffectedProduct: 규제 영향 데이터 (동적)

---

## 페이지별 데이터 요구사항

### Page 1 - Dashboard (대시보드)

#### **UI 구성**:
- 좌측: Geographical Risk Distribution (지도)
- 우측: Recent Regulatory Updates (최근 업데이트 테이블)

#### **Recent Regulatory Updates 데이터 구조**:

```json
{
  "recentUpdates": [
    {
      "lastUpdate": "2025-12-05",    // 또는 "today" (당일이면)
      "country": "Australia",
      "productCategory": "연초",
      "modified": true                // 변경 발생 플래그
    },
    {
      "lastUpdate": "2025-12-04",
      "country": "Taiwan",
      "productCategory": "궐련형",
      "modified": false
    }
  ]
}
```

#### **필드 설명**:

| 필드 | 타입 | 설명 |
|------|------|------|
| `lastUpdate` | LocalDate | 마지막 변경 날짜 (modified=1로 저장된 날짜) |
| `country` | String | 국가명 |
| `productCategory` | String | 상품 카테고리 |
| `modified` | Boolean | 변경 감지 여부 (0: 미변경, 1: 변경) |

#### **Spring Boot 처리 로직**:

```java
// 1. 전체 국가 조회
List<Regulation> allRegulations = regulationRepository.findLatestByCountry();

// 2. 당일 날짜와 비교
LocalDate today = LocalDate.now();

// 3. modified 플래그 설정 (프론트 처리)
// - lastUpdate == today 이면 "변경 발생" 표시
// - DB에는 modified 컬럼 없음 (조건 플래그)
```

#### **modified 플래그 의미**:

**중요**: `modified`는 **DB 컬럼이 아님**
- Redis 데이터의 조건 플래그
- `modified=1` → DB에 저장
- `modified=0` → DB에 저장 안 함 (Redis에서 삭제)

**프론트 처리**:
- `lastUpdate == today` → "변경 발생" 뱃지 표시
- `lastUpdate < today` → 일반 표시

---

### Page 2-1 - Regulation List (규제 비교 리스트)

#### **UI 구성**:
- 좌측: Comparison / Strategic Response 탭
- 중앙: Regulation Comparison (날짜별 규제 리스트)
- 우측: Affected Products (영향 받는 제품 테이블)
- 상단: 날짜 선택 토글 버튼

#### **동작 방식**:

**디폴트**:
- 해당 국가의 **가장 최신 Regulation 1개**만 표시

**날짜 선택 시** (예: "2025-11-10" 버튼 클릭):
- 조회 범위: `2025-11-10 ~ 2025-12-05` (현재 날짜 기준)
- 해당 범위의 **모든 Regulation 리스트** 표시

#### **데이터 구조**:

```json
{
  "regulations": [
    {
      "id": 123,
      "date": "2025-11-15",
      "title": "Tobacco Excise Tax Amendment 2025",
      "original": "Section 5: Excise tax on tobacco products will increase by 15% from January 1, 2026.",
      "translation": "제5조: 담배 제품에 대한 소비세는 2026년 1월 1일부터 15% 인상됩니다.",
      "affectedProducts": [
        {
          "name": "Cigarettes - All Types",
          "beforePrice": "1500",
          "afterPrice": "1700",
          "percentage": "15%"
        }
      ]
    },
    {
      "id": 122,
      "date": "2025-11-10",
      "title": "Import Regulation Update",
      "original": "...",
      "translation": "...",
      "affectedProducts": [...]
    }
  ]
}
```

#### **필드 설명**:

| 필드 | 타입 | 설명 |
|------|------|------|
| `date` | LocalDate | 모니터링 일자 (modified=1인 경우만 저장) |
| `title` | String | AI 생성 변경 내용 요약 |
| `original` | String | 법령 규제 원문 (TEXT, 제한 없음) |
| `translation` | String | 국문 번역본 (TEXT, 제한 없음) |
| `affectedProducts` | List<JSON> | 영향 받는 제품 목록 |

#### **affectedProducts 구조**:

```json
{
  "name": "Cigarettes - All Types",    // 제품명
  "beforePrice": "1500",               // 현재 가격
  "afterPrice": "1700",                // 변경 후 가격
  "percentage": "15%"                  // Spring Boot에서 연산
}
```

**percentage 계산**:
```java
BigDecimal percentage = afterPrice.subtract(beforePrice)
    .divide(beforePrice, 4, RoundingMode.HALF_UP)
    .multiply(BigDecimal.valueOf(100));
```

---

### Page 2-2 - Regulation Comparison Detail (규제 상세 비교)

#### **UI 구성**:
- Regulation 확장 시 **LATEST vs PREVIOUS** 비교 표시
- 각 날짜별로 연속된 버전 비교

#### **동작 방식**:

사용자가 날짜 범위 선택 (예: 11/10 ~ 12/5):

```
[12월 5일 Regulation]  vs  [12월 4일 Regulation]
    ↓ (확장)
┌─────────────────────────────────────────────────┐
│ LATEST REGULATION      PREVIOUS REGULATION      │
│ Effective 15 Nov 2025  Effective 10 Nov 2025    │
│                                                  │
│ Summary (번역)         Summary (번역)           │
│ 제5조: 담배 제품에      수입 규제가 업데이트...  │
│ 대한 소비세는...                                 │
│                                                  │
│ 원문                   원문                      │
│ Section 5: Excise...   Import regulations...    │
└─────────────────────────────────────────────────┘

[12월 4일 Regulation]  vs  [11월 26일 Regulation]
    ↓ (확장)
┌─────────────────────────────────────────────────┐
│ LATEST (12/4)          PREVIOUS (11/26)         │
│ ...                    ...                      │
└─────────────────────────────────────────────────┘

[11월 26일 Regulation]  vs  [11월 10일 Regulation]
```

**핵심**:
- 날짜가 연속되지 않아도 OK (12/4 다음이 11/26일 수 있음)
- 각 Regulation의 **PREVIOUS = 바로 직전 Regulation** (날짜 기준)

#### **PREVIOUS 찾기 로직**:

```sql
-- regulationId=123 (lastUpdate='2025-12-05')의 PREVIOUS 찾기
SELECT * FROM regulation
WHERE country_id = (SELECT country_id FROM regulation WHERE id=123)
  AND last_update < '2025-12-05'
ORDER BY last_update DESC
LIMIT 1;
```

**결과**: 2025-12-04의 Regulation (또는 그 이전 가장 최신)

---

### Page 3 - Strategic Response (AI 대응 전략 보고서)

#### **UI 구성**:
- 좌측: 탭 메뉴 (Comparison, Strategic Response)
- Strategic Response 선택 시:
  - Overview
  - Product Impact Assessment
  - Strategic Recommendations
  - Conclusion
  - Sources & References
  - Appendix

#### **데이터 구조**:

```json
{
  "abstract": "The recent regulatory changes represent a significant shift in tobacco control policy...",
  "evaluation": "The 15% tax increase will directly impact product pricing and market competitiveness...",
  "strategy": "1. Price adjustment strategy\n2. Market positioning review\n3. ...",
  "conclusion": "Our AI analysis indicates this aligns with regional trends toward stricter regulation.",
  "reference": "1. WHO Framework Convention on Tobacco Control\n2. ...",
  "appendix": "Detailed statistical analysis..."
}
```

#### **필드 설명**:

| 필드 | 타입 | 설명 |
|------|------|------|
| `abstract` | String | 개요 (TEXT, 제한 없음, 향후 JSON 가능) |
| `evaluation` | String | 영향 평가 (TEXT) |
| `strategy` | String | 전략 권장사항 (TEXT) |
| `conclusion` | String | 결론 (TEXT) |
| `reference` | String | 출처 및 참고문헌 (TEXT) |
| `appendix` | String | 부록 (TEXT) |

#### **데이터 처리 방식**:

**중요**:
- ❌ **ERD에 반영 안 함** (DB 테이블 없음)
- ✅ FastAPI 호출 → 실시간 응답 → 프론트 전달
- ✅ MongoDB에 보관 (FastAPI 측)

**API 엔드포인트**:
```
POST /api/v1/report
Request Body:
{
  "country": "Australia",
  "date": "2025-12-05"
}

Response:
{
  "abstract": "...",
  "evaluation": "...",
  "strategy": "...",
  "conclusion": "...",
  "reference": "...",
  "appendix": "..."
}
```

**Spring Boot 처리**:
```java
// Controller
@GetMapping("/api/regulations/{country}/report")
public StrategicReportDTO getReport(@PathVariable String country) {
    // 1. Redis 캐시 확인 (TTL: 24시간)
    String cacheKey = "report:" + country + ":" + LocalDate.now();
    String cached = redisTemplate.opsForValue().get(cacheKey);

    if (cached != null) {
        return objectMapper.readValue(cached, StrategicReportDTO.class);
    }

    // 2. FastAPI 호출
    StrategicReportDTO report = restTemplate.postForObject(
        "http://fastapi-service/api/v1/report",
        new ReportRequest(country, LocalDate.now()),
        StrategicReportDTO.class
    );

    // 3. Redis 캐싱
    redisTemplate.opsForValue().set(cacheKey, objectMapper.writeValueAsString(report),
                                     24, TimeUnit.HOURS);

    return report;
}
```

**캐싱 전략**:
- Redis 캐싱 (TTL: 24시간)
- 같은 국가 + 날짜 조합은 재사용
- 매번 FastAPI 호출 방지 (비용/성능 최적화)

---

## Entity 설계

### 1. ProductCategoryEntity

```java
package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 제품 카테고리 엔티티
 *
 * 역할:
 * - 회사 내 상품군 분류 (동적 생성)
 * - 관리자 페이지에서 CRUD 관리
 *
 * 예시:
 * - 담배 회사: 연초, 궐련형, 전자담배
 * - 주류 회사: 소주, 위스키, 맥주
 */
@Entity
@Table(name = "product_category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ProductCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 카테고리명 (UNIQUE)
     *
     * 예시: "연초", "궐련형", "전자담배"
     */
    @Column(name = "product_category", unique = true, nullable = false, length = 100)
    private String productCategory;

    /**
     * 이 카테고리에 속하는 규제들
     */
    @OneToMany(mappedBy = "category", fetch = FetchType.LAZY)
    @Builder.Default
    private List<RegulationEntity> regulations = new ArrayList<>();
}
```

---

### 2. AffectedProductEntity

```java
package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * 영향 받는 제품 엔티티
 *
 * 역할:
 * - 규제 변경으로 영향 받는 구체적인 제품 목록
 * - Redis에서 modified=1인 데이터만 저장
 *
 * 데이터 출처: FastAPI → Redis → Spring Boot
 */
@Entity
@Table(name = "affected_product", indexes = {
    @Index(name = "idx_affected_product_regulation", columnList = "regulation_id"),
    @Index(name = "idx_affected_product_country", columnList = "country_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class AffectedProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 관련 규제 (ManyToOne)
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regulation_id", nullable = false)
    private RegulationEntity regulation;

    /**
     * 관련 국가 (ManyToOne)
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    private CountryEntity country;

    /**
     * 제품명
     *
     * 예시: "ESSE prime", "Marlboro Red"
     */
    @Column(name = "name", nullable = false, length = 50)
    private String name;

    /**
     * 규제 변경 전 가격
     *
     * 형식: "2000KRW", "15USD" (String 저장, 향후 Parsing 가능)
     */
    @Column(name = "before_price", length = 25)
    private String beforePrice;

    /**
     * 규제 변경 후 가격
     *
     * 형식: "5000KRW", "20USD"
     */
    @Column(name = "after_price", length = 25)
    private String afterPrice;

    /**
     * ProductCategory는 regulation.category로 간접 참조
     * - 외래키 연결 없음
     * - regulation을 통해 카테고리 접근
     */
}
```

---

### 3. RegulationEntity (수정)

```java
package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 규제 정보 엔티티
 *
 * 변경사항:
 * - title, original, translation 필드 추가
 * - summary 필드 제거
 * - ProductCategory 연결 추가
 */
@Entity
@Table(name = "regulation", indexes = {
    @Index(name = "idx_regulation_country_date", columnList = "country_id,last_update"),
    @Index(name = "idx_regulation_date", columnList = "last_update"),
    @Index(name = "idx_regulation_category", columnList = "category_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class RegulationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 관련 국가 (ManyToOne)
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    private CountryEntity country;

    /**
     * 관련 제품 카테고리 (ManyToOne)
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ProductCategoryEntity category;

    /**
     * AI 생성 요약 제목
     *
     * 예시: "호주 담배 세금 인상 법안 발의"
     */
    @Column(name = "title", columnDefinition = "TEXT", nullable = false)
    private String title;

    /**
     * 규제 원문
     *
     * FastAPI에서 전달된 원문 그대로 저장
     */
    @Column(name = "original", columnDefinition = "TEXT", nullable = false)
    private String original;

    /**
     * 국문 번역본
     *
     * FastAPI에서 전달된 번역문
     */
    @Column(name = "translation", columnDefinition = "TEXT", nullable = false)
    private String translation;

    /**
     * 마지막 업데이트 날짜 (yyyy-MM-dd)
     *
     * Redis modified=1인 경우만 저장
     */
    @Column(name = "last_update", nullable = false)
    private LocalDate lastUpdate;

    /**
     * 영향 받는 제품들 (OneToMany)
     */
    @OneToMany(mappedBy = "regulation", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AffectedProductEntity> affectedProducts = new ArrayList<>();

    /**
     * 연관관계 편의 메서드
     */
    public void addAffectedProduct(AffectedProductEntity product) {
        this.affectedProducts.add(product);
    }
}
```

---

### 4. CountryEntity (간소화)

```java
package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 국가 정보 엔티티 (간소화)
 *
 * 변경사항:
 * - 불필요한 필드 제거
 * - country, code만 유지
 */
@Entity
@Table(name = "country", indexes = {
    @Index(name = "idx_country_code", columnList = "code")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class CountryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 국가명 (UNIQUE)
     *
     * 예시: "Australia", "Taiwan", "South Korea"
     */
    @Column(name = "country", unique = true, nullable = false, length = 36)
    private String country;

    /**
     * 국가 코드 (ISO 3166-1 alpha-2)
     *
     * 예시: "AU", "TW", "KR"
     */
    @Column(name = "code", nullable = false, length = 2)
    private String code;

    /**
     * 이 국가에 속하는 규제들
     */
    @OneToMany(mappedBy = "country", fetch = FetchType.LAZY)
    @Builder.Default
    private List<RegulationEntity> regulations = new ArrayList<>();

    /**
     * 이 국가의 영향 받는 제품들
     */
    @OneToMany(mappedBy = "country", fetch = FetchType.LAZY)
    @Builder.Default
    private List<AffectedProductEntity> affectedProducts = new ArrayList<>();
}
```

---

### 5. ProductEntity (변경 없음, 확장성 유지)

```java
package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * 제품 마스터 엔티티
 *
 * 현재 역할:
 * - ERD상 존재, 데이터 플로우 역할 없음
 * - 향후 기능 추가 계획 (확장성 고려)
 *
 * AffectedProduct와의 차이:
 * - Product: 제품 마스터 데이터 (정적)
 * - AffectedProduct: 규제 영향 데이터 (동적)
 */
@Entity
@Table(name = "product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    private CountryEntity country;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ProductCategoryEntity category;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    @Column(name = "price", length = 25)
    private String price;

    @Column(name = "code", nullable = false, length = 2)
    private String code;
}
```

---

## API 설계

### 1. Dashboard API

#### **GET /api/dashboard**

**Response**:
```json
{
  "recentUpdates": [
    {
      "lastUpdate": "2025-12-05",
      "country": "Australia",
      "productCategory": "연초",
      "modified": true
    },
    {
      "lastUpdate": "2025-12-04",
      "country": "Taiwan",
      "productCategory": "궐련형",
      "modified": false
    }
  ]
}
```

---

### 2. Regulation List API

#### **GET /api/regulations/{country}?startDate=2025-11-10&endDate=2025-12-05**

**Path Variable**:
- `country`: 국가명 (예: "Australia")

**Query Parameters**:
- `startDate`: 조회 시작 날짜 (Optional, 없으면 최신 1개만)
- `endDate`: 조회 종료 날짜 (Optional, 기본값: 오늘)

**Response**:
```json
{
  "regulations": [
    {
      "id": 123,
      "date": "2025-11-15",
      "title": "Tobacco Excise Tax Amendment 2025",
      "original": "...",
      "translation": "...",
      "affectedProducts": [
        {
          "name": "Cigarettes - All Types",
          "beforePrice": "1500",
          "afterPrice": "1700",
          "percentage": "15%"
        }
      ]
    }
  ]
}
```

---

### 3. Previous Regulation API

#### **GET /api/regulations/{regulationId}/previous**

**Path Variable**:
- `regulationId`: Regulation ID

**Response**:
```json
{
  "latest": {
    "id": 123,
    "date": "2025-12-05",
    "title": "...",
    "original": "...",
    "translation": "..."
  },
  "previous": {
    "id": 122,
    "date": "2025-12-04",
    "title": "...",
    "original": "...",
    "translation": "..."
  }
}
```

---

### 4. Strategic Report API

#### **GET /api/regulations/{country}/report?date=2025-12-05**

**Response**:
```json
{
  "abstract": "...",
  "evaluation": "...",
  "strategy": "...",
  "conclusion": "...",
  "reference": "...",
  "appendix": "..."
}
```

**처리 로직**:
1. Redis 캐시 확인 (`report:{country}:{date}`)
2. 캐시 없으면 FastAPI 호출 (`POST /api/v1/report`)
3. Redis 캐싱 (TTL: 24시간)
4. 프론트 응답

---

## 데이터 플로우

### 1. Redis → Spring Boot 저장 플로우

```
┌─────────────┐
│  FastAPI    │  배치 작업 (1일 1회)
│  Scheduler  │  - 모든 국가 규제 모니터링
└──────┬──────┘  - AI 분석 수행
       │
       ↓
┌─────────────┐
│   Redis     │  모든 데이터 전송 (modified 0/1 모두)
│   Queue     │  Key: "regulation:{country}"
└──────┬──────┘
       │
       ↓
┌─────────────┐
│ Spring Boot │  Redis 소비 (Scheduler)
│  Scheduler  │  - modified=1인 데이터만 필터링
└──────┬──────┘
       │
       ↓ (modified=1만)
┌─────────────┐
│   MariaDB   │  Regulation + AffectedProduct 저장
│  Database   │
└─────────────┘
```

### 2. Redis 데이터 구조

```json
{
  "country": "Australia",
  "product_category": "tobacco",
  "modified": true,                    // ← 저장 여부 결정
  "original": "Australia tobacco increases tax 10%…",
  "translation": "호주의 담배 세금 10% 인상..",
  "title": "호주 담배 세금 인상 법안 발의",
  "affected_product": [
    {
      "name": "ESSE prime",
      "before_price": "2000KRW",
      "after_price": "5000KRW"
    },
    {
      "name": "Marlboro Red",
      "before_price": "4500KRW",
      "after_price": "5200KRW"
    }
  ]
}
```

### 3. Spring Boot Scheduler 처리

```java
@Scheduled(fixedDelay = 60000)  // 1분마다
public void consumeRedisData() {
    Set<String> keys = redisTemplate.keys("regulation:*");

    for (String key : keys) {
        String json = redisTemplate.opsForValue().get(key);
        RegulationMessage message = objectMapper.readValue(json, RegulationMessage.class);

        // modified=1인 경우만 저장
        if (message.isModified()) {
            saveRegulation(message);
            redisTemplate.delete(key);  // 저장 후 Redis에서 삭제
        } else {
            redisTemplate.delete(key);  // modified=0이면 그냥 삭제
        }
    }
}

private void saveRegulation(RegulationMessage message) {
    // 1. Country 조회 또는 생성
    CountryEntity country = countryRepository.findByCountry(message.getCountry())
        .orElseGet(() -> countryRepository.save(
            CountryEntity.builder()
                .country(message.getCountry())
                .code(extractCountryCode(message.getCountry()))
                .build()
        ));

    // 2. ProductCategory 조회 또는 생성
    ProductCategoryEntity category = categoryRepository.findByProductCategory(message.getProductCategory())
        .orElseGet(() -> categoryRepository.save(
            ProductCategoryEntity.builder()
                .productCategory(message.getProductCategory())
                .build()
        ));

    // 3. Regulation 저장
    RegulationEntity regulation = RegulationEntity.builder()
        .country(country)
        .category(category)
        .title(message.getTitle())
        .original(message.getOriginal())
        .translation(message.getTranslation())
        .lastUpdate(LocalDate.now())
        .build();

    regulationRepository.save(regulation);

    // 4. AffectedProduct 저장
    for (AffectedProductMessage product : message.getAffectedProducts()) {
        AffectedProductEntity affectedProduct = AffectedProductEntity.builder()
            .regulation(regulation)
            .country(country)
            .name(product.getName())
            .beforePrice(product.getBeforePrice())
            .afterPrice(product.getAfterPrice())
            .build();

        affectedProductRepository.save(affectedProduct);
    }
}
```

---

## 주요 설계 결정사항

### 1. ProductCategory 동적 관리

**결정**: 관리자 페이지에서 동적 생성
**이유**:
- 산업별 상품 분류가 다름 (담배 vs 주류 vs 제과)
- 하드코딩 시 확장성 제한
- CRUD API 제공으로 유연성 확보

**구현**:
```java
// Admin API
POST /api/admin/categories
{
  "productCategory": "소주"
}

DELETE /api/admin/categories/{id}
```

---

### 2. AffectedProduct 정규화 구조

**결정**: 각 제품 = 1 row (정규화)
**고려했던 대안**: JSON 컬럼 저장 (비정규화)

**정규화 선택 이유**:
- ✅ 제품별 쿼리 가능 (`WHERE name = 'ESSE prime'`)
- ✅ 가격 변동 분석 용이
- ✅ 인덱스 활용 가능
- ✅ 데이터 무결성 보장

**JSON 컬럼 거부 이유**:
- ❌ 제품별 필터링 어려움
- ❌ 인덱스 불가능
- ❌ 쿼리 복잡도 증가

---

### 3. 가격 필드 String 저장

**결정**: `beforePrice VARCHAR(25)` - "2000KRW" 형태 저장
**이유**:
- 현재는 Parsing 불필요 (프론트에서 표시만)
- 향후 확장 시 통화 분리 가능 (`2000`, `KRW`)
- BigDecimal 변환 시 RoundingMode 이슈 회피

**향후 확장 계획**:
```java
// Option: 통화 분리 저장
@Column private BigDecimal beforePriceValue;  // 2000
@Column private String beforePriceCurrency;   // KRW
```

---

### 4. modified 플래그 처리

**결정**: DB 컬럼 없음, Redis 조건 플래그
**이유**:
- `modified=1` → DB 저장
- `modified=0` → 저장 안 함
- DB에 저장된 데이터 = 이미 변경 감지된 것
- 별도 컬럼 불필요

**프론트 처리**:
- `lastUpdate == today` → "변경 발생" 표시
- DB 조회만으로 충분

---

### 5. Strategic Report 캐싱 전략

**결정**: Redis 캐싱 (TTL: 24시간), MongoDB 영구 보관
**이유**:
- FastAPI 호출 비용 절감
- 같은 날짜 조회 시 재사용
- 불변 데이터 아님 (AI 모델 업데이트 가능)

**고려했던 대안**: DB 테이블 저장
**거부 이유**:
- ERD 복잡도 증가
- MongoDB에 이미 보관 중
- Spring Boot는 중계 역할만 수행

---

### 6. 날짜 비교 쿼리 전략

**결정**: BETWEEN과 < 비교 혼용
**이유**:
- Page 2-1 (범위 조회): `BETWEEN` 사용
- Page 2-2 (PREVIOUS 찾기): `< 비교 + LIMIT 1` 사용
- 각 상황에 최적화된 쿼리 적용

**성능 최적화**:
- 복합 인덱스 생성: `(country_id, last_update DESC)`
- 쿼리 실행 계획 검증: `EXPLAIN` 명령어

---

## 다음 단계

### 1. Entity 구현
- [x] ProductCategoryEntity 생성
- [x] AffectedProductEntity 생성
- [ ] RegulationEntity 수정
- [ ] CountryEntity 간소화
- [ ] 인덱스 어노테이션 추가

### 2. Repository 구현
- [ ] ProductCategoryRepository 생성
- [ ] AffectedProductRepository 생성
- [ ] RegulationRepository 쿼리 메서드 추가
  - `findByCountryAndDateRange()`
  - `findPreviousRegulation()`
  - `findLatestByCountry()`

### 3. DTO 재설계
- [ ] DashboardDTO 수정
- [ ] RegulationListDTO 생성
- [ ] RegulationComparisonDTO 생성
- [ ] StrategicReportDTO 생성
- [ ] AffectedProductDTO 생성

### 4. Service 로직 구현
- [ ] Redis Scheduler (modified=1 필터링)
- [ ] ProductCategory 동적 생성 로직
- [ ] Regulation 저장 로직 (Cascade)
- [ ] AffectedProduct percentage 계산
- [ ] Strategic Report 캐싱 로직

### 5. Controller 구현
- [ ] DashboardController 수정
- [ ] RegulationController 수정
- [ ] Admin API (ProductCategory CRUD)

### 6. 인덱스 적용
- [ ] Entity `@Index` 어노테이션 추가
- [ ] SQL Migration 스크립트 작성
- [ ] 쿼리 성능 검증 (EXPLAIN)

---

## 참고 문서
- [인덱스 전략 설계](./DATABASE_INDEX_STRATEGY.md)
- [HikariCP 설정](./HIKARICP_ELB_TIMEOUT_ISSUE.md)
- [Redis 통합 가이드](./REDIS_INTEGRATION_FIX.md)

**작성자** : 이정엽