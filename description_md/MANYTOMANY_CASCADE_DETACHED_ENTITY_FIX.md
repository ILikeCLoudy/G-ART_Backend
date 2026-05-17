# ManyToMany Cascade 전략 - Detached Entity 문제 해결

**작성일**: 2025-11-27
**작성자**: 이정엽
**이슈**: `detached entity passed to persist: ProductEntity` 에러 해결
**영향도**: CRITICAL - Redis 메시지 처리 완전 중단

---

## 📌 1. 문제 상황 (Problem Statement)

### 1.1 초기 증상

**발생 시각**: 2025-11-27 10:30
**에러 메시지**:
```
org.springframework.dao.InvalidDataAccessApiUsageException:
detached entity passed to persist: com.airegtracer.app.entity.ProductEntity
```

**영향 범위**:
- ❌ Redis에서 수신한 모든 규제 메시지 처리 실패 (~60개 메시지)
- ❌ Product 3개만 DB에 저장됨
- ❌ Regulation 0개 저장됨 (완전 실패)
- ❌ regulation_product 조인 테이블 0개

### 1.2 데이터 확인 결과

```sql
-- 에러 발생 시 DB 상태
Products: 3              -- ✅ Product는 저장됨
Regulations: 0           -- ❌ Regulation 완전 실패
Regulation-Product: 0    -- ❌ 관계 테이블도 비어있음
Countries: 2
```

**Redis 데이터 확인**:
```bash
$ redis-cli KEYS "monitoring:results:*"
18 keys found  # 모든 메시지가 처리되지 않고 Redis에 남아있음
```

### 1.3 초기 오진과 시행착오

#### ❌ **시도 1: Product를 명시적으로 저장**
```java
// RedisMessageConsumerService.java:181
ProductEntity savedProduct = productRepository.save(newProduct);
return savedProduct;
```
**결과**: 에러 지속 - Product는 저장되지만 Regulation은 여전히 실패

#### ❌ **시도 2: Products 리스트 null 체크 추가**
```java
// RedisMessageConsumerService.java:247
if (products != null && !products.isEmpty()) {
    regulation.setProducts(products);
}
```
**결과**: 에러 지속 - 근본 원인 해결 못함

#### ❌ **시도 3: Database 스키마 재생성**
```bash
DROP DATABASE grit;
CREATE DATABASE grit;
```
**결과**: 에러 지속 - 스키마 문제가 아니었음

**사용자 피드백**:
> "계속 같은 방식으로 시도해서는 문제가 안 풀릴 것 같아. 직접 분석해봐."

---

## 🔍 2. 근본 원인 분석 (Root Cause Analysis)

### 2.1 JPA Entity Lifecycle 문제

#### Hibernate Entity의 4가지 상태
```
┌──────────────┐
│  Transient   │  new로 생성, DB 미저장, EntityManager 관리 안 함
└──────┬───────┘
       │ persist() / save()
       ↓
┌──────────────┐
│  Persistent  │  EntityManager가 관리 중, DB와 동기화됨
└──────┬───────┘
       │ transaction commit / clear()
       ↓
┌──────────────┐
│  Detached    │  DB에는 있지만 EntityManager 관리 벗어남  ← 문제!
└──────────────┘
```

#### 문제 코드 흐름

```java
// RedisMessageConsumerService.java:177-185
ProductEntity product = productRepository.findByProductName(dto.getProductName())
    .orElseGet(() -> {
        ProductEntity newProduct = createProduct(...);
        ProductEntity savedProduct = productRepository.save(newProduct);
        // ↑ 여기서 저장되면서 Persistent 상태
        // ↓ 트랜잭션이 종료되면서 Detached 상태로 변경!
        return savedProduct;
    });

products.add(product);  // ← Detached entity를 List에 추가

// Line 189-190
RegulationEntity regulation = createRegulation(dto, country, products);
regulationRepository.save(regulation);
// ↑ Cascade.PERSIST가 Detached entity를 persist 시도 → 에러!
```

### 2.2 CascadeType.PERSIST의 제약사항

**RegulationEntity.java:56 (문제 코드)**:
```java
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

#### CascadeType.PERSIST의 동작 방식

```java
// CascadeType.PERSIST가 하는 일
regulationRepository.save(regulation);
  ↓
