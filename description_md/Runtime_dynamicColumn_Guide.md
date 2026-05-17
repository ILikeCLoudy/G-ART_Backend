# 런타임 동적 컬럼 추가 - 완벽 가이드

## 질문 요약
**"Java는 정적 언어인데, 런타임에 country, product_category, price, country_code 같은 기본 컬럼이 있는 테이블에 url, nicotine, tar 같은 컬럼을 추가할 방법이 전혀 없나요?"**

---

## 답변: **있습니다!** ✅

Entity 클래스 자체는 수정할 수 없지만, **데이터베이스 설계 패턴**을 활용하면 런타임에 동적 컬럼처럼 동작하게 할 수 있습니다.

---

## 4가지 실전 방법

### 방법 1: JSON/JSONB 컬럼 ⭐⭐⭐⭐⭐ (최고 추천)

#### 개념
기본 컬럼은 일반 컬럼으로, 동적 데이터는 JSON 컬럼에 저장

#### Entity 구조
```java
@Entity
@Table(name = "products")
public class Product {
    // 기본 컬럼 (항상 존재)
    @Id
    private Long id;
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
    
    // 동적 데이터를 JSON으로 저장 (런타임에 자유롭게 추가)
    @Column(columnDefinition = "jsonb")  // PostgreSQL
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> additionalData = new HashMap<>();
    
    // 편의 메서드
    public void setUrl(String url) {
        additionalData.put("url", url);
    }
    
    public void setNicotine(Double nicotine) {
        additionalData.put("nicotine", nicotine);
    }
}
```

#### 실제 사용
```java
// 일반 제품 생성
Product general = new Product();
general.setCountry("USA");
general.setProductCategory("Electronics");
general.setPrice(999.99);
// additionalData는 비어있음

// 담배 제품 생성 - 런타임에 동적 필드 추가!
Product tobacco = new Product();
tobacco.setCountry("Korea");
tobacco.setProductCategory("Tobacco");
tobacco.setPrice(4500.0);
tobacco.setUrl("https://example.com/product1");      // 동적 추가
tobacco.setNicotine(0.8);                             // 동적 추가
tobacco.setDynamicField("tar", 10.5);                 // 동적 추가
tobacco.setDynamicField("manufacturer", "ABC Corp");  // 동적 추가

productRepository.save(tobacco);
```

#### DB 구조
```sql
CREATE TABLE products (
    id BIGINT PRIMARY KEY,
    country VARCHAR(255),
    product_category VARCHAR(255),
    price DOUBLE PRECISION,
    country_code VARCHAR(10),
    additional_data JSONB  -- 여기에 동적 데이터 저장
);

-- 실제 저장된 데이터
-- id=1, country='Korea', additional_data='{"url":"...", "nicotine":0.8, "tar":10.5}'
```

#### 검색
```sql
-- PostgreSQL JSONB 쿼리
SELECT * FROM products 
WHERE additional_data->>'url' = 'https://example.com/product1';

SELECT * FROM products 
WHERE (additional_data->>'nicotine')::numeric > 0.5;

-- 인덱스 생성 (성능 향상)
CREATE INDEX idx_url ON products USING GIN ((additional_data->'url'));
```

#### 장점
- ✅ 스키마 변경 없이 런타임에 필드 추가
- ✅ 단일 테이블로 관리 (JOIN 불필요)
- ✅ PostgreSQL JSONB는 인덱싱 가능
- ✅ 복잡한 중첩 구조 저장 가능
- ✅ 구현 간단, 유지보수 쉬움

#### 단점
- ❌ 타입 안정성 약함 (Map<String, Object>)
- ❌ IDE 자동완성 제한적
- ❌ JSON 쿼리 문법 복잡

#### 적합한 상황
- 제품 타입이 많고 각 타입마다 다른 속성이 필요한 경우
- 속성이 자주 추가/변경되는 경우
- 사용자 정의 필드를 지원해야 하는 경우

---

### 방법 2: EAV (Entity-Attribute-Value) 패턴 ⭐⭐⭐

#### 개념
속성을 별도 테이블에 키-값 쌍으로 저장

#### Entity 구조
```java
@Entity
public class Product {
    @Id
    private Long id;
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
    
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    private List<ProductAttribute> attributes = new ArrayList<>();
    
    public void addAttribute(String name, String value) {
        ProductAttribute attr = new ProductAttribute(this, name, value);
        attributes.add(attr);
    }
}

@Entity
public class ProductAttribute {
    @Id
    private Long id;
    
    @ManyToOne
    private Product product;
    
    private String name;   // "url", "nicotine", "tar"
    private String value;  // "https://...", "0.8", "10.5"
}
```

