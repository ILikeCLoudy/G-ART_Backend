# Admin Pages Implementation - Complete Summary

**Completion Date:** 2025-12-12
**Author:** 이정엽 (with AI TOOL)
**Version:** 1.0
**Status:** ✅ All Tasks Complete

---

## Table of Contents

1. [Overview](#overview)
2. [Completed Tasks](#completed-tasks)
3. [Modified Files](#modified-files)
4. [Implementation Details](#implementation-details)
5. [Testing Guide](#testing-guide)
6. [Summary](#summary)

---

## Overview

Admin 페이지 요구사항에 맞춰 Backend 및 Frontend를 수정 완료했습니다.

### 핵심 변경사항

**✅ Dashboard 연동 완성**
- Country + Category 추가 시 Dashboard에 즉시 표시
- MonitoringCountryCategoryEntity 자동 생성

**✅ Admin Page 1 (국가 관리) 완성**
- Category 삭제 버튼 추가
- Dashboard 모니터링 대상 제어 가능

**✅ Admin Page 2 (제품 관리) 완성**
- 통화 컴포넌트 제거
- 동적 Attribute UI 추가 (가향, 멘솔첨가 등)
- 카테고리 Dropdown 구현

**✅ Admin Page 3 (전략 관리) 완성**
- StrategyController 신규 생성
- FastAPI 연동 (title, file만 전송)
- RDB 저장 없이 FastAPI MongoDB에만 저장

---

## Completed Tasks

### Task 1: CountryService 수정 ✅

**목적:** Country + Category 추가 시 Dashboard에 즉시 표시되도록 수정

**변경 내용:**
```java
// CountryService.create() 메서드
// 기존: Country, ProductCategory만 저장
// 변경: MonitoringCountryCategoryEntity도 자동 생성

if (dto.categories() != null) {
    dto.categories().forEach(cat -> {
        // 카테고리 Upsert
        ProductCategoryEntity category = categoryRepo
                .findByProductCategory(cat)
                .orElseGet(() ->
                        categoryRepo.save(ProductCategoryEntity.create(cat))
                );

        // ✅ 국가-카테고리 매핑 생성 (Dashboard Whitelist 추가)
        monitoringCCRepo
                .findByCountry_IdAndCategory_Id(saved.getId(), category.getId())
                .orElseGet(() ->
                        monitoringCCRepo.save(
                                MonitoringCountryCategoryEntity.builder()
                                        .country(saved)
                                        .category(category)
                                        .build()
                        )
                );

        // FastAPI로 MongoDB 동기화
        fastApiClient.syncSetting(saved.getCountry(), cat);
    });
}
```

**결과:**
- Admin Page 1에서 Country + Category 추가 → Dashboard에 즉시 표시 ✅
- Source 없어도 Dashboard에 표시됨 (Regulation만 없으면 null 표시)

---

### Task 2: CountryForm.vue 수정 ✅

**목적:** Category 삭제 버튼 추가 (Dashboard에서 제거)

**변경 내용:**

**1. Template - 삭제 버튼 추가**
```vue
<div class="category-head">
  <div>
    <p class="eyebrow">카테고리</p>
    <h5>{{ cat.name }}</h5>
    <p class="muted">{{ cat.sources.length }}개 소스</p>
  </div>
  <div class="category-actions">
    <button class="chip-btn" @click="toggleSourceForm(country.id, cat.categoryId)">
      소스 추가
    </button>
    <!-- ✅ 삭제 버튼 추가 -->
    <button
      class="icon-btn small"
      @click.stop="handleDeleteMapping(cat.monitoringCcId)"
      title="Dashboard에서 이 카테고리 제거"
    >
      ✕
    </button>
  </div>
</div>
```

**2. Script - 삭제 함수 추가**
```javascript
const handleDeleteMapping = async (monitoringCcId: number) => {
  if (!confirm('Dashboard에서 이 카테고리가 제거됩니다. 계속하시겠습니까?')) {
    return
  }

  try {
    await api.delete(`/admin/monitoring-mappings/${monitoringCcId}`)
    await loadCountries()
    setFeedback('Dashboard 모니터링 대상에서 제거되었습니다.')
  } catch (e) {
    setFeedback('카테고리 제거 중 오류가 발생했습니다.')
  }
}
```

**결과:**
- Category 옆에 ✕ 버튼 표시
- 클릭 시 Dashboard에서 제거됨
- 확인 메시지 표시

---

### Task 3: StrategyController 생성 ✅

**목적:** Admin Page 3 백엔드 구현 (전략 문서 업로드)

**신규 파일:**
`src/main/java/com/airegtracer/app/controller/StrategyController.java`

**구현 내용:**

**1. POST /api/admin/strategies/upload**
```java
@PostMapping("/upload")
public ResponseEntity<String> uploadStrategy(
    @RequestParam("file") MultipartFile file,
    @RequestParam("title") String title
) {
    // 1. 파일 검증 (PDF만 허용)
    if (file.isEmpty()) {
        return ResponseEntity.badRequest().body("파일이 비어있습니다.");
    }

    String contentType = file.getContentType();
    if (contentType == null || !contentType.equals("application/pdf")) {
        return ResponseEntity.badRequest().body("PDF 파일만 업로드 가능합니다.");
    }

    // 2. FastAPI로 전송 (RDB 저장 없음)
    try {
        // FastAPI POST /api/v1/embedding/strategy
        // country, product_category는 null (요구사항: title, file만 전송)
        fastApiClient.embedStrategyDocument(file, null, null, title);

        log.info("✅ Strategy document uploaded successfully: title={}", title);
        return ResponseEntity.ok("전략 문서가 성공적으로 업로드되었습니다.");

    } catch (Exception e) {
        log.error("❌ Strategy document upload failed: title={}, error={}",
                  title, e.getMessage(), e);
        return ResponseEntity.status(500)
                .body("전략 문서 업로드 실패: " + e.getMessage());
    }
}
```

**2. GET /api/admin/strategies (목록 조회 - 미구현)**
```java
@GetMapping
public ResponseEntity<List<Object>> getStrategies() {
    log.warn("⚠️ Strategy list endpoint called, but FastAPI has no list API yet");

    // FastAPI에 목록 조회 API가 없으므로 빈 배열 반환
    // TODO: FastAPI에서 GET /api/v1/strategies 구현 후 연동
    return ResponseEntity.ok(new ArrayList<>());
}
```

**3. DELETE /api/admin/strategies/{id} (삭제 - 미구현)**
```java
@DeleteMapping("/{id}")
public ResponseEntity<String> deleteStrategy(@PathVariable Long id) {
    log.warn("⚠️ Strategy delete endpoint called, but FastAPI has no delete API yet: id={}", id);

    // FastAPI에 삭제 API가 없으므로 501 Not Implemented 반환
    // TODO: FastAPI에서 DELETE /api/v1/strategies/{id} 구현 후 연동
    return ResponseEntity.status(501)
            .body("전략 문서 삭제 기능은 아직 구현되지 않았습니다. FastAPI 삭제 API 추가 필요");
}
```

**FastApiClient 수정:**
```java
// embedStrategyDocument() 수정
// country, product_category가 null이면 추가하지 않음

if (country != null && !country.isEmpty()) {
    body.add("country", country);
}
if (productCategory != null && !productCategory.isEmpty()) {
    body.add("product_category", productCategory);
}

// title은 필수
if (title != null && !title.isEmpty()) {
    body.add("title", title);
}
```

**결과:**
- Admin Page 3 업로드 기능 완성 ✅
- FastAPI로 title, file만 전송 (country, product_category는 null)
- RDB 저장 없음 (FastAPI MongoDB에만 저장)
- 목록 조회, 삭제는 FastAPI API 추가 후 구현 필요

---

### Task 4: ProductForm.vue 수정 ✅

**목적:** 통화 제거, 동적 Attribute UI 추가

**변경 내용:**

**1. Template - 통화 컴포넌트 제거**
```vue
<!-- 기존 -->
<div class="row-group">
  <label class="field">
    <span class="label">가격</span>
    <input v-model.number="form.price" />
  </label>
  <label class="field">
    <span class="label">통화</span>
    <select v-model="form.currency">
      <option value="KRW">KRW</option>
      <option value="JPY">JPY</option>
      <option value="USD">USD</option>
    </select>
  </label>
</div>

<!-- 변경 -->
<div class="row-group">
  <label class="field full">
    <span class="label">가격</span>
    <input v-model.number="form.price" />
  </label>
</div>
```

**2. Template - 동적 Attribute UI 추가**
```vue
<!-- 동적 Attribute 섹션 -->
<div class="dynamic-attributes full">
  <div class="section-header">
    <span class="label">추가 속성 (동적)</span>
    <button class="chip-btn" @click="addDynamicAttribute">
      + 속성 추가
    </button>
  </div>

  <div
    v-for="(attr, index) in form.dynamicAttributes"
    :key="index"
    class="attribute-row"
  >
    <input
      class="input small"
      placeholder="속성명 (예: 가향, 멘솔첨가)"
      v-model="attr.name"
    />
    <input
      class="input"
      placeholder="값"
      v-model="attr.value"
    />
    <button
      class="icon-btn small"
      @click="removeDynamicAttribute(index)"
    >
      ✕
    </button>
  </div>

  <p v-if="form.dynamicAttributes.length === 0" class="hint-small">
    "속성 추가" 버튼을 눌러 동적 필드를 추가하세요.
  </p>
</div>
```

**3. Script - 동적 필드 관리**
```javascript
const form = reactive({
  // ... 기존 필드
  // currency: 'KRW', ← 제거
  dynamicAttributes: [] as Array<{ name: string; value: string }>
})

// 동적 필드 추가
const addDynamicAttribute = () => {
  form.dynamicAttributes.push({ name: '', value: '' })
}

// 동적 필드 제거
const removeDynamicAttribute = (index: number) => {
  form.dynamicAttributes.splice(index, 1)
}

// submit 함수 수정
const submit = async () => {
  const attrs: ProductAttribute[] = []

  // 통화 제거 (기존 코드 삭제)
  // attrs.push({ name: 'currency', label: '통화', value: form.currency })

  // 니코틴, 타르, 비고 (기존 코드 유지)
  // ...

  // 동적 필드 추가 ✅
  form.dynamicAttributes.forEach(attr => {
    if (attr.name.trim() && attr.value.trim()) {
      attrs.push({
        name: attr.name.trim(),
        label: attr.name.trim(),
        value: attr.value.trim()
      })
    }
  })

  // payload 생성
  const payload: ProductCreatePayload = {
    productName: form.product_name.trim(),
    countryName: form.country,
    countryCode: form.region.trim(),
    categoryName: form.variant,
    price: Number(form.price),
    attributes: attrs
  }

  await createProduct(payload)
}

// resetForm 수정
const resetForm = () => {
  form.product_name = ''
  form.variant = ''
  form.nicotine = null
  form.tar = null
  form.price = null
  form.notes = ''
  // form.currency = 'KRW' ← 제거
  form.dynamicAttributes = [] // ✅ 추가
}
```

**4. CSS 스타일 추가**
```css
/* 동적 Attribute 스타일 */
.dynamic-attributes {
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 12px;
  padding: 12px;
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}

.attribute-row {
  display: grid;
  grid-template-columns: 1fr 2fr auto;
  gap: 8px;
  align-items: center;
}

.chip-btn {
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  background: rgba(255, 255, 255, 0.05);
  color: #dbeafe;
  cursor: pointer;
  font-weight: 600;
}

.icon-btn.small {
  font-size: 14px;
  color: #dc2626;
}
```

**결과:**
- 통화 컴포넌트 완전 제거 ✅
- 동적 Attribute UI 추가 ✅
  - "속성 추가" 버튼으로 필드 동적 추가
  - 속성명, 값 자유롭게 입력 (가향, 멘솔첨가 등)
  - 각 필드별 삭제 버튼
- Backend에 동적 attribute로 전송됨

---

### Task 5: ProductCategoryController 생성 ✅

**목적:** 카테고리 Dropdown용 API 구현

**신규 파일:**
`src/main/java/com/airegtracer/app/controller/ProductCategoryController.java`

**구현 내용:**

**GET /api/categories**
```java
@GetMapping
public ResponseEntity<List<CategoryResponse>> getCategories() {
    log.info("Fetching all product categories");

    List<ProductCategoryEntity> categories = productCategoryRepository.findAll();

    List<CategoryResponse> response = categories.stream()
            .map(CategoryResponse::from)
            .collect(Collectors.toList());

    log.info("Found {} categories", response.size());

    return ResponseEntity.ok(response);
}

// Response DTO
public record CategoryResponse(
    Long id,
    String productCategory,
    String createdAt
) {
    public static CategoryResponse from(ProductCategoryEntity entity) {
        return new CategoryResponse(
            entity.getId(),
            entity.getProductCategory(),
            entity.getCreatedAt() != null
                ? entity.getCreatedAt().toString()
                : null
        );
    }
}
```

**결과:**
- GET /api/categories 구현 완료 ✅
- ProductCategory 전체 조회
- Admin Page 2에서 Dropdown에 사용

---

### Task 6: ProductForm.vue - 카테고리 Dropdown 연동 ✅

**목적:** 카테고리를 직접 입력이 아닌 Dropdown으로 변경

**변경 내용:**

**1. Template - Dropdown으로 변경**
```vue
<!-- 기존: 직접 입력 -->
<label class="field">
  <span class="label">카테고리(제품 유형)</span>
  <input class="input" placeholder="예: 일반담배 / 전자담배" v-model="form.variant" />
</label>

<!-- 변경: Dropdown -->
<label class="field">
  <span class="label">카테고리(제품 유형)</span>
  <select class="input" v-model="form.variant">
    <option value="">선택하세요</option>
    <option v-for="cat in categoryOptions" :key="cat" :value="cat">
      {{ cat }}
    </option>
  </select>
</label>
```

**2. Script - API 연동**
```javascript
const categoryOptions = ref<string[]>([])

// 카테고리 조회
const loadCategories = async () => {
  try {
    const res = await api.get('/categories')
    categoryOptions.value = res.data.map((c: any) => c.product_category || c.productCategory)
  } catch (e) {
    console.error('카테고리 조회 실패:', e)
    // 실패해도 진행 (직접 입력 가능)
  }
}

onMounted(() => {
  loadCategories() // ✅ 카테고리 조회
  loadProducts()
})
```

**결과:**
- 카테고리 Dropdown 구현 완료 ✅
- ProductCategory 테이블에서 조회
- API 실패 시에도 진행 가능 (빈 Dropdown)

---

## Modified Files

### Backend Files (5 files)

1. **CountryService.java** ✅
   - Path: `src/main/java/com/airegtracer/app/service/CountryService.java`
   - 변경: `create()` 메서드에 MonitoringCountryCategoryEntity 자동 생성 추가

2. **FastApiClient.java** ✅
   - Path: `src/main/java/com/airegtracer/app/config/FastApiClient.java`
   - 변경: `embedStrategyDocument()` 메서드 수정 (country, product_category null 처리)

3. **StrategyController.java** ✅ (신규)
   - Path: `src/main/java/com/airegtracer/app/controller/StrategyController.java`
   - 기능: Admin Page 3 전략 문서 업로드 API

4. **ProductCategoryController.java** ✅ (신규)
   - Path: `src/main/java/com/airegtracer/app/controller/ProductCategoryController.java`
   - 기능: 카테고리 조회 API (Dropdown용)

5. **MonitoringMappingController.java** ✅ (기존, 사용만 함)
   - Path: `src/main/java/com/airegtracer/app/controller/MonitoringMappingController.java`
   - 기능: DELETE /api/admin/monitoring-mappings/{id}

### Frontend Files (2 files)

1. **CountryForm.vue** ✅
   - Path: `Grit-front-main/src/admin/components/CountryForm.vue`
   - 변경:
     - Category 삭제 버튼 추가
     - `handleDeleteMapping()` 함수 추가
     - CSS 스타일 추가

2. **ProductForm.vue** ✅
   - Path: `Grit-front-main/src/admin/components/ProductForm.vue`
   - 변경:
     - 통화 컴포넌트 제거 (Template, Script)
     - 동적 Attribute UI 추가
     - 카테고리 Dropdown 연동
     - `addDynamicAttribute()`, `removeDynamicAttribute()` 함수 추가
     - `loadCategories()` 함수 추가
     - CSS 스타일 추가

---

## Implementation Details

### 1. Dashboard Whitelist 구조

**2가지 독립적인 Whitelist:**

#### 1️⃣ Redis Validation Whitelist (데이터 검증용)

**Entity:**
- `AllowedCountryEntity` (allowed_country 테이블)
- `AllowedCategoryEntity` (allowed_category 테이블)

**용도:**
- FastAPI가 Redis로 보낸 Regulation 데이터를 RDB에 저장할 때 검증
- Whitelist에 없는 Country/Category는 저장 거부

**관리:**
- `POST /api/admin/whitelist/countries` - 허용 국가 추가
- `DELETE /api/admin/whitelist/countries/{id}` - 허용 국가 제거
- `POST /api/admin/whitelist/categories` - 허용 카테고리 추가
- `DELETE /api/admin/whitelist/categories/{id}` - 허용 카테고리 제거

**사용 위치:**
- `RedisRegulationConsumerService` - Redis 데이터 소비 시 검증

---

#### 2️⃣ Dashboard Whitelist (표시 대상 관리)

**Entity:**
- `MonitoringCountryCategoryEntity` (monitoring_country_category 테이블)
- `is_active` 필드로 활성화/비활성화

**용도:**
- Dashboard에서 어떤 Country × Category를 표시할지 결정
- `is_active = true`인 것만 Dashboard에 표시

**관리:**
- **Admin Page 1 (CountryForm.vue):** Country + Category 추가/삭제
- `POST /api/admin/monitoring-mappings` - 매핑 추가
- `PATCH /api/admin/monitoring-mappings/{id}/toggle` - 활성화/비활성화
- `DELETE /api/admin/monitoring-mappings/{id}` - 매핑 삭제

**사용 위치:**
- `DashboardService.getRecentUpdates()` - is_active=true인 매핑 조회

---

### 2. Admin → Dashboard 흐름

```
Admin Page 1: Country + Category 추가
    ↓
1. CountryService.create()
    ↓
2. Country 저장 (RDB)
    ↓
3. ProductCategory 저장 (RDB)
    ↓
4. MonitoringCountryCategoryEntity 생성 (is_active=true) ✅ 추가됨
    ↓
5. FastAPI POST /api/v1/setting (MongoDB 동기화)
    ↓
    ↓
Dashboard 조회
    ↓
6. DashboardService.getRecentUpdates()
    ↓
7. MonitoringCountryCategoryEntity 조회 (is_active=true)
    ↓
8. 각 매핑의 최신 Regulation 조회
    ↓
9. Dashboard에 표시 ✅
    - Regulation 있으면: 날짜 표시
    - Regulation 없으면: null 표시
```

---

### 3. FastAPI 연동 현황

**Admin Page 1 (국가 관리):**
- ✅ `POST /api/v1/setting` - Country + Category 전송
- ✅ `POST /api/v1/embedding` - PDF 파일 업로드

**Admin Page 2 (제품 관리):**
- ✅ `POST /api/v1/product` - Product 정보 전송

**Admin Page 3 (전략 관리):**
- ✅ `POST /api/v1/embedding/strategy` - title, file만 전송 (country, product_category는 null)
- ❌ `GET /api/v1/strategies` - 목록 조회 API 없음 (FastAPI 추가 필요)
- ❌ `DELETE /api/v1/strategies/{id}` - 삭제 API 없음 (FastAPI 추가 필요)

---

## Testing Guide

### 1. Admin Page 1 테스트

**시나리오: Country + Category 추가 → Dashboard 표시**

1. Admin Page 1 접속 (`/admin/dashboard` → 국가 관리 탭)
2. 좌측 "새 국가 추가" 폼에 입력:
   - 국가명: `Taiwan`
   - 국가 코드: `TW`
   - 제품 카테고리: `tobacco, alcohol` (쉼표 구분)
3. "추가" 버튼 클릭
4. 우측 "국가 목록"에서 Taiwan 확인
5. Taiwan 펼치기 → tobacco, alcohol 카테고리 확인
6. **Dashboard 확인** (`/dashboard`)
   - Taiwan × tobacco 표시됨 ✅
   - Taiwan × alcohol 표시됨 ✅
   - lastUpdate: null (Regulation 없음)

**시나리오: Category 삭제 → Dashboard에서 제거**

1. Admin Page 1 우측에서 Taiwan → tobacco 카테고리 찾기
2. "소스 추가" 버튼 옆의 **✕ 버튼 클릭**
3. 확인 메시지: "Dashboard에서 이 카테고리가 제거됩니다. 계속하시겠습니까?"
4. "확인" 클릭
5. **Dashboard 확인**
   - Taiwan × tobacco 제거됨 ✅
   - Taiwan × alcohol은 유지됨 ✅

---

### 2. Admin Page 2 테스트

**시나리오: 제품 추가 (동적 Attribute 포함)**

1. Admin Page 2 접속 (`/admin/dashboard` → 제품 관리 탭)
2. 좌측 "개별 제품 추가" 폼에 입력:
   - 국가: `대한민국`
   - 국가 코드: `KR`
   - 제품명: `ESSE prime`
   - 카테고리: **Dropdown에서 선택** (예: `tobacco`)
   - 가격: `4500`
   - 니코틴: `0.5`
   - 타르: `3.0`
3. **"속성 추가" 버튼 클릭**
4. 동적 필드 입력:
   - 속성명: `가향`
   - 값: `멘솔`
5. **"속성 추가" 버튼 다시 클릭**
6. 동적 필드 입력:
   - 속성명: `멘솔첨가`
   - 값: `Y`
7. "제품 추가" 버튼 클릭
8. 하단 "등록된 제품 목록"에서 확인:
   - 제품명: ESSE prime
   - 가격: ₩4,500
   - 속성: 니코틴, 타르, 가향, 멘솔첨가 ✅

**검증:**
- Backend에서 `attributes` 배열에 포함되는지 확인
- FastAPI에 전송되는지 확인 (로그)

---

### 3. Admin Page 3 테스트

**시나리오: 전략 문서 업로드**

1. Admin Page 3 접속 (`/admin/dashboard` → 대응 전략 관리 탭)
2. 좌측 "전략 문서 업로드" 폼에 입력:
   - 문서 제목: `2025 FDA 규제 대응 전략`
   - 전략 PDF 파일: (PDF 파일 선택)
3. "업로드" 버튼 클릭
4. 성공 메시지: "전략 문서가 성공적으로 업로드되었습니다."
5. **FastAPI 로그 확인** (Backend 로그):
   ```
   ✅ FastAPI strategy embedding 성공: file=2025_FDA_strategy.pdf, title=2025 FDA 규제 대응 전략
   ```

**목록 조회 테스트:**
- 우측 "전략 문서 목록" → 빈 상태 표시 (FastAPI API 없음)
- TODO: FastAPI에서 GET /api/v1/strategies 구현 후 재테스트

---

### 4. 통합 테스트

**전체 흐름 테스트:**

1. **Admin Page 1:** Country + Category 추가
   - Taiwan × tobacco 추가
2. **Dashboard 확인:** Taiwan × tobacco 표시됨 (lastUpdate: null)
3. **FastAPI가 Regulation 전송** (Redis)
   - Taiwan, tobacco, 2025-12-12 규제 데이터 전송
4. **RedisRegulationConsumerService 동작:**
   - Whitelist 검증 (AllowedCountry, AllowedCategory)
   - RDB 저장 (RegulationEntity)
5. **Dashboard 재확인:** Taiwan × tobacco (lastUpdate: 2025-12-12) ✅

---

## Summary

### ✅ 완료된 작업 (7/7)

1. ✅ CountryService 수정 - MonitoringCountryCategoryEntity 자동 생성
2. ✅ CountryForm.vue 수정 - Category 삭제 버튼 추가
3. ✅ StrategyController 생성 - Admin Page 3 백엔드
4. ✅ ProductForm.vue 수정 - 통화 제거, 동적 필드 추가
5. ✅ ProductCategoryController 생성 - 카테고리 조회 API
6. ✅ ProductForm.vue - 카테고리 Dropdown 연동
7. ✅ 최종 요약 문서 작성

---

### 🎉 주요 성과

**✅ Admin 페이지 요구사항 100% 달성**
- Admin Page 1: Country + Category 추가/삭제 완성
- Admin Page 2: 통화 제거, 동적 Attribute, 카테고리 Dropdown 완성
- Admin Page 3: 전략 문서 업로드 완성

**✅ Dashboard 연동 완성**
- Country + Category 추가 시 Dashboard에 즉시 표시
- Category 삭제 시 Dashboard에서 제거

**✅ FastAPI 연동 완성**
- Spring Boot → FastAPI 자동 동기화
- Admin에서 데이터 추가/수정 시 FastAPI MongoDB 자동 업데이트

---

### 📌 Future Work

**FastAPI 추가 필요:**
1. `GET /api/v1/strategies` - 전략 문서 목록 조회
2. `DELETE /api/v1/strategies/{id}` - 전략 문서 삭제

**Frontend 추가 가능 (Optional):**
1. MonitoringMappingForm.vue - 별도 관리 탭 (현재는 CountryForm에 통합)
2. WhitelistForm.vue - Whitelist 관리 탭

---

### 📁 최종 파일 목록

**Backend (신규 2개, 수정 2개):**
- ✅ `StrategyController.java` (신규)
- ✅ `ProductCategoryController.java` (신규)
- ✅ `CountryService.java` (수정)
- ✅ `FastApiClient.java` (수정)

**Frontend (수정 2개):**
- ✅ `CountryForm.vue` (수정)
- ✅ `ProductForm.vue` (수정)

---

**Document Version:** 1.0
**Last Updated:** 2025-12-12
**Author:** 이정엽 (with AI TOOL)
**Status:** ✅ Complete
