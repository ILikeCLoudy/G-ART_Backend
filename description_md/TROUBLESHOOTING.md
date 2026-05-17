# Troubleshooting: Frontend Dashboard 데이터 미표시 문제 해결

## 📋 문서 개요
- **작업 일시:** 2025-11-14
- **문제 발생 위치:** Grit-front-main (Vue3 Frontend) → Spring Boot Backend 연동
- **주요 증상:** Dashboard 페이지에서 API 데이터가 표시되지 않고 fallback 값만 표시됨

---

## 🔴 문제 상황

### 증상
Frontend Dashboard 페이지에서 통계 데이터가 실제 API 응답 값이 아닌 하드코딩된 fallback 값으로 표시됨:
- **Countries:** 12 (실제: 1)
- **Critical Alerts:** 3 (실제: 0)
- **Recent Changes:** 2 (실제: 1)

### 사용자 보고
> "근데 이렇게 해도 front에 전달되는게 없었나본데? 값이 안바뀌어"

### 환경 정보
- **Backend:** Spring Boot 3.5.7 (Java 21) - `http://localhost:8085`
- **Frontend:** Vue 3.5.24 + Vite - `http://localhost:5173`
- **Database:** MySQL (port 3302)
- **Cache:** Redis (port 6379)

---

## 🔍 원인 분석

### 1단계: Backend API 정상 동작 확인
```bash
# curl 테스트 결과
curl -X GET "http://localhost:8085/api/dashboard/statistics"

# 응답 (정상)
{
  "total_countries": 1,
  "high_risk_countries": 0,
  "total_regulations": 1,
  "last_received_date": "2025-11-14T11:17:13.600731",
  "recent_updates": [
    {
      "country": "Australia",
      "date": "2023-10-01T00:00:00",
      "impact_level": 1
    }
  ]
}
```
**결과:** ✅ Backend API는 정상 동작

### 2단계: Frontend 코드 분석
**파일:** `Grit-front-main/src/views/Dashboard.vue`

```typescript
// Line 185-201
const loadDashboardStatistics = async () => {
  try {
    const response = await api.get('/dashboard/statistics')
    dashboardStats.value = response.data
    console.log('[Dashboard] Statistics loaded:', dashboardStats.value)
  } catch (error) {
    console.error('[Dashboard] Failed to load statistics:', error)
    // Fallback to mock data
    dashboardStats.value = {
      total_countries: 12,      // ← 화면에 표시된 값
      high_risk_countries: 3,   // ← 화면에 표시된 값
      total_regulations: 2,     // ← 화면에 표시된 값
      last_received_date: new Date().toISOString(),
      recent_updates: []
    }
  }
}
```
**결과:** catch 블록의 fallback 데이터가 화면에 표시 → API 호출 실패 추정

### 3단계: Axios 설정 확인
**파일:** `Grit-front-main/src/axios.ts`

```typescript
// Line 5-9
const apiRootRaw = import.meta.env.VITE_API_BASE_URL ?? ''
const apiRoot = apiRootRaw.replace(/\/$/, '')
const baseURL = apiRoot || '/api'
```
**파일:** `Grit-front-main/.env` (수정 전)

```bash
# Spring Boot
VITE_API_BASE_URL=https://grit.skala25a.project.skala-ai.com/api
```

### 🎯 Root Cause 발견
Frontend `.env` 파일이 **Production 서버**를 가리키고 있어, 로컬 Spring Boot 서버와 통신 불가능

**호출 시도 URL:** `https://grit.skala25a.project.skala-ai.com/api/dashboard/statistics` (실패)
**실제 Backend URL:** `http://localhost:8085/api/dashboard/statistics` (정상)

---

## ✅ 수정 전략

### 전략 요약
`.env` 파일의 API Base URL을 로컬 개발 환경으로 변경

### 수정 이유
1. **환경 분리:** 개발 환경에서는 localhost를 사용해야 함
2. **CORS 정책:** Production URL은 CORS 설정이 다를 수 있음
3. **데이터 일관성:** 로컬 DB 데이터와 연동 필요

### 예상 효과
- Frontend가 로컬 Spring Boot API를 정상 호출
- 실제 MySQL 데이터가 Dashboard에 표시
- 개발/디버깅 효율성 증가

---

## 🔧 수정 내역

### 파일: `Grit-front-main/.env`

#### 수정 전
```bash
# .env.development
VITE_USE_MOCK=false
# Spring Boot
VITE_API_BASE_URL=https://grit.skala25a.project.skala-ai.com/api
VITE_FASTAPI_BASE_URL=https://grit.skala25a.project.skala-ai.com/fastapi/
```

#### 수정 후
```bash
# .env.development
VITE_USE_MOCK=false
# Spring Boot (Local Development)
VITE_API_BASE_URL=http://localhost:8085/api
# FastAPI (Production - change to localhost if running locally)
VITE_FASTAPI_BASE_URL=https://grit.skala25a.project.skala-ai.com/fastapi/
```

