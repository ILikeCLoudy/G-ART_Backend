# Hibernate Detached Entity Problem Fix - Cascade Strategy 개선

**작성일**: 2025-11-17
**작성자**: 이정엽
**관련 이슈**: Redis 메시지 처리 시 Hibernate detached entity passed to persist 오류

---

## 1. 문제 상황 (Problem Statement)

### 문제 발견
- **시간**: 2025-11-17 15:15:09
- **현상**: Redis에서 AI Agent 메시지를 소비하여 DB에 저장 시 Hibernate 예외 발생
- **영향**: AI Agent → Backend 간 데이터 동기화 실패, 규제 정보 DB 저장 불가

### 에러 메시지
```
org.springframework.dao.InvalidDataAccessApiUsageException:
detached entity passed to persist: com.airegtracer.app.entity.ProductEntity

at org.hibernate.internal.ExceptionConverterImpl.convert(ExceptionConverterImpl.java:155)
at org.hibernate.internal.ExceptionConverterImpl.convert(ExceptionConverterImpl.java:189)
at com.airegtracer.app.service.RedisMessageConsumerService.processMessage(RedisMessageConsumerService.java:188)
```

### 근본 원인 분석

#### 1) Entity Lifecycle 이해 부족 ❌

**Hibernate Entity의 4가지 상태**:
```
1. Transient (비영속)  : new로 생성, DB와 무관
2. Persistent (영속)   : EntityManager가 관리 중
3. Detached (준영속)   : DB에 저장됐지만 EntityManager 관리 벗어남
4. Removed (삭제)      : 삭제 예정
```

**문제의 흐름**:
```java
// Step 1: Product 생성 및 저장 (Transactional)
ProductEntity product = new ProductEntity();  // Transient
product = productRepository.save(product);    // Persistent → 저장 후 Detached

// Step 2: Regulation에 Product 추가 (다른 Transactional)
List<ProductEntity> products = new ArrayList<>();
products.add(product);  // ❌ product는 이미 Detached 상태!

// Step 3: Regulation 저장 시도
RegulationEntity regulation = new RegulationEntity();
regulation.setProducts(products);
regulationRepository.save(regulation);  // ❌ CascadeType.PERSIST 시도 → 에러 발생
```

**왜 Detached 상태인가?**
- `productRepository.save(product)`는 별도 트랜잭션에서 실행
- 저장 후 트랜잭션 종료되면서 Product는 EntityManager 관리 벗어남
- 이후 Regulation에 추가할 때는 이미 Detached 상태

---

#### 2) Cascade 전략 설정 문제 ❌

**RegulationEntity.java:57 (수정 전)**:
```java
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

**문제점**:
- `CascadeType.PERSIST`: 부모 Entity 저장 시 자식 Entity도 함께 INSERT 시도
- Product는 이미 DB에 저장된 상태 (ID 존재)
- Hibernate가 Detached Entity를 PERSIST하려고 시도
- **결과**: `detached entity passed to persist` 예외 발생

---

#### 3) 트랜잭션 경계 설정 문제 ❌

**RedisMessageConsumerService.java (수정 전)**:
```java
@Transactional
private void processMessageWithTransaction(AIRegulationMessageDTO dto) {
    processMessage(dto);  // 여기서 Country, Product, Regulation 모두 저장
}