#### DB 구조
```sql
-- products 테이블 (메인)
CREATE TABLE products (
    id BIGINT PRIMARY KEY,
    country VARCHAR(255),
    product_category VARCHAR(255),
    price DOUBLE PRECISION,
    country_code VARCHAR(10)
);

-- product_attributes 테이블 (동적 속성)
CREATE TABLE product_attributes (
    id BIGINT PRIMARY KEY,
    product_id BIGINT REFERENCES products(id),
    name VARCHAR(255),   -- 속성 이름
    value TEXT           -- 속성 값
);

-- 실제 저장된 데이터
-- products: id=1, country='Korea', price=4500
-- product_attributes:
--   (product_id=1, name='url', value='https://example.com/product1')
--   (product_id=1, name='nicotine', value='0.8')
--   (product_id=1, name='tar', value='10.5')
```

#### 장점
- ✅ 완전히 동적인 속성 추가
- ✅ 속성별 메타데이터 관리 가능 (타입, 검증 규칙 등)
- ✅ 속성 이력 관리 용이

#### 단점
- ❌ 조회 시 JOIN 필요 (성능 저하)
- ❌ 모든 값이 String (타입 안정성 부족)
- ❌ 쿼리 복잡도 높음

#### 적합한 상황
- 사용자가 임의로 필드를 정의할 수 있어야 하는 경우
- 속성별로 검증 규칙, 표시 순서 등 메타데이터가 필요한 경우
- CMS, 설정 관리 시스템

---

### 방법 3: 상속 패턴 (Single Table Inheritance) ⭐⭐⭐⭐

#### 개념
제품 타입별로 서브클래스를 만들고, 하나의 테이블에 저장

#### Entity 구조
```java
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "product_type")
public abstract class BaseProduct {
    @Id
    private Long id;
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
}

@Entity
@DiscriminatorValue("TOBACCO")
public class TobaccoProduct extends BaseProduct {
    private String url;
    private Double nicotine;
    private Double tar;
    
    // 타입 안전한 getter/setter
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
}

@Entity
@DiscriminatorValue("GENERAL")
public class GeneralProduct extends BaseProduct {
    // 기본 필드만
}
```

#### DB 구조
```sql
CREATE TABLE products (
    id BIGINT PRIMARY KEY,
    product_type VARCHAR(31),  -- 'TOBACCO' 또는 'GENERAL'
    country VARCHAR(255),
    product_category VARCHAR(255),
    price DOUBLE PRECISION,
    country_code VARCHAR(10),
    -- TobaccoProduct 전용 컬럼
    url VARCHAR(255),
    nicotine DOUBLE PRECISION,
    tar DOUBLE PRECISION
);

-- 담배 제품: product_type='TOBACCO', url/nicotine/tar 사용
-- 일반 제품: product_type='GENERAL', url/nicotine/tar는 NULL
```

#### 장점
- ✅ 완벽한 타입 안정성
- ✅ IDE 자동완성 지원
- ✅ 컴파일 타임 검증
- ✅ 최고의 쿼리 성능

#### 단점
- ❌ 새 타입 추가 시 코드 수정 필요
- ❌ 사용하지 않는 컬럼에 NULL 저장 (공간 낭비)
- ❌ 유연성 낮음

#### 적합한 상황
- 제품 타입이 명확하고 고정되어 있는 경우
- 타입 안정성이 매우 중요한 경우
- 성능이 중요한 경우

---

### 방법 4: Map 사용 (Key-Value) ⭐

#### 개념
모든 데이터를 Map에 저장

```java
public class DynamicProduct {
    private Map<String, Object> data = new HashMap<>();
    
    public void set(String key, Object value) {
        data.put(key, value);
    }
    
    public Object get(String key) {
        return data.get(key);
    }
}

// 사용
DynamicProduct product = new DynamicProduct();
product.set("country", "USA");
product.set("price", 999.99);
product.set("url", "https://...");  // 런타임에 자유롭게 추가
```

#### 장점
- ✅ 완전히 동적
- ✅ 구현 매우 간단

#### 단점
- ❌ 타입 안정성 완전 상실
- ❌ IDE 지원 없음
- ❌ 유지보수 어려움

#### 적합한 상황
- 프로토타입, 테스트용
- 실무에서는 비권장

---

## 비교표

| 항목 | JSON/JSONB | EAV | 상속 | Map |
|------|-----------|-----|------|-----|
| **타입 안정성** | ⭐⭐ | ⭐ | ⭐⭐⭐⭐⭐ | ☆ |
| **쿼리 성능** | ⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |
| **유연성** | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐⭐⭐ |
| **유지보수성** | ⭐⭐⭐⭐ | ⭐⭐⭐ | ⭐⭐⭐⭐ | ⭐ |
| **구현 난이도** | ⭐⭐ | ⭐⭐⭐ | ⭐⭐⭐⭐ | ⭐ |
| **확장성** | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐ |

---

## 상황별 최적 선택

### 🎯 추천 1순위: JSON/JSONB (80% 케이스)

