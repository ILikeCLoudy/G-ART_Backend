# 런타임 동적 컬럼 처리 - Spring Boot 실제 구현 예제

## 상황
- 기본 컬럼: country, product_category, price, country_code
- 런타임 추가 컬럼: url, nicotine, tar (담배 제품용)

---

## 방법 1: JSON 컬럼 사용 (가장 추천)

### Entity 정의

```java
@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    // 기본 컬럼
    @Column(nullable = false)
    private String country;
    
    @Column(name = "product_category", nullable = false)
    private String productCategory;
    
    @Column(nullable = false)
    private Double price;
    
    @Column(name = "country_code", length = 10)
    private String countryCode;
    
    // 동적 데이터를 JSON으로 저장
    @Column(name = "additional_data", columnDefinition = "jsonb")
    @Convert(converter = JsonConverter.class)
    private Map<String, Object> additionalData = new HashMap<>();
    
    // 동적 필드 접근 메서드
    public void setDynamicField(String key, Object value) {
        this.additionalData.put(key, value);
    }
    
    public Object getDynamicField(String key) {
        return this.additionalData.get(key);
    }
    
    public String getUrl() {
        return (String) additionalData.get("url");
    }
    
    public void setUrl(String url) {
        additionalData.put("url", url);
    }
    
    public Double getNicotine() {
        Object value = additionalData.get("nicotine");
        return value != null ? ((Number) value).doubleValue() : null;
    }
    
    public void setNicotine(Double nicotine) {
        additionalData.put("nicotine", nicotine);
    }
    
    public Double getTar() {
        Object value = additionalData.get("tar");
        return value != null ? ((Number) value).doubleValue() : null;
    }
    
    public void setTar(Double tar) {
        additionalData.put("tar", tar);
    }
}
```

### JSON Converter

```java
@Converter
public class JsonConverter implements AttributeConverter<Map<String, Object>, String> {
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Override
    public String convertToDatabaseColumn(Map<String, Object> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(attribute);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Error converting Map to JSON", e);
        }
    }
    
    @Override
    public Map<String, Object> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(dbData, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Error converting JSON to Map", e);
        }
    }
}
```

### Repository

```java
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    
    // 기본 컬럼으로 검색
    List<Product> findByCountry(String country);
    
    List<Product> findByProductCategory(String category);
    
    // PostgreSQL의 JSONB 쿼리 (Native Query)
    @Query(value = "SELECT * FROM products WHERE additional_data->>'url' = :url", 
           nativeQuery = true)
    List<Product> findByUrl(@Param("url") String url);
    
    @Query(value = "SELECT * FROM products WHERE " +
                   "(additional_data->>'nicotine')::numeric > :minNicotine", 
           nativeQuery = true)
    List<Product> findByNicotineGreaterThan(@Param("minNicotine") Double minNicotine);
    
    @Query(value = "SELECT * FROM products WHERE " +
                   "additional_data ? :key", 
           nativeQuery = true)
    List<Product> findByDynamicFieldExists(@Param("key") String key);
}
```

### Service

```java
@Service
@Transactional
public class ProductService {
    
    @Autowired
    private ProductRepository productRepository;
    
    // 일반 제품 생성
    public Product createGeneralProduct(String country, String category, Double price, String countryCode) {
        Product product = new Product();
        product.setCountry(country);
        product.setProductCategory(category);
        product.setPrice(price);
        product.setCountryCode(countryCode);
        
        return productRepository.save(product);
    }
    
    // 담배 제품 생성 (동적 필드 포함)
    public Product createTobaccoProduct(String country, Double price, String countryCode,
                                        String url, Double nicotine, Double tar) {
        Product product = new Product();
        product.setCountry(country);
        product.setProductCategory("Tobacco");
        product.setPrice(price);
        product.setCountryCode(countryCode);
        
        // 동적 필드 추가
        product.setUrl(url);
        product.setNicotine(nicotine);
        product.setTar(tar);
        
        return productRepository.save(product);
    }
    
    // 런타임에 동적 필드 추가
    public Product addDynamicFields(Long productId, Map<String, Object> fields) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new IllegalArgumentException("Product not found"));
        
        fields.forEach(product::setDynamicField);
        
        return productRepository.save(product);
    }
    
    // 동적 필드로 검색
    public List<Product> searchByNicotineLevel(Double minNicotine) {
        return productRepository.findByNicotineGreaterThan(minNicotine);
    }
}
```

### DTO