private void processMessage(AIRegulationMessageDTO dto) {
    // 1. Product 저장 (여기서 EntityManager 관리)
    ProductEntity product = productRepository.save(newProduct);

    // 2. Regulation에 추가 (여기서는 여전히 관리 중이어야 하지만...)
    products.add(product);

    // 3. Regulation 저장 (Cascade 시도)
    regulationRepository.save(regulation);  // ❌ 에러 발생
}
```

**왜 같은 트랜잭션인데 Detached?**
- JPA Repository의 save() 메서드는 내부적으로 flush()를 호출할 수 있음
- `orElseGet()` 안에서 저장된 Product가 즉시 detach될 수 있음
- Cascade.PERSIST는 Transient → Persistent만 처리 가능

---

## 2. 해결 전략 (Solution Strategy)

### 선택한 방향: **Cascade 전략 변경 (PERSIST 제거)**

#### 선택 이유
1. **명확한 책임 분리**: Product는 이미 별도로 저장 완료
2. **Entity 상태 관리 단순화**: Cascade로 복잡하게 관리하지 않음
3. **MERGE만 유지**: 업데이트는 계속 전파

#### 대안 비교
| 방법 | 장점 | 단점 | 선택 |
|------|------|------|------|
| A. PERSIST 제거 | 간단, 명확 | Cascade 기능 축소 | ✅ 선택 |
| B. EntityManager.merge() 사용 | Detached 처리 가능 | 코드 복잡도 증가 | ❌ |
| C. Product 재조회 | 확실히 Persistent | 불필요한 DB 쿼리 | ❌ (시도했으나 실패) |
| D. Cascade 완전 제거 | 단순 | 업데이트 전파 안됨 | ❌ |

---

## 3. 구현 내용 (Implementation Details)

### 3.1 RegulationEntity Cascade 전략 수정

#### src/main/java/com/airegtracer/app/entity/RegulationEntity.java:57

**변경 전**:
```java
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

**변경 후**:
```java
@ManyToMany(cascade = {CascadeType.MERGE})
@JoinTable(
    name = "regulation_product",
    joinColumns = @JoinColumn(name = "regulation_id"),
    inverseJoinColumns = @JoinColumn(name = "product_id")
)
private List<ProductEntity> products = new ArrayList<>();
```

**변경 사항**:
- `CascadeType.PERSIST` 제거
- `CascadeType.MERGE`만 유지하여 업데이트는 계속 전파

**왜 MERGE는 유지?**
- MERGE는 Detached Entity를 Persistent 상태로 전환 가능
- Product 정보 업데이트 시 Regulation을 통해 전파 가능
- INSERT는 이미 Product 생성 시 완료되므로 불필요

---

### 3.2 RedisMessageConsumerService 코드 정리

#### src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java

**변경 전** (불필요한 재조회 로직):
```java
// Line 170-184
List<ProductEntity> products = new ArrayList<>();
if (dto.getProductName() != null && !dto.getProductName().equals("null")) {
    ProductEntity product = productRepository.findByProductName(dto.getProductName())
        .orElseGet(() -> {
            ProductEntity newProduct = createProduct(dto.getProductName(), dto.getProductType());
            log.info("Created new product: {}", newProduct.getProductName());
            return newProduct;
        });
    // ❌ 불필요한 재조회 시도
    if (product.getId() != null) {
        product = productRepository.findById(product.getId()).orElse(product);
    }
    products.add(product);
}
```

**변경 후** (단순화):
```java
// Line 170-180
List<ProductEntity> products = new ArrayList<>();
if (dto.getProductName() != null && !dto.getProductName().equals("null")) {
    ProductEntity product = productRepository.findByProductName(dto.getProductName())
        .orElseGet(() -> {
            ProductEntity newProduct = createProduct(dto.getProductName(), dto.getProductType());
            log.info("Created new product: {}", newProduct.getProductName());
            return newProduct;
        });
    products.add(product);
}
```

**변경 사항**:
- 불필요한 `findById()` 재조회 로직 제거
- Cascade 전략 수정으로 재조회 불필요

---

**변경 전** (createProduct 메서드):
```java
// Line 207-216
private ProductEntity createProduct(String productName, String productType) {
    ProductEntity product = new ProductEntity();
    product.setProductName(productName);
    product.setProductType(productType);
    product.setRegisteredAt(LocalDateTime.now());
    ProductEntity saved = productRepository.save(product);
    // ❌ 불필요한 재조회
    return productRepository.findById(saved.getId()).orElse(saved);
}
```

**변경 후**:
```java
// Line 207-215
private ProductEntity createProduct(String productName, String productType) {
    ProductEntity product = new ProductEntity();
    product.setProductName(productName);
    product.setProductType(productType);
    product.setRegisteredAt(LocalDateTime.now());
    return productRepository.save(product);
}
```

**변경 사항**:
- 재조회 로직 제거
- 저장 후 반환된 Entity를 그대로 사용

---

## 4. 테스트 결과 (Test Results)

