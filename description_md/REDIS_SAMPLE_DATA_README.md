# Redis 샘플 데이터 사용 가이드

## 📋 개요

이 문서는 Grit 프로젝트의 Redis 샘플 데이터 삽입 및 테스트 방법을 설명합니다.

---

## 🚀 빠른 시작

### Windows
```bash
redis-sample-data.bat
```

### Linux/Mac
```bash
bash redis-sample-data.sh
```

---

## 📊 삽입되는 데이터

### 1. Australia 규제 데이터

#### `monitoring:results:monitoring_20251114_120000`
Spring Boot가 소비할 데이터 (monitoring:jobs 큐 방식)

```json
[{
  "country_name": "Australia",
  "product_name": "Electronic Cigarette",
  "product_type": "Vape",
  "tax": "10%",
  "tariff": "5%",
  "impact_level": 1,
  "summary": "Australia has implemented new regulations on electronic cigarettes...",
  "strategy": "Monitor compliance with new packaging requirements...",
  "url": "https://www.health.gov.au/resources/publications/electronic-cigarette-regulations-2023",
  "published_at": "2023-10-01",
  "effective_at": "2024-01-01"
}]
```

#### `grit:regulation:Australia:latest`
Frontend가 직접 조회할 캐시 데이터 (TTL: 24시간)

```json
{
  "impact_level": 1,
  "summary": "Australia has implemented new regulations on electronic cigarettes...",
  "published_at": "2023-10-01T00:00:00",
  "old_value": "Previous regulation allowed sale of electronic cigarettes with minimal restrictions...",
  "new_value": "New regulation requires safety certification for all vape products...",
  "detected_at": "2025-11-14T12:00:00",
  "tax_percentage": "10%",
  "tariff_percentage": "5%",
  "product_names": ["Electronic Cigarette", "Vape Pod", "E-Liquid"],
  "url": "https://www.health.gov.au/resources/publications/electronic-cigarette-regulations-2023"
}
```

### 2. Taiwan 규제 데이터

#### `grit:regulation:Taiwan:latest`
Frontend가 직접 조회할 캐시 데이터 (TTL: 24시간)

```json
{
  "impact_level": 2,
  "summary": "Taiwan has increased tobacco excise tax by 15%...",
  "published_at": "2025-11-01T00:00:00",
  "old_value": "제5조: 담배 제품에 대한 소비세는 소매가의 10%로 설정됩니다...",
  "new_value": "제5조: 담배 제품에 대한 소비세는 2026년 1월 1일부터 15% 인상됩니다...",
  "detected_at": "2025-11-14T10:30:00",
  "tax_percentage": "15%",
  "tariff_percentage": "25%",
  "product_names": ["Cigarettes - All Types", "Cigars - Premium", "Rolling Tobacco", ...],
  "url": "https://www.example.gov.tw/regulation/2025/tobacco-tax"
}
```

### 3. Job Queue

#### `monitoring:jobs`
Spring Boot가 polling하는 작업 큐

```
["monitoring_20251114_120000"]
```

---

## 🔄 데이터 흐름

### Case 1: monitoring:jobs를 통한 MySQL 저장

```
1. Python AI Agent
   ↓
2. Redis: SET monitoring:results:{job_id}
   ↓
3. Redis: LPUSH monitoring:jobs {job_id}
   ↓
4. Spring Boot @Scheduled (5초마다)
   - LPOP monitoring:jobs → job_id
   - GET monitoring:results:{job_id} → JSON
   ↓
5. MySQL에 저장 (Country, Product, Regulation)
```

### Case 2: Redis 캐시를 통한 직접 조회 (오늘 날짜)

```
1. Frontend 요청
   ↓
2. Spring Boot RegulationService
   ↓
3. Redis: GET grit:regulation:{country}:latest
   ↓ (Cache Hit)
4. RegulationDetailDTO 반환 (MySQL 거치지 않음!)
   ↓
5. Frontend 표시
```

### Case 3: MySQL 조회 (과거 날짜 또는 Cache Miss)

