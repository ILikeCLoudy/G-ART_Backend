# Admin Pages Implementation Analysis

**Analysis Date:** 2025-12-12
**Analyzed By:** 이정엽 (with AI TOOL)
**Version:** 1.0

---

## Table of Contents

1. [Overview](#overview)
2. [FastAPI Integration Status](#fastapi-integration-status)
3. [Admin Page 1 Analysis](#admin-page-1-analysis)
4. [Admin Page 2 Analysis](#admin-page-2-analysis)
5. [Admin Page 3 Analysis](#admin-page-3-analysis)
6. [Dashboard Logic Issues](#dashboard-logic-issues)
7. [Implementation Roadmap](#implementation-roadmap)
8. [File Path Reference](#file-path-reference)

---

## Overview

Admin 페이지 요구사항과 현재 구현을 비교 분석하여, 수정이 필요한 부분과 Dashboard 로직에 미치는 영향을 파악했습니다.

### Quick Summary

**FastAPI 연동 상태:**
- ✅ Spring Boot → FastAPI 연동 **완전히 구현됨**
- ✅ Frontend → Spring Boot → FastAPI 자동 동기화 구조
- ✅ `FastApiClient.java`에 모든 엔드포인트 구현됨

**Admin 페이지 구현 상태:**
- 🟡 **Admin Page 1 (국가 관리)**: 부분적으로 일치 (bulk vs 단건)
- 🔴 **Admin Page 2 (제품 관리)**: 수정 필요 (통화 제거, 동적 필드 추가)
- 🔴 **Admin Page 3 (전략 관리)**: 백엔드 누락 (StrategyController 없음)

**Dashboard 영향:**
- 🔴 Dashboard 로직이 Admin Page 1 구조에 의존
- 🔴 MonitoringCountryCategoryEntity 기반 로직 검증 필요

---

## FastAPI Integration Status

### 1. FastApiClient Implementation

**File:** `src/main/java/com/airegtracer/app/config/FastApiClient.java`

| Method | FastAPI Endpoint | Purpose | Status |
|--------|------------------|---------|--------|
| `addProduct()` | `POST /api/v1/product` | 제품 정보 전송 | ✅ |
| `createSetting()` | `POST /api/v1/setting` | 모니터링 설정 생성 | ✅ |
| `deleteSetting()` | `DELETE /api/v1/setting/{id}` | 모니터링 설정 삭제 | ✅ |
| `embedDocument()` | `POST /api/v1/embedding` | 문서 임베딩 | ✅ |
| `embedStrategyDocument()` | `POST /api/v1/embedding/strategy` | 전략 문서 임베딩 | ✅ |

### 2. Spring Boot Services Integration

**MonitoringService:**
```java
// URL/RSS/API 소스 추가 시
fastApiClient.createSetting(country, category);  // POST /api/v1/setting

// PDF 파일 업로드 시
fastApiClient.embedDocument(file, country, category, name);  // POST /api/v1/embedding
```

**CountryService:**
```java
// Country + Category 생성 시
fastApiClient.syncSetting(country, categoryName);  // POST /api/v1/setting
```

**ProductService:**
```java
// Product 생성 시
fastApiClient.syncProduct(countryCode, country, productName,
                          productCategory, price, attributes);  // POST /api/v1/product
```

**✅ 결론:** Spring Boot → FastAPI 연동은 완전히 구현되어 있음. Frontend는 Spring Boot API만 호출하면 됨.

---

## Admin Page 1 Analysis

### 요구사항 (from example/adminpage1sample.jpg)

#### 좌측 - 수출 국가와 카테고리 등록
- **국가명** [string]
- **국가 코드** [string]
- **제품 카테고리** [string] (쉼표 구분)
- **FastAPI 연동:** `POST /api/v1/setting` - **단건만 가능**

#### 우측 - 국가 목록
- Country 목록 표시
- 각 Country → Category 목록
- 각 Category → Monitoring Sources (URL/PDF)
- **PDF 업로드:** `POST /api/v1/embedding` (country, product_category, file, title)

---

### 현재 구현 (CountryForm.vue)

**File:** `Grit-front-main/src/admin/components/CountryForm.vue`

#### 좌측 구현
```vue
<input v-model="newCountry.name" />        <!-- 국가명 -->
<input v-model="newCountry.code" />        <!-- 국가 코드 -->
<input v-model="newCountry.categories" />  <!-- 제품 카테고리 (쉼표 구분) -->
<button @click="handleAddCountry">추가</button>
```

**API 호출:**
```javascript
const handleAddCountry = async () => {
  const payload: CountryCreatePayload[] = [
    {
      country: name,
      code,
      categories: categoriesArray,  // 여러 카테고리
      completed: true
    }
  ]

  // Bulk API 호출
  await createCountriesBulk(payload)  // POST /countries/bulk
}
```

#### 우측 구현
```javascript
// Country 목록 조회
await api.get('/admin/dashboard/countries')  // MonitoringController

// PDF 업로드
await api.post('/admin/dashboard/sources/upload', formData)  // MonitoringService
```

**MonitoringService에서 FastAPI 자동 동기화:**
```java
// addPdfSource()
fastApiClient.embedDocument(file, country, category, name);  // ✅
```

---

### 비교 분석

| 항목 | 요구사항 | 현재 구현 | 상태 |
|------|----------|-----------|------|
| 좌측 - 국가 추가 | FastAPI `POST /api/v1/setting` (단건) | `POST /countries/bulk` → CountryService → FastAPI | 🟡 |
| 카테고리 수 | 단건 | Bulk (여러 개) | 🟡 |
| 우측 - PDF 업로드 | FastAPI `POST /api/v1/embedding` | MonitoringService → FastAPI ✅ | ✅ |
| FastAPI 동기화 | 필수 | ✅ 자동 동기화됨 | ✅ |

**🟡 부분적 불일치:**
- **요구사항:** 단건 (country 1개, category 1개)
- **현재 구현:** Bulk (country 1개, category 여러 개)

**영향 분석:**
- Frontend에서는 bulk API 사용 중
- Backend CountryService에서 각 카테고리마다 `fastApiClient.syncSetting()` 호출
- **FastAPI는 단건만 받는다고 했으므로**, 현재 구조가 요구사항과 맞음
- **문제 없음 (Backend가 루프 돌면서 단건씩 전송 중)**

---

### Admin Page 1 수정 사항

**수정 필요 없음.** 현재 구현이 요구사항을 충족함.

- Backend에서 categories를 루프 돌면서 FastAPI에 단건씩 전송 중
- Frontend는 bulk API 사용하지만, Backend에서 적절히 처리 중

---

## Admin Page 2 Analysis

### 요구사항 (from example/adminpage2sample.jpg)

#### 좌측 - 개별 제품 추가
- **country** [string] - 테이블에서 가져오기 (dropdown)
- **country_code** [string] - 관리자 직접 입력
- **product_name** [string] - 관리자 직접 입력
- **product_category** [string] - 테이블에서 가져오기 (dropdown)
- **price** [string] - 관리자 직접 입력
- **통화 컴포넌트 삭제** ❌
- **attribute** [list[dict] / JSON] - **동적 컬럼 방식 (EAV or JSON)**
- **FastAPI 연동:** `POST /api/v1/product`

#### 우측 - 대량 업로드
- UI만 구현, 기능 구현 X (Future Work)

#### 하단 - 제품 목록
- `SELECT * FROM product` 표시

---

### 현재 구현 (ProductForm.vue)

**File:** `Grit-front-main/src/admin/components/ProductForm.vue`

#### 좌측 구현
```vue
<select v-model="form.country">  <!-- 국가 dropdown -->
  <option v-for="c in countryOptions" :key="c" :value="c">{{ c }}</option>
</select>

<input v-model="form.region" />         <!-- 국가 코드 -->
<input v-model="form.product_name" />   <!-- 제품명 -->
<input v-model="form.variant" />        <!-- 카테고리 -->
<input v-model.number="form.price" />   <!-- 가격 -->

<!-- ❌ 통화 컴포넌트 (제거 필요) -->
<select v-model="form.currency">
  <option value="KRW">KRW</option>
  <option value="JPY">JPY</option>
  <option value="USD">USD</option>
</select>

<!-- 고정 필드만 있음 (동적 추가 기능 없음) -->
<input v-model.number="form.nicotine" />  <!-- 니코틴 -->
<input v-model.number="form.tar" />       <!-- 타르 -->
<textarea v-model="form.notes" />         <!-- 비고 -->
```

**submit 로직:**
```javascript
const submit = async () => {
  const attrs: ProductAttribute[] = []

  // ❌ 통화를 attribute로 추가 (제거 필요)
  attrs.push({
    name: 'currency',
    label: '통화',
    value: form.currency
  })

  // 고정 필드만 추가
  if (form.nicotine != null) {
    attrs.push({ name: 'nicotine', label: '니코틴', value: String(form.nicotine) })
  }

  if (form.tar != null) {
    attrs.push({ name: 'tar', label: '타르', value: String(form.tar) })
  }

  const payload: ProductCreatePayload = {
    productName: form.product_name,
    countryName: form.country,
    countryCode: form.region,
    categoryName: form.variant,
    price: Number(form.price),
    attributes: attrs  // ← 고정 필드만 들어감
  }

  await createProduct(payload)  // POST /api/products
}
```

**ProductService에서 FastAPI 자동 동기화:**
```java
// create()
fastApiClient.syncProduct(countryCode, country, productName,
                          productCategory, price, attributes);  // ✅
```

---

### 비교 분석

| 항목 | 요구사항 | 현재 구현 | 상태 |
|------|----------|-----------|------|
| 국가 | Dropdown | ✅ Dropdown | ✅ |
| 국가 코드 | 직접 입력 | ✅ 직접 입력 | ✅ |
| 제품명 | 직접 입력 | ✅ 직접 입력 | ✅ |
| 카테고리 | Dropdown (테이블) | ❌ 직접 입력 | 🔴 |
| 가격 | 직접 입력 | ✅ 직접 입력 | ✅ |
| **통화** | **삭제** | ❌ **Dropdown + attribute 저장** | 🔴 |
| **동적 attribute** | **필수** | ❌ **고정 필드만** | 🔴 |
| FastAPI 동기화 | 필수 | ✅ 자동 동기화됨 | ✅ |

**🔴 수정 필요:**
1. **통화 컴포넌트 제거**
2. **동적 attribute UI 추가** (니코틴, 타르 외에 가향, 멘솔첨가 등 동적 추가 가능)
3. **카테고리 Dropdown 구현** (ProductCategory 테이블에서 조회)

---

### Admin Page 2 수정 사항

#### 1. 통화 컴포넌트 제거

**삭제할 코드:**

**Template (라인 50-57):**
```vue
<!-- 삭제 -->
<label class="field">
  <span class="label">통화</span>
  <select class="input" v-model="form.currency">
    <option value="KRW">KRW</option>
    <option value="JPY">JPY</option>
    <option value="USD">USD</option>
  </select>
</label>
```

**Script - form 초기화 (라인 225):**
```javascript
const form = reactive({
  // ...
  currency: 'KRW',  // ← 삭제
  // ...
})
```

**Script - submit (라인 309-314):**
```javascript
// 삭제
attrs.push({
  name: 'currency',
  label: '통화',
  value: form.currency
})
```

**Script - resetForm (라인 395):**
```javascript
form.currency = 'KRW'  // ← 삭제
```

---

#### 2. 동적 Attribute UI 추가

**추가할 기능:**

1. **"속성 추가" 버튼**
2. **동적 필드 목록 표시**
3. **각 필드: 필드명 입력, 값 입력, 삭제 버튼**

**구현 방안:**

```vue
<template>
  <!-- 기존 니코틴, 타르는 그대로 유지 -->

  <!-- 동적 Attribute 섹션 추가 -->
  <div class="dynamic-attributes">
    <div class="section-header">
      <span class="label">추가 속성 (동적)</span>
      <button class="chip-btn" type="button" @click="addDynamicAttribute">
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
        type="button"
        @click="removeDynamicAttribute(index)"
      >
        ✕
      </button>
    </div>

    <p v-if="form.dynamicAttributes.length === 0" class="hint-small">
      "속성 추가" 버튼을 눌러 동적 필드를 추가하세요.
    </p>
  </div>
</template>

<script setup lang="ts">
const form = reactive({
  // ... 기존 필드
  dynamicAttributes: [] as Array<{ name: string; value: string }>
})

const addDynamicAttribute = () => {
  form.dynamicAttributes.push({ name: '', value: '' })
}

const removeDynamicAttribute = (index: number) => {
  form.dynamicAttributes.splice(index, 1)
}

const submit = async () => {
  const attrs: ProductAttribute[] = []

  // 고정 필드 (니코틴, 타르, 비고)
  if (form.nicotine != null) {
    attrs.push({ name: 'nicotine', label: '니코틴', value: String(form.nicotine) })
  }
  if (form.tar != null) {
    attrs.push({ name: 'tar', label: '타르', value: String(form.tar) })
  }
  if (form.notes) {
    attrs.push({ name: 'notes', label: '비고', value: form.notes.trim() })
  }

  // 동적 필드 추가
  form.dynamicAttributes.forEach(attr => {
    if (attr.name.trim() && attr.value.trim()) {
      attrs.push({
        name: attr.name.trim(),
        label: attr.name.trim(),
        value: attr.value.trim()
      })
    }
  })

  // ...
}

const resetForm = () => {
  // ... 기존 리셋
  form.dynamicAttributes = []
}
</script>
```

---

#### 3. 카테고리 Dropdown 구현

**현재:** 직접 입력
**변경:** ProductCategory 테이블에서 조회하여 dropdown

```vue
<template>
  <label class="field">
    <span class="label">카테고리(제품 유형)</span>
    <select class="input" v-model="form.variant">
      <option v-for="cat in categoryOptions" :key="cat" :value="cat">
        {{ cat }}
      </option>
    </select>
  </label>
</template>

<script setup lang="ts">
const categoryOptions = ref<string[]>([])

const loadCategories = async () => {
  try {
    const res = await api.get('/api/categories')  // ProductCategoryController 필요
    categoryOptions.value = res.data.map((c: any) => c.productCategory)
  } catch (e) {
    console.error('카테고리 조회 실패:', e)
  }
}

onMounted(() => {
  loadCategories()
  loadProducts()
})
</script>
```

**Backend 추가 필요:**
```java
@RestController
@RequestMapping("/api/categories")
public class ProductCategoryController {

    @GetMapping
    public ResponseEntity<List<ProductCategoryDTO>> getCategories() {
        // ProductCategory 전체 조회
    }
}
```

---

## Admin Page 3 Analysis

### 요구사항 (from example/adminpage3sample.jpg)

#### 좌측 - 전략 문서 업로드
- **title** [string] - 관리자 직접 입력
- **file** [$binary] - PDF 파일 업로드
- **FastAPI 연동:** `POST /api/v1/embedding/strategy` (title, file)
- **RDB 저장 불필요** ❌

#### 우측 - 전략 문서 목록
- 업로드된 문서 리스트 표시

---

### 현재 구현 (StrategyForm.vue)

**File:** `Grit-front-main/src/admin/components/StrategyForm.vue`

#### 좌측 구현
```vue
<input v-model="newStrategy.title" />  <!-- 문서 제목 -->
<input type="file" @change="handleFileChange" />  <!-- PDF 파일 -->
<button @click="handleUploadStrategy">업로드</button>
```

**API 호출:**
```javascript
const handleUploadStrategy = async () => {
  const formData = new FormData()
  formData.append('file', newStrategy.file!)
  formData.append('title', newStrategy.title.trim())

  // ❌ 백엔드 엔드포인트가 존재하지 않음
  await api.post('/admin/strategies/upload', formData)
}
```

#### 우측 구현
```javascript
// ❌ 백엔드 엔드포인트가 존재하지 않음
const loadStrategies = async () => {
  const res = await api.get('/admin/strategies')
  strategies.value = res.data || []
}
```

---

### 비교 분석

| 항목 | 요구사항 | 현재 구현 | 상태 |
|------|----------|-----------|------|
| title 입력 | 필수 | ✅ 구현됨 | ✅ |
| file 업로드 | 필수 | ✅ 구현됨 | ✅ |
| FastAPI 연동 | `POST /api/v1/embedding/strategy` | ❌ **백엔드 없음** | 🔴 |
| RDB 저장 | 불필요 | ❌ **백엔드 없음** | 🔴 |
| Backend Controller | 필요 | ❌ **StrategyController 없음** | 🔴 |

**🔴 수정 필요:**
- **StrategyController 생성 필요**
- **RDB 저장 없이 FastAPI로만 전송**

---

### Admin Page 3 수정 사항

#### 1. StrategyController 생성

**File:** `src/main/java/com/airegtracer/app/controller/StrategyController.java`

```java
package com.airegtracer.app.controller;

import com.airegtracer.app.config.FastApiClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * @className : StrategyController
 * @description : 전략 문서 관리 Admin API
 *
 * @author wjddu
 * @Date 2025-12-12
 * @version 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/strategies")
@RequiredArgsConstructor
@Tag(name = "Admin - Strategy", description = "전략 문서 관리 API")
public class StrategyController {

    private final FastApiClient fastApiClient;

    /**
     * 전략 문서 업로드 (FastAPI로만 전송, RDB 저장 없음)
     * POST /api/admin/strategies/upload
     *
     * @param file PDF 파일
     * @param title 문서 제목
     * @return 성공 메시지
     */
    @Operation(
        summary = "전략 문서 업로드",
        description = "전략 PDF 파일을 FastAPI로 전송하여 임베딩 처리합니다.\n\n" +
                      "**주의:** RDB에 저장되지 않으며, FastAPI MongoDB에만 저장됩니다."
    )
    @PostMapping("/upload")
    public ResponseEntity<String> uploadStrategy(
        @RequestParam("file") MultipartFile file,
        @RequestParam("title") String title
    ) {
        log.info("Uploading strategy document: title={}, fileName={}",
                 title, file.getOriginalFilename());

        // 파일 검증
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("파일이 비어있습니다.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.equals("application/pdf")) {
            return ResponseEntity.badRequest().body("PDF 파일만 업로드 가능합니다.");
        }

        // FastAPI로 전송 (RDB 저장 없음)
        try {
            // FastAPI POST /api/v1/embedding/strategy
            fastApiClient.embedStrategyDocument(file, null, null, title);

            log.info("✅ Strategy document uploaded successfully: title={}", title);
            return ResponseEntity.ok("전략 문서가 성공적으로 업로드되었습니다.");

        } catch (Exception e) {
            log.error("❌ Strategy document upload failed: title={}, error={}",
                      title, e.getMessage());
            return ResponseEntity.status(500).body("전략 문서 업로드 실패: " + e.getMessage());
        }
    }

    /**
     * 전략 문서 목록 조회
     * GET /api/admin/strategies
     *
     * 주의: 현재 FastAPI에서 목록 조회 API가 없으므로,
     *       이 엔드포인트는 빈 배열을 반환하거나 제거 필요
     */
    @Operation(
        summary = "전략 문서 목록 조회",
        description = "업로드된 전략 문서 목록을 조회합니다.\n\n" +
                      "**주의:** 현재 FastAPI에 목록 조회 API가 없어서 빈 배열 반환"
    )
    @GetMapping
    public ResponseEntity<?> getStrategies() {
        log.warn("⚠️ Strategy list endpoint is not implemented yet");

        // FastAPI에 목록 조회 API가 없으므로 빈 배열 반환
        return ResponseEntity.ok(new java.util.ArrayList<>());
    }
}
```

---

#### 2. FastApiClient 수정 (country, product_category 처리)

**Issue:**
`embedStrategyDocument()`가 country, product_category를 요구하지만,
Admin Page 3 요구사항에는 title, file만 있음.

**해결 방안 1:** FastAPI 요구사항 확인
- FastAPI가 country, product_category를 필수로 요구하는지 확인
- 필수가 아니라면 null 전송

**해결 방안 2:** StrategyController에서 기본값 설정
```java
fastApiClient.embedStrategyDocument(file, "global", "strategy", title);
```

**해결 방안 3:** Frontend에서 country, category 입력받기
- Admin Page 3 UI에 country, category dropdown 추가

**권장:** FastAPI 팀에 확인 후 결정

---

## Dashboard Logic Issues

### 현재 Dashboard 로직

**DashboardService (getRecentUpdates):**

```java
public List<RecentUpdateItemDTO> getRecentUpdates() {
    // 1. 활성화된 모니터링 매핑 조회 (MonitoringCountryCategoryEntity)
    List<MonitoringCountryCategoryEntity> mappings =
        mappingRepository.findAllActiveWithCountryAndCategory();

    List<RecentUpdateItemDTO> result = new ArrayList<>();

    // 2. 각 매핑별로 최신 규제 조회
    for (MonitoringCountryCategoryEntity mapping : mappings) {
        String countryName = mapping.getCountry().getCountry();
        String categoryName = mapping.getCategory().getProductCategory();

        // 해당 국가 + 카테고리의 최신 규제 조회
        List<RegulationEntity> regulations = regulationRepository
            .findByCountryNameAndCategoryName(countryName, categoryName);

        // 최신 규제가 있으면 날짜 표시, 없으면 null
        String lastUpdateStr = null;
        if (!regulations.isEmpty()) {
            LocalDate lastUpdate = regulations.get(0).getLastUpdate();
            lastUpdateStr = lastUpdate.equals(today) ? "today" : lastUpdate.toString();
        }

        result.add(RecentUpdateItemDTO.builder()
                .lastUpdate(lastUpdateStr)
                .country(countryName)
                .productCategory(categoryName)
                .build());
    }

    return result;
}
```

---

### Admin Page 1과의 관계

**Admin Page 1 동작:**
1. 관리자가 Country + Category 추가
2. CountryService에서 Country, ProductCategory 저장
3. **MonitoringCountryCategoryEntity 생성 (is_active=true)**
4. FastAPI에 `POST /api/v1/setting` 전송

**Dashboard 동작:**
1. MonitoringCountryCategoryEntity에서 **is_active=true**인 매핑 조회
2. 각 매핑의 Country × Category에 해당하는 Regulation 조회
3. 최신 Regulation의 날짜 표시

---

### 문제점 분석

**🟡 잠재적 문제:**

1. **MonitoringCountryCategoryEntity 생성 시점**
   - Admin Page 1에서 Country + Category 추가 시 자동 생성되는가?
   - 아니면 MonitoringSource 추가 시 생성되는가?

2. **Dashboard는 Whitelist인가?**
   - Dashboard는 is_active=true인 매핑만 표시
   - Admin에서 Country + Category 추가하면 자동으로 Dashboard에 표시되는가?

3. **Regulation 데이터 없을 때**
   - Dashboard에서 null 표시
   - 사용자가 혼란스러울 수 있음

---

### MonitoringCountryCategoryEntity 생성 시점 확인

**Case 1: CountryService (Country + Category 추가 시)**

**File:** `src/main/java/com/airegtracer/app/service/CountryService.java`

```java
// CountryService에서는 MonitoringCountryCategoryEntity 생성 안 함
// Country, ProductCategory만 저장
```

**Case 2: MonitoringService (Source 추가 시)**

**File:** `src/main/java/com/airegtracer/app/service/MonitoringService.java`

```java
// addSource()
MonitoringCountryCategoryEntity cc = monitoringCcRepository
    .findByCountry_IdAndCategory_Id(req.countryId(), req.categoryId())
    .orElseGet(() -> {
        MonitoringCountryCategoryEntity created = MonitoringCountryCategoryEntity.builder()
            .country(country)
            .category(category)
            .build();
        return monitoringCcRepository.save(created);  // ← 생성 시점
    });
```

**✅ 결론:**
- **MonitoringCountryCategoryEntity는 Source 추가 시 생성됨**
- **Country + Category만 추가하면 Dashboard에 표시 안 됨**
- **Source (URL or PDF) 추가해야 Dashboard에 표시됨**

---

### Dashboard 로직 수정 필요 여부

**현재 로직:**
- MonitoringCountryCategoryEntity 기반 (Source 있는 것만)
- Source 없으면 Dashboard에 표시 안 됨

**요구사항 확인 필요:**
1. **Admin Page 1에서 Country + Category 추가만 하면 Dashboard에 표시되어야 하는가?**
   - Yes → MonitoringCountryCategoryEntity를 CountryService에서 생성해야 함
   - No → 현재 로직 유지 (Source 추가해야 표시됨)

2. **Dashboard는 Whitelist 역할인가?**
   - Yes → is_active=true인 매핑만 표시
   - No → 모든 Country × Category 조합 표시?

**권장 사항:**
- 사용자(교수님)께 확인 필요
- Dashboard 목적과 Admin Page 1 목적이 명확해야 함

---

## Implementation Roadmap

### Phase 1: Admin Page 2 수정 (High Priority)

**작업 항목:**
1. ✅ 통화 컴포넌트 제거 (Template, Script)
2. ✅ 동적 Attribute UI 추가 (속성 추가 버튼, 필드 목록)
3. ✅ 카테고리 Dropdown 구현 (ProductCategory 조회)
4. ✅ ProductCategoryController 생성 (GET /api/categories)

**예상 시간:** 2-3 hours

---

### Phase 2: Admin Page 3 구현 (High Priority)

**작업 항목:**
1. ✅ StrategyController 생성
2. ✅ POST /api/admin/strategies/upload 구현
3. ✅ FastAPI 연동 (embedStrategyDocument)
4. ✅ GET /api/admin/strategies 구현 (빈 배열 반환 or 제거)
5. ✅ FastAPI 요구사항 확인 (country, product_category 필수 여부)

**예상 시간:** 2 hours

---

### Phase 3: Dashboard 로직 검증 (Medium Priority)

**작업 항목:**
1. ✅ MonitoringCountryCategoryEntity 생성 시점 검증
2. ✅ Dashboard 표시 조건 명확화
3. ✅ 사용자 요구사항 확인
4. ✅ 필요 시 CountryService 수정

**예상 시간:** 1-2 hours

---

### Phase 4: Admin Page 1 미세 조정 (Low Priority)

**작업 항목:**
1. ✅ 단건 vs Bulk 방식 최종 확인
2. ✅ 필요 시 UI 수정 (현재는 수정 불필요)

**예상 시간:** 30 minutes

---

### Phase 5: 통합 테스트 (High Priority)

**작업 항목:**
1. ✅ Admin Page 1 → Dashboard 연동 테스트
2. ✅ Admin Page 2 → Product 저장 → FastAPI 동기화 테스트
3. ✅ Admin Page 3 → FastAPI Strategy 업로드 테스트
4. ✅ Dashboard에서 Regulation 표시 확인

**예상 시간:** 2-3 hours

---

## File Path Reference

### Frontend Files

```
C:\workspace\TeamProJect\Grit-front-main\src\
├── admin\
│   ├── components\
│   │   ├── CountryForm.vue          [Admin Page 1 - 국가 관리]
│   │   ├── ProductForm.vue          [Admin Page 2 - 제품 관리] 🔴 수정 필요
│   │   └── StrategyForm.vue         [Admin Page 3 - 전략 관리] 🔴 수정 필요
│   └── api.ts
└── axios.ts
```

### Backend Files

```
C:\workspace\TeamProJect\src\main\java\com\airegtracer\app\
├── controller\
│   ├── DashboardController.java
│   ├── MonitoringController.java
│   ├── CountryController.java
│   ├── ProductController.java
│   └── StrategyController.java       🔴 생성 필요
├── service\
│   ├── DashboardService.java         🟡 검증 필요
│   ├── MonitoringService.java
│   ├── CountryService.java
│   └── ProductService.java
├── config\
│   └── FastApiClient.java            ✅ 완전 구현됨
└── entity\
    └── MonitoringCountryCategoryEntity.java
```

---

## Conclusion

### Key Findings

1. **✅ FastAPI 연동은 완전히 구현됨**
   - Spring Boot → FastAPI 자동 동기화
   - Frontend는 Spring Boot API만 호출하면 됨

2. **🔴 Admin Page 2 수정 필요**
   - 통화 컴포넌트 제거
   - 동적 Attribute UI 추가

3. **🔴 Admin Page 3 백엔드 누락**
   - StrategyController 생성 필요
   - RDB 저장 없이 FastAPI로만 전송

4. **🟡 Dashboard 로직 검증 필요**
   - MonitoringCountryCategoryEntity 생성 시점
   - Admin Page 1과의 연동 방식

---

### Next Steps

**Immediate Actions:**
1. Admin Page 2 수정 (통화 제거, 동적 필드)
2. StrategyController 생성 (Admin Page 3)
3. Dashboard 로직 검증 (사용자 요구사항 확인)

**Questions for User:**
1. Dashboard는 Source가 있는 Country × Category만 표시해야 하는가?
2. Admin Page 3에서 FastAPI는 country, product_category를 필수로 요구하는가?

---

**Document Version:** 1.0
**Last Updated:** 2025-12-12
**Author:** 이정엽 (with AI TOOL)
**Status:** Complete
