# Database Index Strategy - 인덱스 설계 전략

## 목차
1. [개요](#개요)
2. [쿼리 패턴 분석](#쿼리-패턴-분석)
3. [인덱스 설계](#인덱스-설계)
4. [인덱스 우선순위](#인덱스-우선순위)
5. [적용 방법](#적용-방법)
6. [성능 영향 분석](#성능-영향-분석)
7. [모니터링 및 검증](#모니터링-및-검증)

---

## 개요

### 목적
- 쿼리 성능 최적화
- 응답 시간 단축
- 데이터베이스 부하 감소

### 설계 원칙
1. **쿼리 패턴 기반 설계**: 실제 사용되는 쿼리 분석 후 인덱스 생성
2. **복합 인덱스 우선**: 여러 컬럼을 조합한 쿼리가 많음
3. **카디널리티 고려**: 선택도가 높은 컬럼 우선 배치
4. **정렬 최적화**: `ORDER BY` 절을 인덱스로 커버
5. **최소 필요 원칙**: 과도한 인덱스는 INSERT 성능 저하

### 대상 테이블
- **Regulation**: 핵심 테이블, 쿼리 빈도 높음
- **AffectedProduct**: JOIN 빈도 높음
- **Country**: 외래키 조회 빈도 높음
- **ProductCategory**: 필터링 조건으로 사용

---

## 쿼리 패턴 분석

### Page 1 - Dashboard

#### 쿼리 1: 최근 업데이트 조회
```sql
-- 전체 국가, 날짜 내림차순, 상위 20개
SELECT * FROM regulation
ORDER BY last_update DESC
LIMIT 20;
```

**필요 인덱스**: `last_update DESC`

---

#### 쿼리 2: 특정 날짜의 변경사항
```sql
-- 당일 변경된 규제 조회
SELECT * FROM regulation
WHERE last_update = '2025-12-05';
```

**필요 인덱스**: `last_update`

---

#### 쿼리 3: 국가별 최신 Regulation
```sql
-- 각 국가의 가장 최신 규제
SELECT r1.*
FROM regulation r1
WHERE r1.last_update = (
    SELECT MAX(r2.last_update)
    FROM regulation r2
    WHERE r2.country_id = r1.country_id
);
```

**필요 인덱스**: `country_id, last_update`

---

### Page 2-1 - Regulation List

#### 쿼리 4: 특정 국가의 날짜 범위 조회
```sql
-- 호주의 11/10 ~ 12/5 범위 규제
SELECT * FROM regulation
WHERE country_id = 1
  AND last_update BETWEEN '2025-11-10' AND '2025-12-05'
ORDER BY last_update DESC;
```

**필요 인덱스**: `country_id, last_update DESC` (복합)

**인덱스 활용**:
1. `country_id`로 필터링 (카디널리티 낮음, 먼저 필터링)
2. `last_update BETWEEN` 범위 검색
3. `ORDER BY last_update DESC` → 인덱스 스캔으로 정렬 생략

---

### Page 2-2 - Previous Regulation

#### 쿼리 5: 특정 국가의 이전 버전 찾기
```sql
-- 12/5 규제의 바로 직전 규제
SELECT * FROM regulation
WHERE country_id = 1
  AND last_update < '2025-12-05'
ORDER BY last_update DESC
LIMIT 1;
```

**필요 인덱스**: `country_id, last_update DESC` (복합)

**쿼리 4와 동일한 인덱스 사용**

---

### AffectedProduct 조회

#### 쿼리 6: 특정 Regulation의 영향 받는 제품
```sql
-- Regulation ID = 123의 제품 목록
SELECT * FROM affected_product
WHERE regulation_id = 123;
```

**필요 인덱스**: `regulation_id`

---

#### 쿼리 7: 특정 국가의 영향 받는 제품
```sql
-- 호주의 모든 영향 받는 제품
SELECT * FROM affected_product
WHERE country_id = 1;
```

**필요 인덱스**: `country_id`

---

### 카테고리 필터링

#### 쿼리 8: 특정 카테고리의 규제
```sql
-- "연초" 카테고리의 모든 규제
SELECT * FROM regulation
WHERE category_id = 1
ORDER BY last_update DESC;
```

**필요 인덱스**: `category_id`

---

#### 쿼리 9: 국가 + 카테고리 + 날짜 조합
```sql
-- 호주의 연초 규제, 11/10 ~ 12/5 범위
SELECT * FROM regulation
WHERE country_id = 1
  AND category_id = 1
  AND last_update BETWEEN '2025-11-10' AND '2025-12-05'
ORDER BY last_update DESC;
```

**필요 인덱스**: `country_id, category_id, last_update DESC` (복합)

**선택적 인덱스** (초기엔 생략 가능)

---

## 인덱스 설계

### Regulation 테이블

#### 인덱스 1: 국가 + 날짜 복합 (필수 ⭐⭐⭐)

```sql
CREATE INDEX idx_regulation_country_date
ON regulation(country_id, last_update DESC);
```

**커버하는 쿼리**:
- ✅ 쿼리 3: 국가별 최신 Regulation
- ✅ 쿼리 4: 날짜 범위 조회
- ✅ 쿼리 5: PREVIOUS 찾기

**인덱스 구조**:
```
country_id | last_update (DESC)
-----------+-------------------
    1      | 2025-12-05
    1      | 2025-12-04
    1      | 2025-11-26
    2      | 2025-12-05
    2      | 2025-11-20
```

**장점**:
- 국가 필터링 + 날짜 정렬 동시 최적화
- `ORDER BY last_update DESC` 별도 정렬 불필요
- BETWEEN 범위 검색 효율적

**컬럼 순서 이유**:
1. `country_id` 먼저: 카디널리티 낮음 (국가 수 제한적)
2. `last_update` 나중: 범위 검색 + 정렬

---

#### 인덱스 2: 날짜 단독 (권장 ⭐⭐)

```sql
CREATE INDEX idx_regulation_date
ON regulation(last_update DESC);
```

**커버하는 쿼리**:
- ✅ 쿼리 1: 최근 업데이트 조회
- ✅ 쿼리 2: 특정 날짜 변경사항

**사용 시나리오**:
- Dashboard에서 **전체 국가** 최신 규제 조회
- 국가 필터 없이 날짜만으로 조회

**인덱스 1과의 차이**:
- 인덱스 1: `country_id` 필터 필수
- 인덱스 2: 국가 필터 없이 날짜만 사용

---

#### 인덱스 3: 카테고리 (권장 ⭐)

```sql
CREATE INDEX idx_regulation_category
ON regulation(category_id);
```

**커버하는 쿼리**:
- ✅ 쿼리 8: 카테고리별 규제 조회

**사용 시나리오**:
- "연초" 카테고리만 필터링
- 향후 카테고리별 대시보드 기능

---

#### 인덱스 4: 국가 + 카테고리 + 날짜 (선택 ⚠️)

```sql
CREATE INDEX idx_regulation_country_category_date
ON regulation(country_id, category_id, last_update DESC);
```

**커버하는 쿼리**:
- ✅ 쿼리 9: 국가 + 카테고리 + 날짜 조합

**장점**:
- 복합 필터링 최적화

**단점**:
- ❌ 인덱스 크기 증가 (디스크 공간)
- ❌ INSERT 성능 저하
- ❌ 사용 빈도 낮을 가능성

**결정**: **초기엔 생략**, 성능 이슈 발생 시 추가

---

### AffectedProduct 테이블

#### 인덱스 1: Regulation 외래키 (필수 ⭐⭐⭐)

```sql
CREATE INDEX idx_affected_product_regulation
ON affected_product(regulation_id);
```

**커버하는 쿼리**:
- ✅ 쿼리 6: 특정 Regulation의 제품 목록

**사용 시나리오**:
- Page 2-1에서 Regulation 표시 시 함께 조회
- 1:N 관계 (1 Regulation → 여러 AffectedProduct)

---

#### 인덱스 2: Country 외래키 (권장 ⭐⭐)

```sql
CREATE INDEX idx_affected_product_country
ON affected_product(country_id);
```

**커버하는 쿼리**:
- ✅ 쿼리 7: 특정 국가의 제품 목록

**사용 시나리오**:
- 국가별 영향 분석
- 통계 집계

---

#### 인덱스 3: Regulation + Country 복합 (선택 ⚠️)

```sql
CREATE INDEX idx_affected_product_regulation_country
ON affected_product(regulation_id, country_id);
```

**사용 시나리오**:
- Regulation + Country 동시 필터링
- 현재는 필요성 낮음 (인덱스 1, 2로 충분)

**결정**: **초기엔 생략**

---

### Country 테이블

#### 인덱스 1: 국가명 UNIQUE (필수 ⭐⭐⭐)

```sql
CREATE UNIQUE INDEX idx_country_name
ON country(country);
```

**역할**:
- UNIQUE 제약조건 (중복 국가명 방지)
- API 조회 최적화 (`WHERE country = 'Australia'`)

**사용 시나리오**:
- `/api/regulations/Australia` API 호출 시

---

#### 인덱스 2: 국가 코드 (권장 ⭐)

```sql
CREATE INDEX idx_country_code
ON country(code);
```

**사용 시나리오**:
- ISO 코드 기반 조회 (`WHERE code = 'AU'`)
- 향후 확장 대비

---

### ProductCategory 테이블

#### 인덱스 1: 카테고리명 UNIQUE (필수 ⭐⭐⭐)

```sql
CREATE UNIQUE INDEX idx_product_category_name
ON product_category(product_category);
```

**역할**:
- UNIQUE 제약조건 (중복 카테고리 방지)
- Redis 데이터 매핑 시 조회

**사용 시나리오**:
- `WHERE product_category = 'tobacco'`

---

## 인덱스 우선순위

### Tier 1 - 필수 (즉시 생성) ⭐⭐⭐

**배포 전 반드시 적용**

```sql
-- Regulation
CREATE INDEX idx_regulation_country_date
ON regulation(country_id, last_update DESC);

CREATE INDEX idx_regulation_date
ON regulation(last_update DESC);

-- AffectedProduct
CREATE INDEX idx_affected_product_regulation
ON affected_product(regulation_id);

-- Country
CREATE UNIQUE INDEX idx_country_name
ON country(country);

-- ProductCategory
CREATE UNIQUE INDEX idx_product_category_name
ON product_category(product_category);
```

**적용 시점**: Entity 생성 직후

---

### Tier 2 - 권장 (초기 데이터 입력 후) ⭐⭐

**데이터 쌓인 후 추가**

```sql
-- Regulation
CREATE INDEX idx_regulation_category
ON regulation(category_id);

-- AffectedProduct
CREATE INDEX idx_affected_product_country
ON affected_product(country_id);

-- Country
CREATE INDEX idx_country_code
ON country(code);
```

**적용 시점**: 1주일 운영 후

---

### Tier 3 - 선택 (성능 이슈 발생 시) ⭐

**필요 시에만 추가**

```sql
-- Regulation
CREATE INDEX idx_regulation_country_category_date
ON regulation(country_id, category_id, last_update DESC);

-- AffectedProduct
CREATE INDEX idx_affected_product_regulation_country
ON affected_product(regulation_id, country_id);
```

**적용 시점**: Grafana 모니터링에서 느린 쿼리 감지 시

---

## 적용 방법

### 방법 A: JPA @Index 어노테이션 (권장)

#### RegulationEntity

```java
@Entity
@Table(name = "regulation", indexes = {
    @Index(name = "idx_regulation_country_date",
           columnList = "country_id, last_update"),
    @Index(name = "idx_regulation_date",
           columnList = "last_update"),
    @Index(name = "idx_regulation_category",
           columnList = "category_id")
})
public class RegulationEntity {
    // ...
}
```

**주의**: JPA `@Index`는 `DESC` 키워드 미지원
- MariaDB는 실행 시 `ASC/DESC` 자동 추론
- 정렬 성능은 유지됨

---

#### AffectedProductEntity

```java
@Entity
@Table(name = "affected_product", indexes = {
    @Index(name = "idx_affected_product_regulation",
           columnList = "regulation_id"),
    @Index(name = "idx_affected_product_country",
           columnList = "country_id")
})
public class AffectedProductEntity {
    // ...
}
```

---

#### CountryEntity

```java
@Entity
@Table(name = "country", indexes = {
    @Index(name = "idx_country_code",
           columnList = "code")
})
public class CountryEntity {
    @Column(unique = true, length = 36)
    private String country;  // UNIQUE 인덱스 자동 생성
    // ...
}
```

---

#### ProductCategoryEntity

```java
@Entity
@Table(name = "product_category")
public class ProductCategoryEntity {
    @Column(unique = true, nullable = false, length = 100)
    private String productCategory;  // UNIQUE 인덱스 자동 생성
    // ...
}
```

---

### 방법 B: SQL Migration 스크립트 (프로덕션 권장)

**파일**: `src/main/resources/db/migration/V2__add_indexes.sql`

```sql
-- ============================================
-- Tier 1 인덱스 (필수)
-- ============================================

-- Regulation 테이블
CREATE INDEX idx_regulation_country_date
ON regulation(country_id, last_update DESC);

CREATE INDEX idx_regulation_date
ON regulation(last_update DESC);

-- AffectedProduct 테이블
CREATE INDEX idx_affected_product_regulation
ON affected_product(regulation_id);

-- Country 테이블
CREATE UNIQUE INDEX idx_country_name
ON country(country);

-- ProductCategory 테이블
CREATE UNIQUE INDEX idx_product_category_name
ON product_category(product_category);


-- ============================================
-- Tier 2 인덱스 (권장)
-- ============================================

-- Regulation 테이블
CREATE INDEX idx_regulation_category
ON regulation(category_id);

-- AffectedProduct 테이블
CREATE INDEX idx_affected_product_country
ON affected_product(country_id);

-- Country 테이블
CREATE INDEX idx_country_code
ON country(code);


-- ============================================
-- Tier 3 인덱스 (선택)
-- 성능 이슈 발생 시 주석 해제
-- ============================================

-- CREATE INDEX idx_regulation_country_category_date
-- ON regulation(country_id, category_id, last_update DESC);

-- CREATE INDEX idx_affected_product_regulation_country
-- ON affected_product(regulation_id, country_id);
```

**적용 방법**:
1. **Flyway/Liquibase** 사용 시 → 자동 적용
2. **수동 적용** → MariaDB 콘솔에서 실행

---

### 적용 확인

```sql
-- 테이블의 모든 인덱스 확인
SHOW INDEX FROM regulation;

-- 출력 예시:
+------------+------------+--------------------------------+
| Table      | Key_name   | Column_name                    |
+------------+------------+--------------------------------+
| regulation | PRIMARY    | id                             |
| regulation | idx_regulation_country_date | country_id   |
| regulation | idx_regulation_country_date | last_update  |
| regulation | idx_regulation_date         | last_update  |
+------------+------------+--------------------------------+
```

---

## 성능 영향 분석

### 장점

#### 1. 조회 속도 향상 ⚡

**Before (인덱스 없음)**:
```sql
EXPLAIN SELECT * FROM regulation
WHERE country_id = 1 AND last_update BETWEEN '2025-11-10' AND '2025-12-05';

+------+------+-------+---------+
| type | rows | key   | Extra   |
+------+------+-------+---------+
| ALL  | 50000| NULL  | Using where; Using filesort |
+------+------+-------+---------+
```
- **Full Table Scan**: 전체 50,000 rows 스캔
- **Using filesort**: 별도 정렬 작업 필요

**After (인덱스 적용)**:
```sql
+------+------+--------------------------------+---------+
| type | rows | key                            | Extra   |
+------+------+--------------------------------+---------+
| range|   15 | idx_regulation_country_date    | Using index |
+------+------+--------------------------------+---------+
```
- **Index Range Scan**: 15 rows만 스캔
- **Using index**: 인덱스만으로 해결 (커버링 인덱스)
- **정렬 생략**: `ORDER BY` 별도 작업 불필요

**성능 향상**:
- 스캔 rows: 예상 (50,000) → (15) (99.97% 감소)
- 응답 시간: ~500ms → ~10ms (98% 단축)

---

#### 2. 정렬 최적화 📊

**ORDER BY 절 최적화**:
```sql
-- 인덱스가 이미 DESC 정렬되어 있음
SELECT * FROM regulation
WHERE country_id = 1
ORDER BY last_update DESC;

-- 별도 정렬 작업 불필요 (Using index)
```

**정렬 비용 절감**:
- 메모리 정렬 작업 생략
- CPU 사용률 감소

---

#### 3. 커버링 인덱스 가능 📦

**커버링 인덱스**: 쿼리가 인덱스만으로 해결

```sql
-- 인덱스: (country_id, last_update)
SELECT country_id, last_update FROM regulation
WHERE country_id = 1;

-- 테이블 접근 없이 인덱스만 스캔 (Extra: Using index)
```

**장점**:
- 디스크 I/O 최소화
- 응답 시간 단축

---

### 단점

#### 1. 저장 공간 증가 💾

**인덱스 크기**:
- 테이블 크기의 약 **10~30%**
- Regulation 100,000 건 → 인덱스 약 30MB

**계산 예시**:
```
Regulation 테이블: 100MB
인덱스 5개: 30MB
총 크기: 130MB
```

**영향**:
- 디스크 공간 여유 있으면 문제 없음
- 클라우드 스토리지 비용 소폭 증가

---

#### 2. INSERT/UPDATE 속도 저하 ⏱️

**INSERT 시 인덱스 업데이트**:
```sql
-- 1개 Regulation INSERT 시
-- 1. 테이블에 row 추가
-- 2. 인덱스 5개 모두 업데이트
```

**성능 저하**:
- 인덱스 없음: INSERT 1ms
- 인덱스 5개: INSERT 3~5ms

**우리 시스템 영향**:
- ✅ **배치 작업** (1일 1회 대량 INSERT)
- ✅ 실시간 INSERT 거의 없음
- ✅ **영향 미미**

---

#### 3. 메모리 사용 증가 🧠

**인덱스 캐싱**:
- InnoDB는 인덱스를 메모리에 캐싱
- Buffer Pool 공간 사용

**우리 시스템**:
- HikariCP 10개 연결
- 메모리 여유 있음
- **문제 없음**

---

## 모니터링 및 검증

### 1. 인덱스 사용 확인

#### EXPLAIN 명령어

```sql
EXPLAIN SELECT * FROM regulation
WHERE country_id = 1
  AND last_update BETWEEN '2025-11-10' AND '2025-12-05';
```

**출력 분석**:

| 필드 | 값 | 의미 |
|------|-----|------|
| `type` | `ref` 또는 `range` | ✅ 인덱스 사용 중 |
| `type` | `ALL` | ❌ Full Table Scan |
| `key` | `idx_regulation_country_date` | ✅ 사용된 인덱스 |
| `key` | `NULL` | ❌ 인덱스 미사용 |
| `rows` | `15` | 스캔된 rows 수 (적을수록 좋음) |
| `Extra` | `Using index` | ✅ 커버링 인덱스 |
| `Extra` | `Using filesort` | ⚠️ 별도 정렬 작업 (개선 필요) |

**Good Example**:
```
+----+-------+--------------------------------+------+---------+
| id | type  | key                            | rows | Extra   |
+----+-------+--------------------------------+------+---------+
|  1 | range | idx_regulation_country_date    |   15 | Using index |
+----+-------+--------------------------------+------+---------+
```

**Bad Example**:
```
+----+------+------+-------+---------+
| id | type | key  | rows  | Extra   |
+----+------+------+-------+---------+
|  1 | ALL  | NULL | 50000 | Using where; Using filesort |
+----+------+------+-------+---------+
```

---

### 2. 사용되지 않는 인덱스 확인

#### MariaDB 10.5+

```sql
SELECT * FROM sys.schema_unused_indexes
WHERE object_schema = 'grit';
```

**결과**:
- 한 번도 사용되지 않은 인덱스 목록
- 제거 후보 식별

**조치**:
```sql
-- 사용되지 않는 인덱스 제거
DROP INDEX idx_unused_index ON regulation;
```

---

### 3. 느린 쿼리 로그 분석

#### MariaDB 설정

```sql
-- 느린 쿼리 로그 활성화
SET GLOBAL slow_query_log = 'ON';
SET GLOBAL long_query_time = 1;  -- 1초 이상 쿼리 기록
```

#### 로그 확인

```bash
# 느린 쿼리 로그 위치
/var/log/mysql/slow-query.log

# 로그 분석
grep "Query_time" slow-query.log | sort -k2 -nr | head -10
```

**결과**:
```
Query_time: 3.456789  SELECT * FROM regulation WHERE ...
Query_time: 2.123456  SELECT * FROM affected_product WHERE ...
```

**조치**:
- 해당 쿼리에 인덱스 추가
- `EXPLAIN` 명령어로 검증

---

### 4. Prometheus/Grafana 모니터링

#### Metrics 수집

```yaml
# Prometheus Exporter
mysqld_exporter:
  metrics:
    - mysql_global_status_slow_queries
    - mysql_info_schema_query_response_time
```

#### Grafana Dashboard

**패널 1: 쿼리 응답 시간**
```promql
rate(mysql_info_schema_query_response_time_seconds_sum[5m])
```

**패널 2: 느린 쿼리 수**
```promql
rate(mysql_global_status_slow_queries[5m])
```

**알림 설정**:
```yaml
alert: SlowQueryDetected
expr: rate(mysql_global_status_slow_queries[5m]) > 10
labels:
  severity: warning
annotations:
  summary: "느린 쿼리 감지: 5분간 10개 이상"
```

---

### 5. 인덱스 효율성 분석

#### 인덱스 통계 확인

```sql
-- 인덱스 카디널리티 (선택도)
SHOW INDEX FROM regulation;

+------------+--------------------------------+-------------+--------------+
| Table      | Key_name                       | Cardinality | Column_name  |
+------------+--------------------------------+-------------+--------------+
| regulation | idx_regulation_country_date    |      50000  | country_id   |
| regulation | idx_regulation_country_date    |      80000  | last_update  |
+------------+--------------------------------+-------------+--------------+
```

**Cardinality 해석**:
- **높을수록 좋음** (선택도 높음)
- `last_update`: 80,000 → 날짜가 다양함 (좋음)
- `country_id`: 50,000 → 국가별 데이터 균등 분포

---

#### 인덱스 통계 업데이트

```sql
-- 인덱스 통계 재계산
ANALYZE TABLE regulation;

-- 결과:
+-----------------------+---------+----------+----------+
| Table                 | Op      | Msg_type | Msg_text |
+-----------------------+---------+----------+----------+
| grit.regulation       | analyze | status   | OK       |
+-----------------------+---------+----------+----------+
```

**실행 시점**:
- 대량 INSERT 후
- 데이터 분포 변경 시

---

## 인덱스 유지보수

### 1. 정기 점검 (월 1회)

```sql
-- 1. 인덱스 사용 현황 확인
SELECT * FROM sys.schema_unused_indexes WHERE object_schema = 'grit';

-- 2. 인덱스 통계 업데이트
ANALYZE TABLE regulation;
ANALYZE TABLE affected_product;

-- 3. 테이블 최적화
OPTIMIZE TABLE regulation;
```

---

### 2. 인덱스 추가 절차

```sql
-- 1. 쿼리 실행 계획 확인 (인덱스 없이)
EXPLAIN SELECT * FROM regulation WHERE category_id = 1;

-- 2. 인덱스 추가
CREATE INDEX idx_regulation_category ON regulation(category_id);

-- 3. 다시 실행 계획 확인 (인덱스 적용 후)
EXPLAIN SELECT * FROM regulation WHERE category_id = 1;

-- 4. 성능 비교
-- Before: type=ALL, rows=50000
-- After: type=ref, rows=500
```

---

### 3. 인덱스 제거 절차

```sql
-- 1. 사용되지 않는 인덱스 확인
SELECT * FROM sys.schema_unused_indexes;

-- 2. 인덱스 제거
DROP INDEX idx_unused_index ON regulation;

-- 3. 영향도 확인 (1주일 모니터링)
-- - 쿼리 응답 시간 변화 없음 → 제거 성공
-- - 응답 시간 증가 → 인덱스 재생성
```

---

## 체크리스트

### 인덱스 적용 전

- [ ] 쿼리 패턴 분석 완료
- [ ] EXPLAIN 명령어로 현재 성능 측정
- [ ] 인덱스 설계 문서 작성
- [ ] 복합 인덱스 컬럼 순서 결정

### 인덱스 적용

- [ ] Tier 1 인덱스 생성 (필수)
- [ ] Entity `@Index` 어노테이션 추가
- [ ] SQL Migration 스크립트 작성
- [ ] `ddl-auto: update` 또는 수동 실행

### 인덱스 검증

- [ ] `SHOW INDEX` 명령어로 생성 확인
- [ ] EXPLAIN으로 인덱스 사용 확인
- [ ] 쿼리 응답 시간 측정 (Before/After)
- [ ] Grafana에서 성능 모니터링 설정

### 운영 모니터링

- [ ] 느린 쿼리 로그 활성화
- [ ] Prometheus/Grafana 대시보드 구성
- [ ] 월 1회 인덱스 통계 업데이트
- [ ] 사용되지 않는 인덱스 제거

---

## 요약

### 핵심 인덱스 (반드시 적용)

```sql
-- Regulation
CREATE INDEX idx_regulation_country_date ON regulation(country_id, last_update DESC);
CREATE INDEX idx_regulation_date ON regulation(last_update DESC);

-- AffectedProduct
CREATE INDEX idx_affected_product_regulation ON affected_product(regulation_id);

-- Country
CREATE UNIQUE INDEX idx_country_name ON country(country);

-- ProductCategory
CREATE UNIQUE INDEX idx_product_category_name ON product_category(product_category);
```

### 성능 개선 효과

- **조회 속도**: 98% 단축 (500ms → 10ms)
- **스캔 rows**: 99.97% 감소 (50,000 → 15)
- **정렬 작업**: 생략 (Using index)
- **INSERT 영향**: 미미 (배치 작업 중심)

### 모니터링 도구

- EXPLAIN 명령어
- 느린 쿼리 로그
- Prometheus/Grafana
- sys.schema_unused_indexes

### 다음 단계

1. Entity에 `@Index` 어노테이션 추가
2. SQL Migration 스크립트 작성
3. 인덱스 적용 후 EXPLAIN 검증
4. Grafana 대시보드 구성

---

## 참고 문서
- [Refactoring Strategy](./REFACTORING_STRATEGY_2025_12.md)
- [MySQL Index 최적화 가이드](https://MySQL.com/kb/en/optimization-and-indexes/)

**작성자** : 이정엽