```
1. Frontend 요청 (date=2025-11-07)
   ↓
2. Spring Boot RegulationService
   ↓
3. Redis: GET grit:regulation:{country}:latest (Miss)
   ↓
4. MySQL: Regulation + Diff 테이블 조회
   ↓
5. RegulationDetailDTO 반환
   ↓
6. Frontend 표시
```

---

## ✅ 검증 단계

### 1. Redis 데이터 확인

```bash
# Windows
redis-cli

# 큐 확인
LRANGE "monitoring:jobs" 0 -1

# Australia 캐시 확인
GET "grit:regulation:Australia:latest"

# Taiwan 캐시 확인
GET "grit:regulation:Taiwan:latest"

# monitoring:results 확인
GET "monitoring:results:monitoring_20251114_120000"
```

### 2. Spring Boot 실행 및 로그 확인

```bash
./gradlew bootRun
```

**예상 로그:**
```
Processing job_id: monitoring_20251114_120000
Parsed monitoring result with 1 regulations
Saved regulation: country=Australia, product=Electronic Cigarette, impactLevel=1
Successfully processed 1/1 regulations for job_id: monitoring_20251114_120000
```

### 3. MySQL 데이터 확인

```sql
-- 국가 확인
SELECT * FROM country;

-- 제품 확인
SELECT * FROM product;

-- 규제 확인
SELECT * FROM regulation ORDER BY created_at DESC LIMIT 5;

-- 규제-제품 관계 확인
SELECT r.id, c.name, p.product_name, r.impact_level, r.tax, r.tariff
FROM regulation r
JOIN country c ON r.country_id = c.id
JOIN regulation_product rp ON r.id = rp.regulation_id
JOIN product p ON rp.product_id = p.id
ORDER BY r.created_at DESC;
```

### 4. Backend API 테스트

```bash
# Dashboard 통계
curl http://localhost:8085/api/dashboard/statistics

# Australia 규제 상세 (오늘 날짜 - Redis 캐시)
curl http://localhost:8085/api/regulations/Australia

# Taiwan 규제 상세 (오늘 날짜 - Redis 캐시)
curl http://localhost:8085/api/regulations/Taiwan

# 과거 날짜 조회 (MySQL)
curl "http://localhost:8085/api/regulations/Australia?date=2025-11-07"
```

**Australia 예상 응답:**
```json
{
  "impact_level": 1,
  "summary": "Australia has implemented new regulations on electronic cigarettes...",
  "published_at": "2023-10-01T00:00:00",
  "old_value": "Previous regulation allowed sale of electronic cigarettes...",
  "new_value": "New regulation requires safety certification...",
  "detected_at": "2025-11-14T12:00:00",
  "tax_percentage": "10%",
  "tariff_percentage": "5%",
  "product_names": ["Electronic Cigarette", "Vape Pod", "E-Liquid"],
  "url": "https://www.health.gov.au/resources/publications/electronic-cigarette-regulations-2023"
}
```

### 5. Frontend 테스트

```bash
cd Grit-front-main
npm run dev
```

**접속 URL:**
- Dashboard: http://localhost:5173/dashboard
- Australia Detail: http://localhost:5173/country/Australia
- Taiwan Detail: http://localhost:5173/country/Taiwan

**Browser Console 확인:**
```javascript
[Dashboard] Statistics loaded: {total_countries: 1, high_risk_countries: 0, ...}
[CountryDetail] Regulation loaded: {impact_level: 1, tax_percentage: "10%", ...}
```

**화면 확인:**
- **Dashboard**
  - Total Countries: 1
  - Critical Alerts: 0
  - Recent Changes: 1
  - Recent Updates: Australia 표시

- **Australia Detail**
  - Tax Information
    - Customs Duty: **5%** (이전: 150% 버그 수정됨!)
    - National Tax: **10%**
  - Affected Products: Electronic Cigarette, Vape Pod, E-Liquid
  - New Regulation: "New regulation requires safety certification..."
  - Previous Regulation: "Previous regulation allowed sale..."

