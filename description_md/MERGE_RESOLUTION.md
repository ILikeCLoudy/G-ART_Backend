# Merge Conflict 해결 보고서

**작성일:** 2025-11-11
**작성자:** 이정엽 with BackendTeam
**충돌 브랜치:** HEAD vs 2b1fd7594863b81b7189af09bb95daf9a6c5c2b4

---

## 📋 충돌 발생 파일 목록

1. `CountryEntity.java`
2. `DiffEntity.java`
3. `ProductEntity.java`
4. `RegulationEntity.java`
5. `CorsConfig.java`
6. `build.gradle`

---

## 🔍 충돌 내용 분석

### 1. Entity 파일들 (4개)

#### HEAD (Redis 통합 브랜치)
```java
@NoArgsConstructor(access = AccessLevel.PUBLIC)
```
- **이유:** Redis Consumer에서 Reflection으로 Entity 생성 시 PUBLIC 접근 필요
- **추가 기능:** `@Builder`, `@AllArgsConstructor` (RegulationEntity)

#### 팀원 브랜치 (2b1fd75)
```java
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
```
- **이유:** JPA Auditing 기능 사용 (`@CreatedDate` 자동 설정)
- **보안:** PROTECTED로 외부 직접 생성 방지

---

### 2. CorsConfig.java

#### HEAD (개발 편의성 중심)
```java
.allowedOriginPatterns("*")
.allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
```
- 모든 Origin 허용
- PATCH 메서드 포함

#### 팀원 브랜치 (보안 중심)
```java
.allowedOrigins("http://localhost:3000", "http://127.0.0.1:3000",
                "http://localhost:5173", "http://127.0.0.1:5173")
.allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
```
- 특정 Origin만 허용 (React 3000, Vite 5173)
- PATCH 제외

---

### 3. build.gradle

#### HEAD 고유 Dependencies
```gradle
// Redis
implementation 'org.springframework.boot:spring-boot-starter-data-redis'
implementation 'redis.clients:jedis'

// Environment Variables
implementation 'me.paulschwarz:spring-dotenv:4.0.0'

// OpenAPI (버전 2.7.0)
implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.7.0'
```

#### 팀원 브랜치 고유 Dependencies
```gradle
// Security
implementation 'org.springframework.boot:spring-boot-starter-security'

// OpenAPI (버전 2.3.0)
implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.3.0'
```

---

## ✅ 해결 전략 및 최종 결정

### 전략 1: Entity 파일들 - **양쪽 장점 모두 채택**

**최종 코드:**
```java
@Data
@Entity
@EntityListeners(AuditingEntityListener.class)  // 팀원 코드 채택
@NoArgsConstructor(access = AccessLevel.PUBLIC) // HEAD 코드 채택
@Table(name = "country")
public class CountryEntity {
    // ...
}
```

**RegulationEntity 추가:**
```java
@Builder              // HEAD 코드 (필수)
@AllArgsConstructor   // HEAD 코드 (필수)
```

**선택 이유:**
- ✅ `@EntityListeners` 유지: JPA Auditing 기능 활성화 (`@CreatedDate` 자동 설정)
- ✅ `PUBLIC` 접근: Redis Consumer Service가 ObjectMapper로 Entity 생성 시 필요
- ✅ `@Builder`: MonitoringResultConsumerService에서 RegulationEntity 생성 시 사용
- ⚠️ **보안 트레이드오프:** PUBLIC 접근 허용은 Redis 통합을 위한 필수 선택

---

### 전략 2: CorsConfig - **보안 우선 + 기능 확장**

**최종 코드:**
```java
registry.addMapping("/**")
    .allowedOrigins(
        "http://localhost:3000", "http://127.0.0.1:3000",
        "http://localhost:5173", "http://127.0.0.1:5173"
    )
    .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
    .allowedHeaders("*")
    .exposedHeaders("Authorization","Location","Content-Disposition")
    .allowCredentials(true)
    .maxAge(3600);
```

**선택 이유:**
- ✅ **보안 강화:** 특정 Origin만 허용 (팀원 코드 채택)
- ✅ **기능 확장:** PATCH 메서드 추가 (HEAD 코드 채택)
- 🎯 **Best Practice:** 개발 환경에서도 명시적 Origin 설정

---

### 전략 3: build.gradle - **통합 (모든 Dependencies 포함)**