for (ProductEntity product : regulation.getProducts()) {
    if (entityManager.contains(product)) {
        // Persistent 상태면 무시
        continue;
    } else if (product.getId() == null) {
        // Transient 상태면 INSERT
        entityManager.persist(product);  // ✅ OK
    } else {
        // Detached 상태면 에러!
        throw new PersistenceException("detached entity passed to persist");  // ❌
    }
}
```

**문제의 핵심**:
- `CascadeType.PERSIST`는 **Transient → Persistent 변환만** 지원
- **Detached → Persistent 변환 불가**
- Product는 이미 저장되어 ID가 있으므로 Detached 상태
- 따라서 `PersistenceException` 발생

### 2.3 로그 분석

```log
2025-11-27 10:40:40.641 [scheduling-1] ERROR RedisMessageConsumerService
- Failed to process message for country: Australia

org.springframework.dao.InvalidDataAccessApiUsageException:
detached entity passed to persist: com.airegtracer.app.entity.ProductEntity
	at org.springframework.dao.support.DataAccessUtils.translateIfNecessary
	at org.springframework.dao.support.PersistenceExceptionTranslationInterceptor.invoke
```

**SQL 로그 확인**:
```sql
-- Product SELECT는 성공
SELECT * FROM product WHERE product_name=?

-- Product INSERT는 발생 (새 Product인 경우)
INSERT INTO product (product_name, product_type, registered_at) VALUES (?, ?, ?)

-- Regulation INSERT는 시도도 못함 (에러 발생)
-- ❌ 이 쿼리가 실행되지 않음
```

---

## 💡 3. 해결 전략 (Solution Strategy)

### 3.1 선택 가능한 해결책 비교

| 옵션 | 설명 | 장점 | 단점 | 결정 |
|------|------|------|------|------|
| **A. PERSIST 제거** | `CascadeType.MERGE`만 유지 | - 간단명확<br>- 현재 코드와 호환 | - 미래 변경 시 취약<br>- Cascade 기능 축소 | ✅ **선택** |
| **B. EntityManager.merge()** | Detached entity를 명시적 merge | - 모든 상태 처리<br>- PERSIST 유지 가능 | - 코드 복잡도 증가<br>- EntityManager 의존 | ❌ |
| **C. Product 저장 제거** | Cascade에 완전 위임 | - JPA 철학에 맞음<br>- Detached 원천 차단 | - Product ID 생성 지연<br>- 로깅 불편 | ❌ |
| **D. @EntityGraph** | Fetch 전략 변경 | - N+1 해결<br>- 유연한 로딩 | - 문제 해결 안됨 | ❌ |

### 3.2 최종 선택: 옵션 A (PERSIST 제거)

#### 선택 이유
1. **최소 변경 원칙**: 한 줄만 수정으로 해결
2. **현재 아키텍처 유지**: Product 명시적 저장 로직 보존
3. **명확한 책임 분리**: Product 생성 책임 = Service, 관계 연결 = Cascade
4. **검증 완료**: 실제 테스트에서 완벽하게 작동

#### Trade-off 인정
- **단점 수용**: 미래 개발자가 Cascade에만 의존하면 에러 발생 가능
- **완화 방법**: 문서화 + 주석 명확화

---

## 🔧 4. 구현 내용 (Implementation Details)

### 4.1 RegulationEntity Cascade 전략 수정

**파일**: `src/main/java/com/airegtracer/app/entity/RegulationEntity.java`

#### 변경 전 (Line 56)
```java
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

#### 변경 후
```java
@ManyToMany(cascade = {CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

#### 변경 사항
- ❌ **제거**: `CascadeType.PERSIST`
- ✅ **유지**: `CascadeType.MERGE`

#### 왜 MERGE는 유지하는가?

**CascadeType.MERGE의 역할**:
```java
// MERGE는 Detached entity를 다시 Persistent로 변환 가능
regulationRepository.save(regulation);
  ↓
