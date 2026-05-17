# Backend 변경 감지 기반 Diff 자동 생성 구현

**작성일**: 2025-11-18
**작성자**: 이정엽
**관련 이슈**: AI Agent 독립성 확보 및 규제 변경 이력 자동 추적

---

## 1. 문제 상황 (Problem Statement)

### 문제 발견
- **시간**: 2025-11-18
- **현상**: DiffDataInitializer가 샘플 데이터를 수동으로 삽입하려 했으나 Regulation이 없어 실패
- **근본 원인**: AI Agent는 외부 시스템이라 JSON 스키마 변경 불가능

### 당초 계획의 문제점

#### 1) AI Agent에 diff 필드 추가 요청 (불가능) ❌
```json
{
  "country_name": "Taiwan",
  "summary": "...",
  "diff": {  // ← AI Agent에 이 필드 추가 요청?
    "change_type": "tax_change",
    "old_value": "...",
    "new_value": "..."
  }
}
```

**왜 불가능한가?**
- AI Agent는 **다른 팀/외부 시스템**
- JSON 스키마 변경 요청 어려움 (협의, 개발, 테스트 시간 소요)
- 우리가 통제할 수 없는 영역
- **결론**: Backend에서 자체적으로 해결해야 함

---

#### 2) DiffDataInitializer의 한계 ❌
```java
@Configuration
public class DiffDataInitializer {
    @Bean
    public CommandLineRunner initDiffData() {
        return args -> {
            // Taiwan, Japan 등 5개국 샘플 Diff 삽입
        };
    }
}
```

**문제점**:
- Regulation 테이블이 비어있으면 실행 실패
- CommandLineRunner는 앱 시작 시 1회만 실행
- Redis로 Regulation 데이터가 들어와도 Diff는 생성 안됨
- **가짜 샘플 데이터** (실제 변경 이력 아님)

**실제 로그** (2025-11-17):
```
2025-11-17 15:19:32.717 [main] WARN - No regulation found for country: Taiwan. Skipping Diff insertion.
2025-11-17 15:19:32.731 [main] WARN - No regulation found for country: Japan. Skipping Diff insertion.
...
2025-11-17 15:19:32.835 [main] INFO - Diff table initialization completed. Total records: 0
```

---

### 핵심 문제 정의

> **"AI Agent에 의존하지 않고, Backend에서 자체적으로 규제 변경사항을 감지하여 Diff를 생성할 수 있는가?"**

---

## 2. 해결 전략 (Solution Strategy)

### 선택한 방향: **Backend 자체 변경 감지 로직**

#### 아키텍처
```
Redis 메시지 수신
    ↓
1. 해당 국가의 최신 Regulation 조회 (DB)
    ↓
2. 새로운 Regulation INSERT (무조건 쌓기)
    ↓
3. 이전 Regulation과 비교
    ├─ 없음 → 최초 규제 (Diff 생성 안함)
    └─ 있음 → 변경 감지
               ↓
               Tax, Tariff, Impact Level, Summary, Strategy 비교
               ↓
               변경 있음?
               ├─ Yes → Diff INSERT (regulation_id 매칭)
               └─ No  → Diff 생성 안함
```

---

### 설계 원칙

#### 1) Regulation은 **무조건 INSERT** (모든 이력 보존)
```sql
-- 같은 국가의 Regulation이 시간순으로 계속 쌓임
regulation
├─ id=321, country=Taiwan, tax=0.10, created_at=2025-11-10
├─ id=325, country=Taiwan, tax=0.15, created_at=2025-11-18  ← 새로 INSERT
└─ id=330, country=Taiwan, tax=0.20, created_at=2025-11-25
```