- **Taiwan Detail**
  - Tax Information
    - Customs Duty: **25%**
    - National Tax: **15%**
  - Affected Products: Cigarettes, Cigars, Rolling Tobacco, ...
  - New/Old Regulation: 한글 텍스트 표시 (UTF-8 지원)

---

## 🐛 트러블슈팅

### 문제 1: Redis 연결 실패
```
Error: Could not connect to Redis at localhost:6379
```

**해결:**
```bash
# Redis 서버 시작
# Windows
redis-server

# Linux/Mac
sudo service redis-server start
```

### 문제 2: Spring Boot에서 job을 처리하지 않음
```
No jobs in monitoring:jobs queue
```

**원인:**
- `monitoring:jobs` 큐가 비어있음
- 또는 job_id 형식이 잘못됨

**해결:**
```bash
# 다시 샘플 데이터 삽입
redis-sample-data.bat

# job_id 형식 확인 (정확히 26자, monitoring_YYYYMMDD_HHMMSS)
redis-cli LRANGE "monitoring:jobs" 0 -1
```

### 문제 3: Frontend에서 "No data" 표시
```
old_value: "No data"
new_value: "No data"
```

**원인:**
- Redis 캐시가 없음
- 또는 Redis 캐시의 old_value/new_value 필드가 누락됨

**해결:**
```bash
# Redis 캐시 확인
redis-cli GET "grit:regulation:Australia:latest"

# 캐시가 없으면 재삽입
redis-sample-data.bat
```

### 문제 4: Tax가 150%로 표시됨
```
Customs Duty: 150%
```

**원인:**
- 이전 버전 코드 (Frontend에서 *100 중복 처리)
- 또는 Frontend 재시작 안 함

**해결:**
```bash
# Frontend 재시작 필수!
cd Grit-front-main
# Ctrl+C로 중지 후
npm run dev
```

---

## 📝 추가 샘플 데이터 생성

### 수동으로 Redis에 데이터 추가

```bash
redis-cli

# Japan 규제 추가
SETEX "grit:regulation:Japan:latest" 86400 '{
  "impact_level": 2,
  "summary": "Japan introduces strict vaping regulations...",
  "published_at": "2025-11-10T00:00:00",
  "old_value": "Previous policy...",
  "new_value": "New policy...",
  "detected_at": "2025-11-14T15:00:00",
  "tax_percentage": "20%",
  "tariff_percentage": "15%",
  "product_names": ["E-Cigarette", "Heated Tobacco"],
  "url": "https://www.mhlw.go.jp/..."
}'
```

### Python으로 대량 데이터 생성

```python
import redis
import json
from datetime import datetime

r = redis.Redis(host='localhost', port=6379, decode_responses=True)

countries = ["USA", "UK", "Germany", "France", "Canada"]
for country in countries:
    cache_data = {
        "impact_level": 1,
        "summary": f"{country} regulation summary...",
        "published_at": "2025-11-01T00:00:00",
        "old_value": f"{country} old regulation...",
        "new_value": f"{country} new regulation...",
        "detected_at": datetime.now().isoformat(),
        "tax_percentage": "12%",
        "tariff_percentage": "8%",
        "product_names": ["Cigarettes", "Cigars"],
        "url": f"https://example.com/{country.lower()}"
    }

    r.setex(
        f"grit:regulation:{country}:latest",
        86400,
        json.dumps(cache_data, ensure_ascii=False)
    )
    print(f"✓ {country} 데이터 삽입 완료")
```

---

## 🔗 관련 문서

- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Frontend 데이터 미표시 문제 해결
- [INTEGRATION_GUIDE.md](INTEGRATION_GUIDE.md) - Frontend-Backend 통합 가이드
- [CLAUDE.md](CLAUDE.md) - 프로젝트 전체 가이드

---

## ✍️ 작성 정보

- **작성자:** 이정엽
- **작성일:** 2025-11-14
- **문서 버전:** 1.0
- **최종 수정:** 2025-11-14

**Note:** 이 샘플 데이터는 개발 및 테스트 목적으로만 사용하세요. Production 환경에서는 실제 AI Agent가 생성한 데이터를 사용해야 합니다.