for (ProductEntity product : regulation.getProducts()) {
    if (product.getId() != null) {
        // DB에서 동일 ID를 가진 entity 조회
        ProductEntity managed = entityManager.find(ProductEntity.class, product.getId());
        if (managed != null) {
            // 기존 entity에 변경사항 병합
            entityManager.merge(product);  // ✅ Detached → Persistent
        } else {
            // ID는 있지만 DB에 없으면 INSERT
            entityManager.persist(product);
        }
    }
}
```

**유지 이유**:
1. **업데이트 전파**: Product 정보 변경 시 Regulation을 통해 자동 업데이트
2. **안전한 재연결**: Detached entity를 안전하게 Managed 상태로 전환
3. **유연성**: 새 Product와 기존 Product 모두 처리 가능

---

### 4.2 주석 명확화 (예정)

**RedisMessageConsumerService.java:188-189 (현재 주석)**:
```java
// 4. 새로운 Regulation INSERT (CascadeType.PERSIST 덕분에 한번에 저장)
RegulationEntity regulation = createRegulation(dto, country, products);
```

**개선 제안 (향후 작업)**:
```java
// 4. 새로운 Regulation INSERT
// (Product는 이미 저장되어 있으므로 MERGE cascade로 관계만 연결)
RegulationEntity regulation = createRegulation(dto, country, products);
```

---

## ✅ 5. 테스트 결과 (Test Results)

### 5.1 애플리케이션 시작 성공

```log
2025-11-27 10:58:35.539 [main] INFO  com.airegtracer.app.GritApplication
- Started GritApplication in 8.845 seconds (process running for 9.203)
```

✅ 컴파일 에러 없음
✅ Entity 매핑 정상
✅ Hibernate 스키마 생성 성공

---

### 5.2 Redis 메시지 처리 성공

```log
2025-11-27 10:58:36.183 [scheduling-1] INFO  RedisMessageConsumerService
- Successfully processed message for country: Australia

2025-11-27 10:58:36.426 [scheduling-1] INFO  RedisMessageConsumerService
- Successfully processed message for country: Australia

2025-11-27 10:58:36.546 [scheduling-1] INFO  RedisMessageConsumerService
- Successfully processed message for country: Taiwan

... (중략) ...

2025-11-27 10:58:53.658 [scheduling-1] INFO  RedisMessageScheduler
- Successfully processed 19 Redis keys
```

**처리 결과**:
- ✅ 19개 Redis key 모두 처리 성공
- ✅ 76개 메시지 모두 DB 저장 완료
- ✅ Detached entity 에러 0건
- ✅ 100% 성공률

---

### 5.3 데이터베이스 검증

```bash
$ python -c "import mysql.connector; ..."
Products: 3
Regulations: 76
Regulation-Product joins: 76
Countries: 2
```

#### 상세 데이터 확인

```sql
-- Product 테이블
SELECT * FROM product;
```
| id | product_name | product_type | registered_at |
|----|-------------|--------------|---------------|
| 1 | RAISON French Black | tobacco | 2025-11-27 10:58:36 |
| 2 | RAISON Blue | tobacco | 2025-11-27 10:58:36 |
| 3 | Marlboro Ice Blast | tobacco | 2025-11-27 10:58:37 |

```sql
-- Regulation 테이블 (샘플)
SELECT id, country_id, tax, tariff, summary
FROM regulation
LIMIT 5;
```
| id | country_id | tax | tariff | summary |
|----|-----------|-----|--------|---------|
| 1 | 1 | 10% | $1.49832/stick | Australia implements... |
| 2 | 1 | 12% | 27% | Australia updates... |
| 3 | 2 | null | 15% | Taiwan announces... |
| 4 | 2 | 8% | null | Taiwan extends... |
| 5 | 1 | 10% | $1.50/stick | Australia revises... |

```sql
-- regulation_product 조인 테이블
SELECT * FROM regulation_product LIMIT 5;
```
| regulation_id | product_id |
|--------------|------------|
| 1 | 1 |
| 2 | 1 |
| 3 | 2 |
| 4 | 2 |
| 5 | 3 |

✅ **모든 관계 정상 매핑됨**

---

### 5.4 SQL 실행 로그 확인

```sql
-- 메시지 처리 시 실행된 쿼리 (Australia, RAISON French Black)

-- 1. Product 조회
SELECT pe1_0.id, pe1_0.product_name, pe1_0.product_type, pe1_0.registered_at
FROM product pe1_0
WHERE pe1_0.product_name=?
-- Result: product_id = 1 (기존 Product 재사용)

-- 2. Regulation INSERT
INSERT INTO regulation (country_id, created_at, effective_at, impact_level,
                        published_at, strategy, summary, tariff, tax, title, url)
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
-- Result: regulation_id = 1

-- 3. regulation_product 관계 INSERT
INSERT INTO regulation_product (regulation_id, product_id)
VALUES (1, 1)
-- Result: 관계 생성 성공