### 주요 변경사항
| 항목 | 수정 전 | 수정 후 |
|------|---------|---------|
| `VITE_API_BASE_URL` | `https://grit.skala25a.project.skala-ai.com/api` | `http://localhost:8085/api` |
| 주석 | `# Spring Boot` | `# Spring Boot (Local Development)` |

---

## 🧪 검증 단계

### 1. Frontend Dev Server 재시작 (필수)
```bash
# Vite는 .env 파일을 시작 시에만 읽기 때문에 재시작 필요
cd Grit-front-main
# Ctrl+C로 기존 서버 중지 후
npm run dev
```

### 2. Browser Console 확인
```javascript
// 예상 로그
[Dashboard] Statistics loaded: {
  total_countries: 1,
  high_risk_countries: 0,
  total_regulations: 1,
  last_received_date: "2025-11-14T11:17:13.600731",
  recent_updates: [...]
}
```

### 3. Dashboard UI 확인
**예상 결과:**
- **Countries:** 1 (이전: 12)
- **Critical Alerts:** 0 (이전: 3)
- **Recent Changes:** 1 (이전: 2)
- **Recent Updates 테이블:** Australia 표시 (2023-10-01, pending)

### 4. Network 탭 확인
```
Request URL: http://localhost:8085/api/dashboard/statistics
Status: 200 OK
Response: {total_countries: 1, high_risk_countries: 0, ...}
```

---

## 📊 결과

### 예상 결과 (Frontend 재시작 후)

#### ✅ 성공 시나리오
- Dashboard 통계 카드에 실제 API 데이터 표시
- Recent Updates 테이블에 Australia 항목 표시
- Browser Console에 성공 로그 출력
- Network 탭에서 200 OK 응답 확인

#### ⚠️ 추가 점검 사항
만약 여전히 데이터가 표시되지 않는다면:

1. **Backend 로그 확인:**
   ```bash
   # Spring Boot 로그에서 API 호출 확인
   # RequestLoggingFilter가 있으므로 요청이 찍혀야 함
   ```

2. **CORS 에러 확인:**
   ```javascript
   // Browser Console에서 CORS 에러 확인
   // CorsConfig.java에 localhost:5173이 등록되어 있어야 함
   ```

3. **Redis → MySQL 데이터 흐름 확인:**
   ```sql
   -- MySQL에 실제 데이터가 있는지 확인
   SELECT COUNT(*) FROM country;
   SELECT COUNT(*) FROM regulation WHERE created_at > NOW() - INTERVAL 24 HOUR;
   ```

---

## 🔗 관련 파일

### Frontend
- `Grit-front-main/.env` - API Base URL 설정
- `Grit-front-main/src/axios.ts` - Axios 인스턴스 설정
- `Grit-front-main/src/views/Dashboard.vue` - Dashboard 컴포넌트

### Backend
- `src/main/java/com/airegtracer/app/controller/DashboardController.java` - API 엔드포인트
- `src/main/java/com/airegtracer/app/service/DashboardService.java` - 비즈니스 로직
- `src/main/java/com/airegtracer/app/config/CorsConfig.java` - CORS 설정
- `src/main/java/com/airegtracer/app/dto/DashboardDTO.java` - 응답 DTO

---

## 📝 교훈 및 개선 방안

### 교훈
1. **환경 변수 관리의 중요성:** 개발/운영 환경 분리 필수
2. **Fallback 데이터의 양날의 검:** 에러를 숨겨 디버깅을 어렵게 만들 수 있음
3. **체계적인 디버깅:** Backend → Network → Frontend 순서로 점진적 확인

### 개선 방안

#### 1. 환경별 .env 파일 분리
```bash
# 제안 구조
.env.development.local  # 로컬 개발 (git ignore)
.env.development        # 개발 환경 기본값
.env.production         # 운영 환경
```

#### 2. API 에러 처리 개선
```typescript
// Dashboard.vue 개선안
const loadDashboardStatistics = async () => {
  try {
    const response = await api.get('/dashboard/statistics')
    dashboardStats.value = response.data
    console.log('[Dashboard] Statistics loaded:', dashboardStats.value)
  } catch (error) {
    console.error('[Dashboard] Failed to load statistics:', error)

    // ❌ 기존: 조용히 fallback 데이터 표시
    // ✅ 개선: 사용자에게 에러 알림 + 재시도 옵션
    alert('Failed to load dashboard data. Please check your network.')

    // 개발 환경에서만 fallback 사용
    if (import.meta.env.DEV) {
      dashboardStats.value = { /* fallback */ }
    }
  }
}
```

#### 3. Health Check 엔드포인트 추가
```java
// HealthController.java (제안)
@RestController
@RequestMapping("/api/health")
public class HealthController {
    @GetMapping
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "timestamp", LocalDateTime.now().toString()
        ));
    }
}
```