```java
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {
    private Long id;
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
    
    // 동적 필드
    private Map<String, Object> additionalData;
    
    // 편의 메서드
    private String url;
    private Double nicotine;
    private Double tar;
    
    public static ProductDTO fromEntity(Product entity) {
        ProductDTO dto = new ProductDTO();
        dto.setId(entity.getId());
        dto.setCountry(entity.getCountry());
        dto.setProductCategory(entity.getProductCategory());
        dto.setPrice(entity.getPrice());
        dto.setCountryCode(entity.getCountryCode());
        dto.setAdditionalData(entity.getAdditionalData());
        
        // 동적 필드 추출
        dto.setUrl(entity.getUrl());
        dto.setNicotine(entity.getNicotine());
        dto.setTar(entity.getTar());
        
        return dto;
    }
}
```

### Controller

```java
@RestController
@RequestMapping("/api/products")
public class ProductController {
    
    @Autowired
    private ProductService productService;
    
    // 일반 제품 생성
    @PostMapping("/general")
    public ResponseEntity<ProductDTO> createGeneralProduct(@RequestBody ProductRequest request) {
        Product product = productService.createGeneralProduct(
            request.getCountry(),
            request.getProductCategory(),
            request.getPrice(),
            request.getCountryCode()
        );
        
        return ResponseEntity.ok(ProductDTO.fromEntity(product));
    }
    
    // 담배 제품 생성 (동적 필드 포함)
    @PostMapping("/tobacco")
    public ResponseEntity<ProductDTO> createTobaccoProduct(@RequestBody TobaccoProductRequest request) {
        Product product = productService.createTobaccoProduct(
            request.getCountry(),
            request.getPrice(),
            request.getCountryCode(),
            request.getUrl(),
            request.getNicotine(),
            request.getTar()
        );
        
        return ResponseEntity.ok(ProductDTO.fromEntity(product));
    }
    
    // 런타임에 동적 필드 추가
    @PatchMapping("/{id}/dynamic-fields")
    public ResponseEntity<ProductDTO> addDynamicFields(
            @PathVariable Long id,
            @RequestBody Map<String, Object> fields) {
        
        Product product = productService.addDynamicFields(id, fields);
        
        return ResponseEntity.ok(ProductDTO.fromEntity(product));
    }
    
    // 니코틴 레벨로 검색
    @GetMapping("/search/nicotine")
    public ResponseEntity<List<ProductDTO>> searchByNicotine(
            @RequestParam Double minNicotine) {
        
        List<Product> products = productService.searchByNicotineLevel(minNicotine);
        List<ProductDTO> dtos = products.stream()
            .map(ProductDTO::fromEntity)
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(dtos);
    }
}
```

### application.properties (PostgreSQL)

```properties
# PostgreSQL 설정
spring.datasource.url=jdbc:postgresql://localhost:5432/productdb
spring.datasource.username=postgres
spring.datasource.password=your_password
spring.datasource.driver-class-name=org.postgresql.Driver

# JPA 설정
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

# JSONB 지원
spring.jpa.properties.hibernate.type.preferred_jsonb_type=org.hibernate.type.JsonBinaryType
```

### 생성되는 SQL (PostgreSQL)

```sql
CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    country VARCHAR(255) NOT NULL,
    product_category VARCHAR(255) NOT NULL,
    price DOUBLE PRECISION NOT NULL,
    country_code VARCHAR(10),
    additional_data JSONB
);

-- JSONB 필드에 인덱스 생성 (성능 향상)
CREATE INDEX idx_products_url ON products USING GIN ((additional_data->'url'));
CREATE INDEX idx_products_nicotine ON products USING GIN ((additional_data->'nicotine'));
```

### 사용 예제

```java
// 1. 일반 제품 생성
Product general = productService.createGeneralProduct("USA", "Electronics", 999.99, "US");

// 2. 담배 제품 생성 (동적 필드 포함)
Product tobacco = productService.createTobaccoProduct(
    "Korea", 4500.0, "KR",
    "https://example.com/product1", 0.8, 10.5
);

// 3. 기존 제품에 런타임으로 동적 필드 추가
Map<String, Object> newFields = new HashMap<>();
newFields.put("manufacturer", "ABC Corp");
newFields.put("expiryDate", "2025-12-31");
productService.addDynamicFields(tobacco.getId(), newFields);

// 4. 동적 필드로 검색
List<Product> highNicotine = productRepository.findByNicotineGreaterThan(0.5);
```