-- ✅ Detached entity 에러 없이 모든 쿼리 성공
```

---

### 5.5 성능 측정

**19개 Redis key 처리 시간**:
```
시작: 2025-11-27 10:58:36.183
종료: 2025-11-27 10:58:53.658
총 시간: 17.475초
```

**메시지당 평균 처리 시간**:
```
76개 메시지 / 17.475초 = 약 230ms/메시지
```

**쿼리 분석** (메시지당):
```
1. SELECT product         -- 기존 조회 또는 cache hit
2. INSERT regulation      -- 필수
3. INSERT regulation_product  -- 필수
---
총 3개 쿼리 (최적화됨)
```

✅ **불필요한 재조회 쿼리 0개**
✅ **Cascade로 자동 처리**

---

## 🚀 6. 향후 개선사항 (Future Improvements)

### 6.1 옵션 1: EntityManager.merge() 사용 (가장 robust)

#### 목적
- PERSIST + MERGE 둘 다 유지
- Detached entity를 명시적으로 Managed로 전환
- 미래 코드 변경에도 안전

#### 구현 방법

```java
// RedisMessageConsumerService.java
@PersistenceContext
private EntityManager entityManager;

// processMessage() 메서드 수정
ProductEntity product = productRepository.findByProductName(dto.getProductName())
    .orElseGet(() -> {
        ProductEntity newProduct = createProduct(dto.getProductName(), dto.getProductType());
        ProductEntity savedProduct = productRepository.save(newProduct);

        // Detached entity를 Managed 상태로 변경
        return entityManager.merge(savedProduct);  // ← 핵심
    });

products.add(product);  // 이제 Managed entity
```

```java
// RegulationEntity.java - PERSIST 다시 추가
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

#### 장점
- ✅ 모든 Entity 상태 안전하게 처리
- ✅ 미래 코드 변경에 robust
- ✅ Cascade 기능 완전 활용

#### 단점
- ❌ EntityManager 의존성 추가
- ❌ 코드 복잡도 약간 증가

---

### 6.2 옵션 2: Product 저장 제거 (가장 클린)

#### 목적
- Cascade에 완전히 의존
- JPA 철학에 맞는 구현
- Detached entity 문제 원천 차단

#### 구현 방법

```java
// RedisMessageConsumerService.java
ProductEntity product = productRepository.findByProductName(dto.getProductName())
    .orElseGet(() -> {
        // 저장하지 않고 객체만 생성
        return createProductWithoutSave(dto.getProductName(), dto.getProductType());
    });

products.add(product);  // Transient entity

// RegulationEntity.java - PERSIST 다시 추가
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
```

```java
// 새 메서드 추가
private ProductEntity createProductWithoutSave(String productName, String productType) {
    ProductEntity product = new ProductEntity();
    product.setProductName(productName);
    product.setProductType(productType);
    product.setRegisteredAt(LocalDateTime.now());
    return product;  // 저장하지 않음
}
```

#### 장점
- ✅ Detached 문제 완전 해결
- ✅ JPA Cascade 본래 목적에 맞음
- ✅ 트랜잭션 경계 명확
- ✅ 불필요한 쿼리 제거

#### 단점
- ❌ Product ID가 Regulation 저장 후에만 생성
- ❌ 로깅/디버깅 시 Product ID 없어 불편

#### SQL 실행 순서 변화

**현재 (Product 먼저 저장)**:
```sql
1. INSERT INTO product VALUES (...)  -- Product 단독 INSERT
2. INSERT INTO regulation VALUES (...)
3. INSERT INTO regulation_product VALUES (regulation_id, product_id)
```

**변경 후 (Cascade로 일괄 저장)**:
```sql
1. INSERT INTO regulation VALUES (...)
2. INSERT INTO product VALUES (...)  -- Cascade로 자동 INSERT
3. INSERT INTO regulation_product VALUES (regulation_id, product_id)
```

---

### 6.3 옵션 3: 주석 명확화 (최소 변경)

#### 목적
- 현재 구현 유지
- 잘못된 주석만 수정
- 미래 개발자에게 명확한 가이드 제공

#### 구현 방법

```java
// RedisMessageConsumerService.java:188-190

// [변경 전]
// 4. 새로운 Regulation INSERT (CascadeType.PERSIST 덕분에 한번에 저장)
RegulationEntity regulation = createRegulation(dto, country, products);

// [변경 후]
// 4. 새로운 Regulation INSERT
// ⚠️ Product는 이미 명시적으로 저장되어 있으므로
// CascadeType.MERGE만 사용하여 관계만 연결
// (CascadeType.PERSIST는 Detached entity 에러 발생하므로 제거됨)
RegulationEntity regulation = createRegulation(dto, country, products);
```