Frontend에서 앱 시작 시 health check 호출:
```typescript
// App.vue
onMounted(async () => {
  try {
    await api.get('/health')
    console.log('✅ Backend connection OK')
  } catch {
    console.error('❌ Backend connection failed')
    // 사용자에게 알림
  }
})
```

---

## 🚀 다음 단계

### 즉시 수행
1. ✅ Frontend dev server 재시작
2. ✅ Browser에서 Dashboard 페이지 새로고침
3. ✅ 실제 데이터 (1, 0, 1) 표시 확인

### 추가 작업 (선택)
1. Redis → Spring Boot 스케줄러 동작 확인
2. Python AI Agent와의 통합 테스트
3. 환경별 .env 파일 구조 개선
4. API 에러 처리 UI 개선

---

## 📚 참고 자료

### 관련 문서
- [CLAUDE.md](CLAUDE.md) - 프로젝트 전체 가이드
- [Vite Environment Variables](https://vitejs.dev/guide/env-and-mode.html)
- [Spring Boot CORS Configuration](https://docs.spring.io/spring-boot/docs/current/reference/html/web.html#web.cors)

### 이전 작업 이력
1. DTO `@JsonProperty` 추가 (snake_case 호환성)
2. Redis 직렬화 문제 해결 (`StringRedisTemplate` 사용)
3. DashboardService 구현 (24시간 통계 조회)
4. Frontend Dashboard.vue API 연동 코드 추가

---

---

## 🔄 추가 문제: CountryDetail 페이지 API 미연동

### 증상
- CountryDetail 페이지(`/country/Australia`)도 Mock 데이터만 표시
- Tax Information, Affected Products가 실제 API 데이터 미반영

### 원인
`Grit-front-main/src/views/CountryDetail.vue`가 Vuex store에서만 데이터를 가져오고 Spring Boot API를 호출하지 않음

### 해결
**파일: `Grit-front-main/src/views/CountryDetail.vue`**

```typescript
// 추가된 코드
import api from '@/axios'  // Spring Boot API

const regulationDetail = ref<{...} | null>(null)

const loadRegulationDetail = async (countryName: string, date?: string) => {
  try {
    const params = date ? { date } : {}
    const response = await api.get(`/regulations/${countryName}`, { params })
    regulationDetail.value = response.data
  } catch (error) {
    console.error('[CountryDetail] Failed to load regulation:', error)
  }
}

// Component mount 시 API 호출
onMounted(async () => {
  if (countryId.value) {
    await loadRegulationDetail(countryId.value)
  }
})

// 날짜 변경 시 API 재호출
watch(() => store.selectedDate, async (newDate) => {
  if (countryId.value && newDate) {
    const dateOnly = newDate.split(' ')[0]
    await loadRegulationDetail(countryId.value, dateOnly)
  }
})
```

**Computed 속성 업데이트:**
```typescript
const regulations = computed(() => {
  if (regulationDetail.value) {
    // Use API data
    return {
      new: {
        title: regulationDetail.value.new_value || 'No data',
        date: regulationDetail.value.published_at || 'N/A',
        textEnglish: regulationDetail.value.new_value || ''
      },
      previous: {
        title: regulationDetail.value.old_value || 'No data',
        date: regulationDetail.value.detected_at || 'N/A',
        textEnglish: regulationDetail.value.old_value || ''
      }
    }
  }
  // Fallback to mock
  return store.getRegulationsByCountryId(countryId.value)
})

const taxInfo = computed(() => {
  if (regulationDetail.value) {
    return {
      customsDuty: regulationDetail.value.tariff
        ? `${(regulationDetail.value.tariff * 100).toFixed(0)}%`
        : 'N/A',
      nationalTax: regulationDetail.value.tax
        ? `${(regulationDetail.value.tax * 100).toFixed(0)}%`
        : 'N/A',
      affectedProducts: regulationDetail.value.product_names || []
    }
  }
  return store.getTaxInfoByCountryId(countryId.value)
})
```

### 검증
```bash
# 1. Backend 실행 확인
curl http://localhost:8085/api/regulations/Australia
# → 200 OK 확인

# 2. Frontend 재시작
cd Grit-front-main
npm run dev

# 3. CountryDetail 페이지 접속
# http://localhost:5173/country/Australia

# 4. Browser Console 확인
# [CountryDetail] Regulation loaded: {impact_level: ..., tax: ..., ...}
```

---

## ✍️ 작성 정보
- **작성자:** 이정엽
- **작성일:** 2025-11-14
- **문서 버전:** 1.1
- **검토 상태:** 초안
- **최종 수정:** 2025-11-14 (CountryDetail API 연동 추가)

**Note:** 이 문서는 실제 문제 해결 과정을 기록한 것입니다. 프로젝트에 유사한 문제가 발생할 경우 참고용으로 사용하시기 바랍니다.