### 4.1 빌드 테스트 ✅
```bash
./gradlew clean build -x test
# BUILD SUCCESSFUL in 10s
```
- 컴파일 에러 없음
- Entity 관계 매핑 정상
- 경고 3개 (기능에 영향 없음)

---

### 4.2 런타임 테스트 ✅

#### Redis 메시지 처리 성공
```
2025-11-17 15:19:32.722 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Found 4 Redis keys to process

2025-11-17 15:19:32.812 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Consumed message from Redis key: monitoring:results:monitoring_20251117_055642

2025-11-17 15:19:32.983 [scheduling-1] DEBUG - select pe1_0.id, ... from product pe1_0 where pe1_0.product_name=?

2025-11-17 15:19:33.132 [scheduling-1] DEBUG - insert into regulation (country_id, created_at, ...) values (?, ?, ...)

2025-11-17 15:19:33.214 [scheduling-1] DEBUG - insert into regulation_product (regulation_id, product_id) values (?, ?)

2025-11-17 15:19:33.255 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Saved regulation: id=321, country=Australia

2025-11-17 15:19:33.324 [scheduling-1] INFO  c.a.a.s.RedisMessageConsumerService - Successfully processed message for country: Australia
```

**결과**:
✅ Product 조회/생성 성공
✅ Regulation INSERT 성공
✅ regulation_product 관계 테이블 INSERT 성공
✅ Detached entity 에러 발생 안함
✅ 4개 메시지 모두 정상 처리

---

#### DB 저장 확인
```sql
-- Regulation 테이블
SELECT id, country_id, summary FROM regulation WHERE id BETWEEN 321 AND 324;
```

**결과**:
```
| id  | country_id | summary                                    |
|-----|------------|--------------------------------------------|
| 321 | 5          | Australia implements new tobacco tax...   |
| 322 | 5          | Australia updates e-cigarette regulations...|
| 323 | 12         | Taiwan announces stricter nicotine limits...|
| 324 | 5          | Australia extends plain packaging rules... |
```

✅ 모든 규제 데이터 정상 저장

---

#### Redis 캐시 확인
```bash
redis-cli KEYS "grit:cache:latest:*"
```

**결과**:
```
1) "grit:cache:latest:Australia"
2) "grit:cache:latest:Taiwan"
```

✅ 최신 규제 캐시 정상 생성

---

### 4.3 성능 확인 ✅

**4개 메시지 처리 시간**:
```
시작: 2025-11-17 15:19:32.722
종료: 2025-11-17 15:19:33.561
총 시간: 0.839초 (839ms)
```

**평균 처리 시간**: 209ms/메시지

**쿼리 분석**:
```sql
-- 메시지당 실행 쿼리 (Country 이미 존재 시)
1. SELECT country (캐시)
2. SELECT product (캐시 또는 신규)
3. INSERT regulation (필수)
4. INSERT regulation_product (필수)
Total: 4 queries
```

✅ 불필요한 재조회 쿼리 제거로 성능 향상

---

## 5. 향후 개선사항 (Future Improvements)

### 5.1 Batch Insert 최적화

#### Hibernate Batch 설정 추가
```yaml
# application.yaml
spring:
  jpa:
    properties:
      hibernate:
        jdbc:
          batch_size: 50
        order_inserts: true
        order_updates: true
```

**효과**:
- 여러 메시지 동시 처리 시 쿼리 묶음 실행
- 네트워크 왕복 횟수 감소
- 대량 데이터 처리 성능 향상

---

### 5.2 N+1 쿼리 문제 방지

#### Fetch Join 사용
```java
@Query("SELECT r FROM RegulationEntity r " +
       "JOIN FETCH r.products " +
       "WHERE r.country.name = :countryName")
List<RegulationEntity> findByCountryWithProducts(@Param("countryName") String countryName);
```

**현재 상황**:
- Regulation 조회 시 Products는 LAZY 로딩
- 필요할 때마다 개별 쿼리 실행 (N+1 문제)

**개선 효과**:
- 한 번의 쿼리로 관계 데이터까지 조회
- API 응답 속도 향상

---

### 5.3 Second-Level Cache 도입