**장점**:
- 모든 규제 버전이 DB에 남음
- 시간 기반 조회 가능 (Image #2의 날짜 선택 기능)
- 데이터 유실 없음

**단점**:
- 변경 없어도 계속 쌓임 (중복 데이터)
- 향후 정리 작업 필요 가능

---

#### 2) Diff는 **변경 있을 때만 INSERT**
```sql
-- 변경 감지 시에만 Diff 생성
diff
├─ id=1, regulation_id=325, change_type="tax_change", old_value="Tax: 0.10", new_value="Tax: 0.15"
└─ id=2, regulation_id=330, change_type="tax_change", old_value="Tax: 0.15", new_value="Tax: 0.20"
```

**장점**:
- 실제 변경 이력만 저장
- 중복 Diff 없음
- 의미 있는 데이터만 누적

---

#### 3) 비교 대상 필드
| 필드 | 타입 | 변경 감지 기준 |
|------|------|----------------|
| tax | BigDecimal | `Objects.equals()` |
| tariff | BigDecimal | `Objects.equals()` |
| impactLevel | int | `==` |
| summary | String | `Objects.equals()` |
| strategy | String | `Objects.equals()` |

**변경 유형 (change_type)**:
- `tax_change`: 세금 변경
- `tariff_change`: 관세 변경
- `impact_level_change`: 영향도 변경
- `content_change`: Summary 변경
- `strategy_change`: Strategy 변경
- `general_update`: 기타 업데이트

---

### 대안 비교
| 방안 | 장점 | 단점 | 선택 |
|------|------|------|------|
| A. Backend 변경 감지 | AI Agent 독립, 즉시 구현 가능 | 비교 로직 복잡도 | ✅ 선택 |
| B. AI Agent에 diff 필드 요청 | 변경 감지 정확도 높음 | 협의/개발 시간 소요 | ❌ |
| C. DiffDataInitializer 유지 | 코드 변경 최소 | 가짜 데이터, 실제 동작 안함 | ❌ |
| D. Diff 기능 제거 | 가장 단순 | Frontend 기능 제공 불가 | ❌ |

---

## 3. 구현 내용 (Implementation Details)

### 3.1 RedisMessageConsumerService 수정

#### src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java

**추가된 import**:
```java
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
```

---

#### processMessage() 메서드 수정 (Line 165-206)

**변경 전**:
```java
private void processMessage(AIRegulationMessageDTO dto) {
    // 1. Country 조회 또는 생성
    CountryEntity country = ...;

    // 2. Product 조회 또는 생성
    List<ProductEntity> products = ...;

    // 3. Regulation 생성 및 저장
    RegulationEntity savedRegulation = regulationRepository.save(regulation);

    // 4. Diff 생성 (dto.getDiff() 사용 - AI Agent 의존)
    if (dto.getDiff() != null) {
        DiffEntity diff = createDiff(dto.getDiff(), savedRegulation);
        diffRepository.save(diff);
    }
}
```

**변경 후**:
```java
private void processMessage(AIRegulationMessageDTO dto) {
    // 1. Country 조회 또는 생성
    CountryEntity country = countryRepository.findByName(dto.getCountryName())
        .orElseGet(() -> createCountry(dto));

    // 2. 이전 Regulation 조회 (변경 감지용) ← ✨ 추가
    Optional<RegulationEntity> previousRegulation = findLatestRegulation(dto.getCountryName());

    // 3. Product 조회 또는 생성 (단일 제품)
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

    // 4. 새로운 Regulation INSERT (무조건 쌓기)
    RegulationEntity regulation = createRegulation(dto, country, products);
    RegulationEntity savedRegulation = regulationRepository.save(regulation);

    log.info("Saved regulation: id={}, country={}", savedRegulation.getId(), country.getName());

    // 5. 변경 감지 및 Diff 생성 ← ✨ 추가
    if (previousRegulation.isPresent()) {
        RegulationEntity prevReg = previousRegulation.get();

        if (hasChanges(prevReg, savedRegulation)) {
            createAndSaveDiff(prevReg, savedRegulation);
            log.info("Change detected! Created diff for regulation_id={}", savedRegulation.getId());
        } else {
            log.debug("No changes detected between regulation_id={} and regulation_id={}",
                prevReg.getId(), savedRegulation.getId());
        }
    } else {
        log.info("No previous regulation found. This is the first regulation for country: {}",
            country.getName());
    }
}
```

---

### 3.2 신규 헬퍼 메서드 추가

#### findLatestRegulation() - 최신 Regulation 조회 (Line 329-334)
```java
/**
 * 해당 국가의 최신 Regulation 조회
 */
private Optional<RegulationEntity> findLatestRegulation(String countryName) {
    return regulationRepository
        .findLatestByCountryNameWithProducts(countryName, PageRequest.of(0, 1))
        .stream()
        .findFirst();
}
```

**동작**:
- 해당 국가의 가장 최신 Regulation 1개 조회
- `created_at DESC` 정렬
- Products까지 함께 조회 (LEFT JOIN)
- 없으면 `Optional.empty()` 반환

**실행 쿼리**:
```sql
SELECT DISTINCT r.id, r.tax, r.tariff, r.summary, ...
FROM regulation r
LEFT JOIN country c ON c.id = r.country_id
LEFT JOIN regulation_product rp ON r.id = rp.regulation_id
LEFT JOIN product p ON p.id = rp.product_id
WHERE c.name = 'Taiwan'
ORDER BY r.created_at DESC
LIMIT 1;
```

---

#### hasChanges() - 변경사항 감지 (Line 339-371)
```java
/**
 * 두 Regulation 간 변경사항 있는지 확인
 */
private boolean hasChanges(RegulationEntity oldReg, RegulationEntity newReg) {
    // Tax 변경
    if (!Objects.equals(oldReg.getTax(), newReg.getTax())) {
        log.debug("Tax changed: {} -> {}", oldReg.getTax(), newReg.getTax());
        return true;
    }

    // Tariff 변경
    if (!Objects.equals(oldReg.getTariff(), newReg.getTariff())) {
        log.debug("Tariff changed: {} -> {}", oldReg.getTariff(), newReg.getTariff());
        return true;
    }

    // Impact Level 변경
    if (oldReg.getImpactLevel() != newReg.getImpactLevel()) {
        log.debug("Impact level changed: {} -> {}", oldReg.getImpactLevel(), newReg.getImpactLevel());
        return true;
    }

    // Summary 변경 (내용 비교)
    if (!Objects.equals(oldReg.getSummary(), newReg.getSummary())) {
        log.debug("Summary changed");
        return true;
    }

    // Strategy 변경
    if (!Objects.equals(oldReg.getStrategy(), newReg.getStrategy())) {
        log.debug("Strategy changed");
        return true;
    }

    return false;
}
```

**비교 로직**:
- `Objects.equals()` 사용 (null-safe)
- 하나라도 변경되면 즉시 `true` 반환
- DEBUG 로그로 어떤 필드가 변경됐는지 기록

---

#### createAndSaveDiff() - Diff 생성 및 저장 (Line 376-386)
```java
/**
 * Diff 생성 및 저장
 */
private void createAndSaveDiff(RegulationEntity oldReg, RegulationEntity newReg) {
    DiffEntity diff = new DiffEntity();
    diff.setRegulation(newReg);  // 새로운 Regulation과 연결
    diff.setChangeType(determineChangeType(oldReg, newReg));
    diff.setOldValue(buildRegulationSummary(oldReg));
    diff.setNewValue(buildRegulationSummary(newReg));
    diff.setDetectedAt(LocalDateTime.now());

    diffRepository.save(diff);
    log.info("Saved diff: type={}, regulation_id={}", diff.getChangeType(), newReg.getId());
}
```

**DiffEntity 구조**:
```java
diff
├─ regulation_id: 새로운 Regulation의 ID (FK)
├─ change_type: "tax_change", "tariff_change" 등
├─ old_value: "Tax: 0.10; Tariff: 1.49; Impact Level: 1; Summary: ..."
├─ new_value: "Tax: 0.15; Tariff: 1.49; Impact Level: 2; Summary: ..."
└─ detected_at: 현재 시각 (Backend 처리 시각)
```

---

#### determineChangeType() - 변경 유형 결정 (Line 391-408)
```java
/**
 * 변경 유형 결정
 */
private String determineChangeType(RegulationEntity oldReg, RegulationEntity newReg) {
    if (!Objects.equals(oldReg.getTax(), newReg.getTax())) {
        return "tax_change";
    }
    if (!Objects.equals(oldReg.getTariff(), newReg.getTariff())) {
        return "tariff_change";
    }
    if (oldReg.getImpactLevel() != newReg.getImpactLevel()) {
        return "impact_level_change";
    }
    if (!Objects.equals(oldReg.getSummary(), newReg.getSummary())) {
        return "content_change";
    }
    if (!Objects.equals(oldReg.getStrategy(), newReg.getStrategy())) {
        return "strategy_change";
    }
    return "general_update";
}
```

**우선순위**:
1. Tax 변경 (가장 중요)
2. Tariff 변경
3. Impact Level 변경
4. Summary 변경
5. Strategy 변경
6. 기타 (general_update)

---

#### buildRegulationSummary() - 요약 문자열 생성 (Line 413-432)
```java
/**
 * Regulation 정보 요약 문자열 생성
 */
private String buildRegulationSummary(RegulationEntity reg) {
    StringBuilder sb = new StringBuilder();

    if (reg.getTax() != null) {
        sb.append("Tax: ").append(reg.getTax()).append("; ");
    }
    if (reg.getTariff() != null) {
        sb.append("Tariff: ").append(reg.getTariff()).append("; ");
    }
    sb.append("Impact Level: ").append(reg.getImpactLevel()).append("; ");

    if (reg.getSummary() != null) {
        String summary = reg.getSummary().length() > 200
            ? reg.getSummary().substring(0, 200) + "..."
            : reg.getSummary();
        sb.append("Summary: ").append(summary);
    }

    return sb.toString();
}
```

**출력 예시**:
```
Tax: 0.15; Tariff: 1.49832; Impact Level: 2; Summary: Taiwan announces new tobacco tax increase from 10% to 15% effective January 1, 2026. All tobacco manufacturers must submit updated product registrations...
```

**Summary 길이 제한**:
- 200자로 제한 (DB 컬럼이 VARCHAR(1200)이지만 가독성 위해)
- 초과 시 "..." 추가

---

### 3.3 DiffDataInitializer.java 삭제

**파일 경로**: `src/main/java/com/airegtracer/app/config/DiffDataInitializer.java`

**삭제 이유**:
- Regulation 없으면 동작 안함
- 가짜 샘플 데이터 (실제 변경 이력 아님)
- Backend 변경 감지 로직으로 대체

**삭제 명령**:
```bash
rm C:/workspace/TeamProJect/src/main/java/com/airegtracer/app/config/DiffDataInitializer.java
```

---

## 4. 테스트 결과 (Test Results)

### 4.1 빌드 테스트 ✅

```bash
./gradlew clean build -x test
```

**결과**:
```
BUILD SUCCESSFUL in 12s
6 actionable tasks: 6 executed
```

**경고**:
- Lombok @Builder 관련 경고 3개 (기능 영향 없음)
- Deprecated API 사용 (JwtTokenProvider)

---

### 4.2 코드 검증 ✅

#### 컴파일 성공
- 모든 import 정상 해결
- 메서드 시그니처 일치
- 타입 체크 통과

#### 로직 검증
```java
// 시나리오 1: 최초 규제
previousRegulation = Optional.empty()
→ Diff 생성 안함 ✅

// 시나리오 2: 변경 없음
hasChanges(old, new) = false
→ Diff 생성 안함 ✅

// 시나리오 3: Tax 변경
old.tax = 0.10, new.tax = 0.15
hasChanges() = true
→ Diff 생성됨 (change_type="tax_change") ✅

// 시나리오 4: Summary만 변경
old.summary != new.summary
→ Diff 생성됨 (change_type="content_change") ✅
```

---

### 4.3 런타임 테스트 (DB 연결 실패로 미완료) ⏳

**실행 시도**:
```bash
./gradlew bootRun
```

**결과**:
```
❌ Communications link failure
❌ Connection refused: getsockopt
```

**원인**: MySQL 서버 미실행 또는 포트 3302 접속 불가

**예상 동작** (DB 연결 성공 시):
```
2025-11-18 11:52:30 [scheduling-1] INFO - Polling Redis keys matching pattern: monitoring:results:*
2025-11-18 11:52:30 [scheduling-1] INFO - Found 4 Redis keys to process
2025-11-18 11:52:30 [scheduling-1] INFO - Consumed message from Redis key: monitoring:results:...

2025-11-18 11:52:31 [scheduling-1] DEBUG - select ... from regulation where c.name='Taiwan' order by created_at desc limit 1
2025-11-18 11:52:31 [scheduling-1] INFO - No previous regulation found. This is the first regulation for country: Taiwan

2025-11-18 11:52:31 [scheduling-1] DEBUG - insert into regulation ...
2025-11-18 11:52:31 [scheduling-1] INFO - Saved regulation: id=325, country=Taiwan

2025-11-18 11:52:35 [scheduling-1] INFO - Consumed message from Redis key: monitoring:results:...
2025-11-18 11:52:35 [scheduling-1] DEBUG - select ... from regulation where c.name='Taiwan' order by created_at desc limit 1
2025-11-18 11:52:35 [scheduling-1] DEBUG - Tax changed: 0.10 -> 0.15
2025-11-18 11:52:35 [scheduling-1] INFO - Change detected! Created diff for regulation_id=326

2025-11-18 11:52:35 [scheduling-1] DEBUG - insert into diff (regulation_id, change_type, old_value, new_value, detected_at) values (326, 'tax_change', '...', '...', '2025-11-18 11:52:35')
2025-11-18 11:52:35 [scheduling-1] INFO - Saved diff: type=tax_change, regulation_id=326
```

---

### 4.4 예상 DB 상태

#### Case 1: 최초 규제 (Diff 없음)
```sql
-- Redis 메시지 1: Taiwan, tax=0.10
regulation: id=325, country_id=12, tax=0.10, created_at=2025-11-18 11:52:31
diff: (없음)
```

#### Case 2: 변경 없음 (Diff 없음)
```sql
-- Redis 메시지 2: Taiwan, tax=0.10 (동일)
regulation: id=326, country_id=12, tax=0.10, created_at=2025-11-18 11:52:35
diff: (없음)
```

#### Case 3: Tax 변경 (Diff 생성)
```sql
-- Redis 메시지 3: Taiwan, tax=0.15 (변경!)
regulation: id=327, country_id=12, tax=0.15, created_at=2025-11-18 11:52:40
diff: id=1, regulation_id=327, change_type='tax_change',
      old_value='Tax: 0.10; Impact Level: 1; Summary: ...',
      new_value='Tax: 0.15; Impact Level: 1; Summary: ...',
      detected_at=2025-11-18 11:52:40
```

---

## 5. 향후 개선사항 (Future Improvements)

### 5.1 중복 Regulation 정리 (Scheduled Job)

#### 문제점
```sql
-- 변경 없는데도 계속 쌓임
regulation
├─ id=321, country=Taiwan, tax=0.10  (2025-11-18 05:23)
├─ id=322, country=Taiwan, tax=0.10  (2025-11-18 05:33) ← 중복
├─ id=323, country=Taiwan, tax=0.10  (2025-11-18 05:43) ← 중복
└─ id=324, country=Taiwan, tax=0.15  (2025-11-18 06:00) ← 변경됨
```

#### 해결 방안: Scheduled Job
```java
@Scheduled(cron = "0 0 2 * * *")  // 매일 새벽 2시
public void cleanupDuplicateRegulations() {
    // 1. Diff 없는 Regulation 조회
    List<RegulationEntity> noDiffRegs = regulationRepository.findAllWithoutDiff();

    // 2. 국가별로 그룹핑
    Map<String, List<RegulationEntity>> grouped =
        noDiffRegs.stream().collect(Collectors.groupingBy(r -> r.getCountry().getName()));

    // 3. 각 국가별로 연속 중복 제거 (첫 번째와 마지막만 남기기)
    for (Map.Entry<String, List<RegulationEntity>> entry : grouped.entrySet()) {
        List<RegulationEntity> regs = entry.getValue();
        if (regs.size() > 2) {
            // 첫 번째와 마지막 제외하고 삭제
            List<RegulationEntity> toDelete = regs.subList(1, regs.size() - 1);
            regulationRepository.deleteAll(toDelete);
            log.info("Cleaned up {} duplicate regulations for country: {}",
                toDelete.size(), entry.getKey());
        }
    }
}
```

**장점**:
- INSERT는 빠르게 (성능 최우선)
- 정리는 트래픽 적은 새벽에
- Diff 있는 Regulation은 절대 삭제 안함

---

### 5.2 변경 감지 정확도 향상

#### 현재: 단순 필드 비교
```java
if (!Objects.equals(oldReg.getSummary(), newReg.getSummary())) {
    return true;  // Summary 한 글자만 달라도 변경으로 인식
}
```

#### 개선: 의미 기반 비교
```java
// 텍스트 유사도 계산 (Levenshtein Distance)
int distance = StringUtils.getLevenshteinDistance(oldSummary, newSummary);
double similarity = 1.0 - (distance / (double) Math.max(oldSummary.length(), newSummary.length()));

if (similarity < 0.95) {  // 95% 미만 유사도면 변경으로 인식
    return true;
}
```

**장점**:
- 오타 수정 같은 미세한 변경 무시
- 의미 있는 변경만 Diff 생성

**단점**:
- 계산 비용 증가
- 임계값 설정 어려움

---

### 5.3 Diff 알림 기능

#### Slack/Email 알림
```java
private void createAndSaveDiff(RegulationEntity oldReg, RegulationEntity newReg) {
    DiffEntity diff = new DiffEntity();
    // ... 저장 로직

    // 알림 전송 (중요한 변경만)
    if (diff.getChangeType().equals("tax_change") ||
        diff.getChangeType().equals("tariff_change")) {
        notificationService.sendAlert(
            String.format("🚨 Important regulation change detected: %s (%s)",
                newReg.getCountry().getName(), diff.getChangeType())
        );
    }
}
```

**알림 조건**:
- Tax 변경 (세금은 항상 중요)
- Tariff 변경 (관세도 중요)
- Impact Level 2 (revised - 대규모 개정)

---

### 5.4 Diff 버전 관리

#### 문제: 한 Regulation에 여러 Diff?
```sql
-- 같은 Regulation에 대해 여러 번 변경 감지?
diff
├─ id=1, regulation_id=325, change_type='tax_change'
└─ id=2, regulation_id=325, change_type='content_change'  ← 같은 regulation_id?
```

**현재 설계**:
- 한 Regulation당 최대 1개 Diff (새로운 Regulation마다 비교)

**개선 방안**:
- Regulation 내부 필드 변경 이력 추적
- `diff_version` 컬럼 추가
- 같은 Regulation에 대한 다중 Diff 허용

---

### 5.5 AI 기반 변경 요약

#### GPT API 연동
```java
private void createAndSaveDiff(RegulationEntity oldReg, RegulationEntity newReg) {
    DiffEntity diff = new DiffEntity();

    // GPT로 변경사항 요약 생성
    String aiSummary = gptService.summarizeChanges(
        oldReg.getSummary(),
        newReg.getSummary()
    );

    diff.setOldValue(aiSummary);  // AI 생성 요약 사용
    diff.setNewValue(buildRegulationSummary(newReg));

    diffRepository.save(diff);
}
```

**예시**:
```
Old Value (AI 생성):
"The regulation previously required 10% tobacco excise tax with no age restrictions on e-cigarettes."

New Value (AI 생성):
"The updated regulation increases tobacco excise tax to 15% and introduces a minimum age of 21 for e-cigarette purchases, effective January 2026."
```

---

### 5.6 Frontend 연동 최적화

#### RegulationDetailDTO에 Diff 포함
```java
@Data
@Builder
public class RegulationDetailDTO {
    private String summary;
    private int impactLevel;
    private LocalDateTime publishedAt;

    // Diff 정보 (변경 이력)
    private String oldValue;
    private String newValue;
    private LocalDateTime detectedAt;
    private String changeType;  // ← 추가
}
```

**Service 계층 수정**:
```java
public RegulationDetailDTO getRegulationDetail(String country, LocalDate date) {
    RegulationEntity reg = // ... 조회
    DiffEntity diff = diffRepository.findByRegulationId(reg.getId()).orElse(null);

    return RegulationDetailDTO.builder()
        .summary(reg.getSummary())
        .impactLevel(reg.getImpactLevel())
        .publishedAt(reg.getPublishedAt())
        .oldValue(diff != null ? diff.getOldValue() : null)
        .newValue(diff != null ? diff.getNewValue() : null)
        .detectedAt(diff != null ? diff.getDetectedAt() : null)
        .changeType(diff != null ? diff.getChangeType() : null)  // ← 추가
        .build();
}
```

---

## 6. 배운 점 (Lessons Learned)

### 6.1 외부 시스템 의존성 최소화
- **교훈**: AI Agent 같은 외부 시스템은 통제 불가능
- **해결**: Backend에서 자체적으로 해결할 수 있는 방법 찾기
- **적용**: 변경 감지 로직을 Backend에 구현

### 6.2 데이터 이력 관리 전략
- **INSERT vs UPDATE**: 이력 보존이 중요하면 INSERT
- **중복 관리**: 실시간 필터링 vs 나중에 정리
- **선택**: 일단 모두 INSERT, 필요하면 나중에 정리

### 6.3 변경 감지 로직 설계
- **Objects.equals()**: null-safe 비교 필수
- **우선순위**: 중요한 필드 먼저 체크 (조기 종료)
- **로깅**: DEBUG 레벨로 변경 내역 상세 기록

### 6.4 샘플 데이터의 함정
- **DiffDataInitializer**: 좋은 의도였지만 실제 동작 안함
- **문제**: CommandLineRunner의 1회성 실행 한계
- **해결**: 실제 데이터 흐름에서 자동 생성하도록 설계

---

## 7. 관련 문서 (Related Documents)

- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - Redis 통합 수정
- [HIBERNATE_DETACHED_ENTITY_FIX.md](./HIBERNATE_DETACHED_ENTITY_FIX.md) - Hibernate 문제 해결
- [LOGGING_MIGRATION.md](./LOGGING_MIGRATION.md) - 로깅 마이그레이션
- [CLAUDE.md](../CLAUDE.md) - 프로젝트 개요
- [RedisMessageConsumerService.java](../src/main/java/com/airegtracer/app/service/RedisMessageConsumerService.java)

---

## 8. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|--------|------|
| 2025-11-18 | wjddu | 초안 작성 - Backend 변경 감지 기반 Diff 자동 생성 구현 |

---

**문서 종료**