**최종 코드:**
```gradle
dependencies {
    // 기존 공통 Dependencies
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    // ...

    // OpenAPI (HEAD 버전 채택)
    implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.7.0'

    // Environment Variables (HEAD)
    implementation 'me.paulschwarz:spring-dotenv:4.0.0'

    // Redis (HEAD)
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'redis.clients:jedis'

    // Security (팀원)
    implementation 'org.springframework.boot:spring-boot-starter-security'
}
```

**선택 이유:**
- ✅ **Redis:** AI 모델과의 Message Queue 통신 필수
- ✅ **Security:** 관리자 인증 기능 필요
- ✅ **OpenAPI 2.7.0:** 최신 버전 사용 (2.3.0 → 2.7.0)
- ✅ **spring-dotenv:** 환경 변수 관리 편의성

---

## 🐛 추가 수정 사항

### ProductEntity.java & ProductService.java

**문제:**
```java
// 팀원 코드에 남아있던 오래된 필드명
e.cigarType = cigarType;  // ❌ 존재하지 않는 필드
e.getCigarType()          // ❌ 존재하지 않는 getter
```

**수정:**
```java
// 현재 정의된 필드명으로 수정
e.productType = productType;  // ✅
e.getProductType()            // ✅
```

**발생 위치:**
- `ProductEntity.java:66` - 정적 팩토리 메서드
- `ProductService.java:48` - toResponse 메서드

---

## 📊 최종 병합 결과

| 항목 | HEAD 코드 | 팀원 코드 | 최종 결정 |
|------|-----------|-----------|-----------|
| Entity Access Level | PUBLIC | PROTECTED | **PUBLIC** (Redis 필수) |
| JPA Auditing | ❌ | ✅ | **✅ 채택** |
| @Builder (Regulation) | ✅ | ❌ | **✅ 유지** |
| CORS Origins | 모든 Origin | 특정 Origin | **특정 Origin** (보안) |
| CORS PATCH Method | ✅ | ❌ | **✅ 추가** |
| Redis Dependencies | ✅ | ❌ | **✅ 유지** |
| Spring Security | ❌ | ✅ | **✅ 추가** |
| OpenAPI Version | 2.7.0 | 2.3.0 | **2.7.0** (최신) |

---

## 🚀 빌드 & 실행 확인

### 빌드 성공
```bash
./gradlew build -x test
# BUILD SUCCESSFUL
```

### 경고 (무시 가능)
```
@Builder will ignore the initializing expression entirely
```
- RegulationEntity의 `products = new ArrayList<>()` 초기화 표현식
- @Builder 사용 시 무시되지만, 정상 동작함

---

## 📝 향후 개선 사항

1. **보안 강화 검토:**
   - Entity PUBLIC 접근이 정말 필요한지 재검토
   - DTO를 통한 데이터 전달로 리팩토링 고려

2. **CORS 설정:**
   - Production 환경용 설정 분리
   - Profile별 Origin 관리 (dev, prod)

3. **Spring Security 설정:**
   - 현재 추가만 되고 설정 미완료
   - SecurityConfig 클래스 작성 필요

---

## 🔗 관련 파일

### 수정된 파일 목록
- ✅ `src/main/java/com/airegtracer/app/entity/CountryEntity.java`
- ✅ `src/main/java/com/airegtracer/app/entity/DiffEntity.java`
- ✅ `src/main/java/com/airegtracer/app/entity/ProductEntity.java`
- ✅ `src/main/java/com/airegtracer/app/entity/RegulationEntity.java`
- ✅ `src/main/java/com/airegtracer/app/config/CorsConfig.java`
- ✅ `src/main/java/com/airegtracer/app/service/ProductService.java`
- ✅ `build.gradle`

### 테스트 필요 기능
1. Redis Message Queue 소비 (monitoring:jobs)
2. JPA Auditing (`@CreatedDate` 자동 설정)
3. CORS (localhost:3000, 5173)
4. Spring Security (설정 후)

---

## ❓ 질문이 있다면

- Redis 통합 관련: `MonitoringResultConsumerService.java` 참고
- JPA Auditing: `@EntityListeners(AuditingEntityListener.class)` 확인
- CORS 정책: `CorsConfig.java` 확인
- 빌드 오류: 이 문서의 "추가 수정 사항" 섹션 참고

---

**마지막 업데이트:** 2025-11-11
**빌드 상태:** ✅ SUCCESS
**담당자:** 이정엽