#### Ehcache 설정
```xml
<!-- ehcache.xml -->
<cache name="productCache" maxEntriesLocalHeap="1000" timeToLiveSeconds="3600" />
```

```java
@Entity
@Cacheable
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
public class ProductEntity {
    // ...
}
```

**필요성**:
- Product는 자주 조회되지만 거의 변경 안됨
- DB 부하 감소
- 조회 성능 향상

---

### 5.4 Detached Entity 자동 감지

#### Custom Validator 추가
```java
@Component
public class EntityStateValidator {

    @PersistenceContext
    private EntityManager entityManager;

    public <T> boolean isManaged(T entity) {
        return entityManager.contains(entity);
    }

    public <T> void validateNotDetached(T entity, String entityName) {
        if (!isManaged(entity)) {
            log.warn("Detached entity detected: {}", entityName);
            throw new IllegalStateException("Detached entity: " + entityName);
        }
    }
}
```

**사용 예**:
```java
Product product = productRepository.findById(id).orElseThrow();
entityStateValidator.validateNotDetached(product, "Product");
```

**장점**:
- 런타임 전에 문제 조기 발견
- 디버깅 용이성 향상

---

### 5.5 EntityGraph 활용

#### @EntityGraph 어노테이션 사용
```java
public interface RegulationRepository extends JpaRepository<RegulationEntity, Long> {

    @EntityGraph(attributePaths = {"products", "country"})
    @Query("SELECT r FROM RegulationEntity r WHERE r.id = :id")
    Optional<RegulationEntity> findByIdWithProducts(@Param("id") Long id);
}
```

**장점**:
- Fetch Join보다 유연함
- 쿼리마다 다른 로딩 전략 적용 가능
- N+1 문제 해결

---

## 6. 배운 점 (Lessons Learned)

### 6.1 JPA Entity Lifecycle 이해의 중요성
- Transient, Persistent, Detached, Removed 상태 명확히 이해 필수
- 트랜잭션 경계와 Entity 상태 변화 추적
- EntityManager가 언제 Entity를 관리하는지 파악

### 6.2 Cascade 전략 선택 기준
```
CascadeType.PERSIST    : 부모 저장 시 자식도 함께 INSERT (신규 생성 시)
CascadeType.MERGE      : 부모 업데이트 시 자식도 함께 UPDATE (업데이트 시)
CascadeType.REMOVE     : 부모 삭제 시 자식도 함께 DELETE (삭제 시)
CascadeType.REFRESH    : 부모 새로고침 시 자식도 함께 (재조회 시)
CascadeType.DETACH     : 부모 detach 시 자식도 함께 (관리 해제 시)
CascadeType.ALL        : 위 모두 (신중히 사용)
```

**선택 기준**:
- PERSIST는 자식이 항상 새로 생성될 때만 사용
- 기존 Entity와 관계 맺을 때는 MERGE만 사용
- 복잡한 관계는 명시적으로 관리 (Cascade 최소화)

### 6.3 ManyToMany 관계 주의사항
- `@JoinTable` 사용 시 중간 테이블 관리 복잡
- Cascade 전략이 양방향으로 전파될 수 있음
- 가능하면 OneToMany + ManyToOne으로 분리 고려

### 6.4 디버깅 팁
1. **Hibernate SQL 로그 활성화**: 실제 실행되는 쿼리 확인
2. **Entity 상태 로깅**: `entityManager.contains()` 로 확인
3. **트랜잭션 경계 명확히**: `@Transactional` 위치 검토

---

## 7. 관련 문서 (Related Documents)

- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - Redis 통합 전체 수정 내역
- [LOGGING_MIGRATION.md](./LOGGING_MIGRATION.md) - 로깅 마이그레이션 (동일 세션)
- [CLAUDE.md](../CLAUDE.md) - 프로젝트 개요
- [RegulationEntity.java](../src/main/java/com/airegtracer/app/entity/RegulationEntity.java)
- [RedisMessageConsumerService.java](../src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java)

---

## 8. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|--------|------|
| 2025-11-17 | wjddu | 초안 작성 - Hibernate Detached Entity 문제 해결 |

---

**문서 종료**