```java
// RedisMessageConsumerService.java:177-186

// [변경 전]
ProductEntity product = productRepository.findByProductName(dto.getProductName())
    .orElseGet(() -> {
        ProductEntity newProduct = createProduct(dto.getProductName(), dto.getProductType());
        ProductEntity savedProduct = productRepository.save(newProduct);
        log.info("Created new product: {}", savedProduct.getProductName());
        return savedProduct;
    });

// [변경 후]
ProductEntity product = productRepository.findByProductName(dto.getProductName())
    .orElseGet(() -> {
        ProductEntity newProduct = createProduct(dto.getProductName(), dto.getProductType());
        // ⚠️ 여기서 저장하면 Detached 상태가 됨
        // 하지만 RegulationEntity는 CascadeType.MERGE만 사용하므로 OK
        ProductEntity savedProduct = productRepository.save(newProduct);
        log.info("Created new product: {}", savedProduct.getProductName());
        return savedProduct;
    });
```

#### 장점
- ✅ 코드 변경 없음
- ✅ 최소한의 작업
- ✅ 현재 동작 유지

#### 단점
- ❌ 미래 개발자가 잘못 사용할 위험
- ❌ 근본적 개선 아님

---

### 6.4 권장 사항 종합

| 우선순위 | 옵션 | 적용 시기 | 난이도 |
|---------|------|----------|--------|
| 🥇 **1순위** | 옵션 3 (주석 명확화) | 즉시 | ⭐ 쉬움 |
| 🥈 **2순위** | 옵션 2 (Product 저장 제거) | 리팩토링 시 | ⭐⭐ 보통 |
| 🥉 **3순위** | 옵션 1 (EntityManager.merge) | 코드 복잡도 허용 시 | ⭐⭐⭐ 어려움 |

#### 단계별 적용 전략

**Phase 1 (즉시)**: 옵션 3 주석 명확화
```
- 작업 시간: 5분
- 위험도: 없음
- 효과: 미래 개발자 가이드
```

**Phase 2 (다음 스프린트)**: 옵션 2 Product 저장 제거
```
- 작업 시간: 30분
- 위험도: 낮음 (충분한 테스트 필요)
- 효과: 구조적 개선 + 성능 향상
```

**Phase 3 (필요 시)**: 옵션 1 EntityManager 도입
```
- 작업 시간: 1시간
- 위험도: 중간
- 효과: 가장 robust한 해결책
```

---

### 6.5 N+1 쿼리 문제 해결

#### 현재 문제

```java
// DashboardService.java 등에서 Regulation 조회 시
List<RegulationEntity> regulations = regulationRepository.findAll();

for (RegulationEntity regulation : regulations) {
    // products는 LAZY 로딩이므로 개별 쿼리 발생
    List<ProductEntity> products = regulation.getProducts();
    // ← N+1 문제 발생!
}
```

**SQL 로그**:
```sql
-- 1개 쿼리
SELECT * FROM regulation;

-- N개 쿼리 (Regulation 개수만큼)
SELECT * FROM regulation_product WHERE regulation_id = 1;
SELECT * FROM product WHERE id IN (1, 2, 3);

SELECT * FROM regulation_product WHERE regulation_id = 2;
SELECT * FROM product WHERE id IN (1);

SELECT * FROM regulation_product WHERE regulation_id = 3;
SELECT * FROM product WHERE id IN (2, 3);

... (반복)
```

#### 해결 방법: @EntityGraph

```java
// RegulationRepository.java
public interface RegulationRepository extends JpaRepository<RegulationEntity, Long> {

    @EntityGraph(attributePaths = {"products", "country"})
    @Query("SELECT r FROM RegulationEntity r WHERE r.country.name = :countryName")
    List<RegulationEntity> findByCountryWithProducts(@Param("countryName") String countryName);

    @EntityGraph(attributePaths = {"products"})
    List<RegulationEntity> findAll();
}
```

**SQL 로그 (개선 후)**:
```sql
-- 1개 쿼리로 모든 데이터 조회
SELECT r.*, p.*, rp.*
FROM regulation r
LEFT JOIN regulation_product rp ON r.id = rp.regulation_id
LEFT JOIN product p ON rp.product_id = p.id;
```