---

## 방법 2: EAV 패턴

### Entity 정의

```java
@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
    
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductAttribute> attributes = new ArrayList<>();
    
    // 동적 속성 추가
    public void addAttribute(String name, String value) {
        ProductAttribute attr = new ProductAttribute();
        attr.setProduct(this);
        attr.setName(name);
        attr.setValue(value);
        attributes.add(attr);
    }
    
    // 동적 속성 조회
    public String getAttributeValue(String name) {
        return attributes.stream()
            .filter(attr -> attr.getName().equals(name))
            .map(ProductAttribute::getValue)
            .findFirst()
            .orElse(null);
    }
}

@Entity
@Table(name = "product_attributes")
@Getter
@Setter
public class ProductAttribute {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    
    @Column(nullable = false)
    private String name;
    
    @Column(columnDefinition = "TEXT")
    private String value;
    
    @Enumerated(EnumType.STRING)
    private AttributeType type = AttributeType.STRING;
    
    public enum AttributeType {
        STRING, NUMBER, BOOLEAN, DATE
    }
}
```

### Repository

```java
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    
    @Query("SELECT p FROM Product p JOIN FETCH p.attributes WHERE p.id = :id")
    Optional<Product> findByIdWithAttributes(@Param("id") Long id);
    
    @Query("SELECT DISTINCT p FROM Product p " +
           "JOIN p.attributes a " +
           "WHERE a.name = :attrName AND a.value = :attrValue")
    List<Product> findByAttribute(@Param("attrName") String name, 
                                   @Param("attrValue") String value);
}
```

---

## 방법 3: 상속 패턴 (Single Table Inheritance)

```java
@Entity
@Table(name = "products")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "product_type", discriminatorType = DiscriminatorType.STRING)
@Getter
@Setter
public abstract class BaseProduct {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String country;
    private String productCategory;
    private Double price;
    private String countryCode;
}

@Entity
@DiscriminatorValue("TOBACCO")
@Getter
@Setter
public class TobaccoProduct extends BaseProduct {
    private String url;
    private Double nicotine;
    private Double tar;
}

@Entity
@DiscriminatorValue("GENERAL")
@Getter
@Setter
public class GeneralProduct extends BaseProduct {
    // 기본 필드만 사용
}
```

---

## MySQL 8.0+ JSON 컬럼 사용

```properties
# MySQL 설정
spring.datasource.url=jdbc:mysql://localhost:3306/productdb
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL8Dialect
```

```java
@Column(name = "additional_data", columnDefinition = "json")
@Convert(converter = JsonConverter.class)
private Map<String, Object> additionalData = new HashMap<>();
```

```sql
-- MySQL JSON 쿼리
SELECT * FROM products WHERE JSON_EXTRACT(additional_data, '$.url') = 'https://example.com';
SELECT * FROM products WHERE JSON_EXTRACT(additional_data, '$.nicotine') > 0.5;
SELECT * FROM products WHERE JSON_CONTAINS_PATH(additional_data, 'one', '$.url');
```

---

## 성능 최적화

### 1. JSONB 인덱스 (PostgreSQL)

```sql
-- GIN 인덱스로 JSON 필드 전체 인덱싱
CREATE INDEX idx_additional_data ON products USING GIN (additional_data);

-- 특정 키만 인덱싱
CREATE INDEX idx_url ON products USING GIN ((additional_data->'url'));
CREATE INDEX idx_nicotine ON products ((CAST(additional_data->>'nicotine' AS NUMERIC)));
```

### 2. 쿼리 최적화

```java
// Fetch Join으로 N+1 문제 방지 (EAV 패턴)
@Query("SELECT p FROM Product p LEFT JOIN FETCH p.attributes WHERE p.country = :country")
List<Product> findByCountryWithAttributes(@Param("country") String country);
```

---

## 결론

✅ **가장 추천하는 방법: JSON/JSONB 컬럼**

이유:
1. 스키마 변경 없이 런타임에 필드 추가 가능
2. 단일 테이블로 관리 (JOIN 불필요)
3. PostgreSQL JSONB는 인덱싱 가능 (성능 우수)
4. 구현이 간단하고 유지보수 용이
5. 복잡한 중첩 구조도 저장 가능

기본 필드(country, price 등)는 일반 컬럼으로, 동적 필드(url, nicotine 등)는 JSON으로 관리하는 하이브리드 접근법이 실무에서 가장 실용적입니다!
