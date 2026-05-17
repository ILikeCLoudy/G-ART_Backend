# Redis 샘플 데이터 빠른 시작 가이드

## ✅ 문제 해결 완료

### 이전 문제
- `No results found for job_id` - monitoring:results 키가 제대로 저장되지 않음
- PowerShell 스크립트 변수 할당 문제

### 해결
- PowerShell 변수에 JSON 문자열을 먼저 할당 후 redis-cli로 전달
- FLUSHDB로 깨끗하게 시작
- 5개 국가 데이터 + 2개 Job 생성

---

## 🚀 빠른 실행

### PowerShell에서 실행:
```powershell
powershell -ExecutionPolicy Bypass -File redis-insert.ps1
```

### 예상 출력:
```
==========================================
Redis Sample Data Insertion Script
Multiple Countries Dataset
==========================================

1. Cleaning existing data...
   OK - Database cleared

2. Inserting monitoring:results (5 countries)...
   OK - Job 1: Australia, Taiwan, Japan
   OK - Job 2: USA, UK

3. Adding jobs to monitoring:jobs queue...
   OK - 2 jobs added

4. Creating regulation cache for 5 countries...
   OK - Australia (Impact: 1, Tax: 10%, Tariff: 5%)
   OK - Taiwan (Impact: 2, Tax: 15%, Tariff: 25%)
   OK - Japan (Impact: 2, Tax: 20%, Tariff: 15%)
   OK - USA (Impact: 1, Tax: 12%, Tariff: 8%)
   OK - UK (Impact: 1, Tax: 18%, Tariff: 10%)

SUCCESS - 5 Countries Data Inserted!
```

---

## 📊 삽입된 데이터 (5개 국가)

### Job 1: monitoring_20251114_100000 (3개 국가)
```json
[
  {
    "country_name": "Australia",
    "product_name": "Electronic Cigarette",
    "tax": "0.10",
    "tariff": "0.05",
    "impact_level": 1
  },
  {
    "country_name": "Taiwan",
    "product_name": "Cigarettes - All Types",
    "tax": "0.15",
    "tariff": "0.25",
    "impact_level": 2
  },
  {
    "country_name": "Japan",
    "product_name": "Heated Tobacco",
    "tax": "0.20",
    "tariff": "0.15",
    "impact_level": 2
  }
]
```

### Job 2: monitoring_20251114_110000 (2개 국가)
```json
[
  {
    "country_name": "USA",
    "product_name": "Vape Products",
    "tax": "0.12",
    "tariff": "0.08",
    "impact_level": 1
  },
  {
    "country_name": "UK",
    "product_name": "Cigarettes",
    "tax": "0.18",
    "tariff": "0.10",
    "impact_level": 1
  }
]
```

### Redis 캐시 (grit:regulation:*:latest)
각 국가별로 완전한 DTO 데이터 저장:
- **Australia** - Tax: 10%, Tariff: 5%, Impact: 1 (Pending)
- **Taiwan** - Tax: 15%, Tariff: 25%, Impact: 2 (Revised)
- **Japan** - Tax: 20%, Tariff: 15%, Impact: 2 (Revised)
- **USA** - Tax: 12%, Tariff: 8%, Impact: 1 (Pending)
- **UK** - Tax: 18%, Tariff: 10%, Impact: 1 (Pending)

---

## ✅ 검증

### 1. Redis 데이터 확인
```powershell
# 모든 키 확인
redis-cli KEYS "*"

# 예상 출력:
# grit:regulation:Australia:latest
# grit:regulation:Japan:latest
# grit:regulation:Taiwan:latest
# grit:regulation:UK:latest
# grit:regulation:USA:latest
# monitoring:jobs
# monitoring:results:monitoring_20251114_100000
# monitoring:results:monitoring_20251114_110000

# Job 큐 확인
redis-cli LRANGE "monitoring:jobs" 0 -1

# 예상 출력:
# monitoring_20251114_110000
# monitoring_20251114_100000
```

### 2. Spring Boot 실행 및 로그 확인
```bash
.\gradlew bootRun
```

**예상 로그 (Job 1):**
```
Processing job_id: monitoring_20251114_100000
Parsed monitoring result with 3 regulations
Saved regulation: country=Australia, product=Electronic Cigarette, impactLevel=1
Saved regulation: country=Taiwan, product=Cigarettes - All Types, impactLevel=2
Saved regulation: country=Japan, product=Heated Tobacco, impactLevel=2
Successfully processed 3/3 regulations for job_id: monitoring_20251114_100000
```

**예상 로그 (Job 2):**
```
Processing job_id: monitoring_20251114_110000
Parsed monitoring result with 2 regulations
Saved regulation: country=USA, product=Vape Products, impactLevel=1
Saved regulation: country=UK, product=Cigarettes, impactLevel=1
Successfully processed 2/2 regulations for job_id: monitoring_20251114_110000
```

### 3. MySQL 데이터 확인
```sql
-- 국가 수 확인 (5개 예상)
SELECT COUNT(*) FROM country;

-- 규제 수 확인 (5개 예상)
SELECT COUNT(*) FROM regulation;

-- 국가별 규제 확인
SELECT c.name, r.impact_level, r.tax, r.tariff, p.product_name
FROM regulation r
JOIN country c ON r.country_id = c.id
JOIN regulation_product rp ON r.id = rp.regulation_id
JOIN product p ON rp.product_id = p.id
ORDER BY c.name;
```