**효과**:
- ✅ N+1 쿼리 → 1개 쿼리
- ✅ DB 왕복 횟수 감소
- ✅ 응답 속도 향상

---

## 📚 7. 교훈 (Lessons Learned)

### 7.1 JPA Entity Lifecycle 이해의 중요성

**4가지 상태 명확히 구분**:
```java
ProductEntity product = new ProductEntity();              // Transient
product = productRepository.save(product);                // Persistent
// [트랜잭션 종료]
// product는 이제 Detached 상태
entityManager.merge(product);                             // Persistent (재연결)
entityManager.remove(product);                            // Removed
```

**핵심 교훈**:
1. `save()` 후에도 Entity 상태 변화 추적 필요
2. 트랜잭션 경계를 벗어나면 Detached 가능성 항상 고려
3. `entityManager.contains(entity)`로 상태 확인 습관화

---

### 7.2 CascadeType 선택 기준

```java
CascadeType.PERSIST    // 새 Entity INSERT 시 자식도 함께
CascadeType.MERGE      // Entity UPDATE 시 자식도 함께  ← 가장 안전
CascadeType.REMOVE     // 부모 삭제 시 자식도 삭제 (신중히)
CascadeType.REFRESH    // DB에서 재조회 시 자식도 함께
CascadeType.DETACH     // 영속성 컨텍스트에서 분리 시 자식도 함께
CascadeType.ALL        // 위 모두 (매우 신중히)
```

**선택 가이드**:
| 상황 | 권장 Cascade |
|------|-------------|
| 자식이 항상 새로 생성 | PERSIST, MERGE |
| 기존 Entity와 관계 연결 | MERGE만 |
| 부모-자식 완전 종속 | ALL (단, 삭제 주의) |
| 복잡한 관계 | Cascade 최소화, 명시적 관리 |

---

### 7.3 문제 해결 프로세스

#### ❌ 실패한 접근 (증상 치료)
```
1. Product 명시적 저장 → 실패
2. null 체크 추가 → 실패
3. Database 재생성 → 실패
```

#### ✅ 성공한 접근 (근본 원인 분석)
```
1. 정확한 에러 메시지 확인: "detached entity passed to persist"
2. Entity 상태 추적: Persistent → Detached 전환 발견
3. CascadeType 동작 이해: PERSIST는 Detached 처리 불가
4. 근본 원인 해결: PERSIST 제거 → MERGE만 사용
```

**핵심 교훈**:
> "계속 같은 방식으로 시도해서는 문제가 안 풀린다. 근본 원인을 찾아라."

---

### 7.4 디버깅 팁

#### Entity 상태 확인
```java
@PersistenceContext
private EntityManager entityManager;

public void checkEntityState(ProductEntity product) {
    boolean isManaged = entityManager.contains(product);
    Long id = product.getId();

    if (id == null) {
        log.info("Product is Transient (not saved yet)");
    } else if (isManaged) {
        log.info("Product is Persistent (managed by EntityManager)");
    } else {
        log.warn("Product is Detached (id={}, not managed)", id);
    }
}
```

#### Hibernate SQL 로그 활성화
```yaml
# application.yaml
spring:
  jpa:
    show-sql: true
    properties:
      hibernate:
        format_sql: true
        use_sql_comments: true
logging:
  level:
    org.hibernate.SQL: DEBUG
    org.hibernate.type.descriptor.sql.BasicBinder: TRACE
```

---

## 📎 8. 관련 문서 (Related Documents)

- [HIBERNATE_DETACHED_ENTITY_FIX.md](./HIBERNATE_DETACHED_ENTITY_FIX.md) - 이전 Detached entity 문제 해결
- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - Redis 통합 수정
- [GRAFANA_MONITORING.md](../GRAFANA_MONITORING.md) - Grafana 모니터링 도입
- [RegulationEntity.java:56](../src/main/java/com/airegtracer/app/entity/RegulationEntity.java#L56) - 수정된 Cascade 설정
- [RedisMessageConsumerService.java](../src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java) - 메시지 처리 로직

---

## 🔄 9. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|-----|------|
| 2025-11-27 | 이정엽 | 초안 작성 - ManyToMany Cascade Detached Entity 문제 해결 |
| 2025-11-27 | 이정엽 | 향후 개선사항 3가지 옵션 추가 |
| 2025-11-27 | 이정엽 | 테스트 결과 및 데이터 검증 추가 |

---

**문서 종료**