**이런 경우 사용:**
- 제품 카테고리별로 다른 속성이 필요한 경우
- 속성이 자주 추가/변경되는 경우
- 성능과 유연성의 균형이 필요한 경우

**예시:**
```java
Product tobacco = new Product();
tobacco.setCountry("Korea");
tobacco.setPrice(4500.0);
// 런타임에 자유롭게 추가
tobacco.setDynamicField("url", "https://...");
tobacco.setDynamicField("nicotine", 0.8);
tobacco.setDynamicField("tar", 10.5);
```

---

### 🎯 추천 2순위: 상속 패턴 (타입이 고정된 경우)

**이런 경우 사용:**
- 제품 타입이 명확하고 변경이 적은 경우
- 타입 안정성이 매우 중요한 경우
- 최고의 성능이 필요한 경우

**예시:**
```java
TobaccoProduct tobacco = new TobaccoProduct();
tobacco.setCountry("Korea");
tobacco.setUrl("https://...");  // 타입 안전!
tobacco.setNicotine(0.8);       // IDE 자동완성!
tobacco.setTar(10.5);
```

---

### 🎯 EAV 패턴 (특수한 경우)

**이런 경우 사용:**
- 사용자가 커스텀 필드를 정의할 수 있어야 하는 경우
- 속성별 메타데이터(타입, 검증 규칙 등)가 필요한 경우
- CMS, 폼 빌더, 설정 관리 시스템

---

## 실무 권장 사항

### ✅ 하이브리드 접근법 (베스트 프랙티스)

```java
@Entity
public class Product {
    // 고정 필드 - 일반 컬럼 (항상 사용)
    @Id
    private Long id;
    
    @Column(nullable = false)
    private String country;
    
    @Column(nullable = false)
    private Double price;
    
    // 동적 필드 - JSON 컬럼 (선택적 사용)
    @Column(columnDefinition = "jsonb")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> additionalData = new HashMap<>();
}
```

**장점:**
- 자주 쿼리하는 필드: 일반 컬럼 → 최고 성능
- 선택적/동적 필드: JSON → 유연성
- 타입 안전성과 유연성의 균형

---

## 실전 체크리스트

### JSON/JSONB 패턴 적용 시

✅ **반드시 확인:**
1. DB가 JSON 타입을 지원하는가? (PostgreSQL 9.4+, MySQL 5.7+)
2. 자주 검색하는 필드는 인덱스를 생성했는가?
3. JsonConverter를 올바르게 구현했는가?
4. NULL 처리를 고려했는가?

✅ **성능 최적화:**
```sql
-- PostgreSQL GIN 인덱스
CREATE INDEX idx_additional_data ON products USING GIN (additional_data);

-- 특정 키 인덱스
CREATE INDEX idx_url ON products USING GIN ((additional_data->'url'));
```

✅ **타입 안전성 향상:**
```java
public class Product {
    // 타입 안전한 편의 메서드
    public String getUrl() {
        return (String) additionalData.get("url");
    }
    
    public Double getNicotine() {
        Object value = additionalData.get("nicotine");
        return value instanceof Number ? ((Number) value).doubleValue() : null;
    }
}
```

---

## 마이그레이션 전략

### 기존 시스템에 적용하기

#### Step 1: 새 컬럼 추가
```sql
ALTER TABLE products ADD COLUMN additional_data JSONB;
```

#### Step 2: Entity 수정
```java
@Entity
public class Product {
    // 기존 필드는 그대로
    private String country;
    private Double price;
    
    // 새로 추가
    @Column(columnDefinition = "jsonb")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> additionalData = new HashMap<>();
}
```

#### Step 3: 점진적 마이그레이션
```java
// 기존 데이터는 그대로 사용
Product existing = repository.findById(1L);
System.out.println(existing.getCountry());  // 기존 필드

// 새 데이터는 동적 필드 활용
Product newProduct = new Product();
newProduct.setCountry("USA");
newProduct.setDynamicField("url", "https://...");
```

---

## 결론

### ❌ 불가능한 것
- Entity 클래스 자체를 런타임에 수정
- 리플렉션으로 필드 추가
- DTO나 Service에서 컬럼 추가

### ✅ 가능한 것
- **JSON/JSONB 컬럼 사용** → 가장 추천!
- EAV 패턴 사용
- 상속 패턴 사용
- 하이브리드 접근법

### 🎯 최종 추천

**대부분의 경우: JSON/JSONB 패턴**
- 고정 필드는 일반 컬럼
- 동적 필드는 JSON 컬럼
- 성능과 유연성의 최적 균형

**타입 안정성이 중요한 경우: 상속 패턴**
- 컴파일 타임 검증
- IDE 완벽 지원
- 최고 성능

런타임에 동적으로 컬럼을 추가하는 것은 **완벽하게 가능**하며, 실제로 많은 상용 시스템에서 활발히 사용되고 있습니다!