**예상 결과:**
| name      | impact_level | tax  | tariff | product_name           |
|-----------|--------------|------|--------|------------------------|
| Australia | 1            | 0.10 | 0.05   | Electronic Cigarette   |
| Japan     | 2            | 0.20 | 0.15   | Heated Tobacco         |
| Taiwan    | 2            | 0.15 | 0.25   | Cigarettes - All Types |
| UK        | 1            | 0.18 | 0.10   | Cigarettes             |
| USA       | 1            | 0.12 | 0.08   | Vape Products          |

### 4. API 테스트
```bash
# Dashboard 통계 (5개 국가)
curl http://localhost:8085/api/dashboard/statistics

# 예상 응답:
{
  "total_countries": 5,
  "high_risk_countries": 2,  // Taiwan, Japan (impact_level >= 2)
  "total_regulations": 5,
  "last_received_date": "2025-11-14T...",
  "recent_updates": [
    {"country": "Australia", "date": "...", "impact_level": 1},
    {"country": "Taiwan", "date": "...", "impact_level": 2},
    {"country": "Japan", "date": "...", "impact_level": 2},
    {"country": "USA", "date": "...", "impact_level": 1},
    {"country": "UK", "date": "...", "impact_level": 1}
  ]
}

# 국가별 상세 조회 (Redis 캐시에서 직접)
curl http://localhost:8085/api/regulations/Australia
curl http://localhost:8085/api/regulations/Taiwan
curl http://localhost:8085/api/regulations/Japan
curl http://localhost:8085/api/regulations/USA
curl http://localhost:8085/api/regulations/UK
```

**Australia 예상 응답:**
```json
{
  "impact_level": 1,
  "summary": "Australia has implemented new regulations...",
  "published_at": "2023-10-01T00:00:00",
  "old_value": "Previous regulation allowed sale...",
  "new_value": "New regulation requires safety certification...",
  "detected_at": "2025-11-14T12:00:00",
  "tax_percentage": "10%",      // ✅ 150% 버그 수정됨!
  "tariff_percentage": "5%",
  "product_names": ["Electronic Cigarette", "Vape Pod", "E-Liquid"],
  "url": "https://www.health.gov.au/regulations"
}
```

### 5. Frontend 테스트
```bash
cd Grit-front-main
npm run dev
```

**접속 URL:**
- Dashboard: http://localhost:5173/dashboard
- Australia: http://localhost:5173/country/Australia
- Taiwan: http://localhost:5173/country/Taiwan
- Japan: http://localhost:5173/country/Japan
- USA: http://localhost:5173/country/USA
- UK: http://localhost:5173/country/UK

**Dashboard 확인사항:**
- Total Countries: **5**
- Critical Alerts: **2** (Taiwan, Japan)
- Recent Changes: **5**
- Recent Updates 테이블: 5개 국가 모두 표시

**CountryDetail 페이지 확인사항 (각 국가):**
- ✅ Tax Information 정확한 percentage 표시
- ✅ Old/New Regulation 텍스트 표시
- ✅ Affected Products 목록 표시

**특히 확인할 것:**
| Country   | Tax  | Tariff | 이전 버그 | 수정 후 |
|-----------|------|--------|-----------|---------|
| Australia | 10%  | 5%     | 150%, 75% | 10%, 5% ✅ |
| Taiwan    | 15%  | 25%    | 225%, 375%| 15%, 25% ✅|
| Japan     | 20%  | 15%    | 300%, 225%| 20%, 15% ✅|
| USA       | 12%  | 8%     | 180%, 120%| 12%, 8% ✅ |
| UK        | 18%  | 10%    | 270%, 150%| 18%, 10% ✅|

---

## 🎯 핵심 포인트

### 데이터 흐름
```
1. Python AI (or redis-insert.ps1)
   ↓
2. Redis
   - monitoring:results:{job_id} (JSON 배열)
   - monitoring:jobs (job_id 큐)
   - grit:regulation:{country}:latest (캐시)
   ↓
3. Spring Boot @Scheduled
   - LPOP monitoring:jobs → job_id
   - GET monitoring:results:{job_id} → JSON
   - Parse & Save to MySQL
   ↓
4. MySQL
   - Country, Product, Regulation 테이블
   ↓
5. Frontend
   - 오늘 날짜: Redis 캐시에서 직접 조회
   - 과거 날짜: MySQL에서 조회
```

### 150% 버그 수정
- **이전:** `0.05` → Frontend `*100` → `5%` → `*100` → **150%** ❌
- **수정:** Backend `formatPercentage()` → `"5%"` → Frontend 그대로 → **5%** ✅

---

## 🔄 재실행

데이터를 다시 삽입하려면:
```powershell
powershell -ExecutionPolicy Bypass -File redis-insert.ps1
```

**참고:** FLUSHDB로 Redis 전체를 초기화하므로 기존 데이터는 모두 삭제됩니다.

---

## 📝 작성 정보
- 이정엽
- 2025-11-14
- 5개 국가, 2개 Job, 완전한 테스트 데이터셋
