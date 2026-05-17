# 🔍 Grit 로컬 모니터링 환경 가이드

Spring Boot 애플리케이션의 메트릭을 Prometheus로 수집하고 Grafana로 시각화하는 로컬 개발 환경입니다.

## 📊 구성 요소

- **Prometheus** (포트 9090): 메트릭 수집 및 저장
- **Grafana** (포트 3000): 메트릭 시각화 대시보드
- **Spring Boot Grit** (포트 8085): 메트릭 노출

---

## 🚀 빠른 시작

### 1️⃣ Prometheus & Grafana 실행

```bash
# 모니터링 스택 시작
docker-compose -f docker-compose-monitoring.yml up -d

# 로그 확인
docker-compose -f docker-compose-monitoring.yml logs -f

# 상태 확인
docker-compose -f docker-compose-monitoring.yml ps
```

### 2️⃣ Spring Boot 애플리케이션 실행

```bash
# 별도 터미널에서 실행
./gradlew bootRun

# 또는 IntelliJ에서 실행
```

### 3️⃣ 접속 URL

| 서비스 | URL | 계정 정보 |
|--------|-----|-----------|
| **Spring Boot** | http://localhost:8085 | - |
| **Actuator Health** | http://localhost:8085/actuator/health | - |
| **Prometheus Metrics** | http://localhost:8085/actuator/prometheus | - |
| **Prometheus UI** | http://localhost:9090 | - |
| **Grafana** | http://localhost:3000 | admin / admin |

---

## 📈 Grafana 대시보드 설정

### 초기 로그인
1. http://localhost:3000 접속
2. ID: `admin`, PW: `admin`
3. 새 비밀번호 설정 (또는 Skip)

### Spring Boot 대시보드 Import
1. 좌측 메뉴 **Dashboards** → **Import**
2. **Dashboard ID 입력:** `11378`
3. **Load** 클릭
4. **Prometheus** 데이터 소스 선택
5. **Import** 클릭

### 추천 대시보드 ID
- **11378** - Spring Boot 2.1+ Statistics
- **12900** - Spring Boot Observability
- **4701** - JVM (Micrometer)
- **10280** - Spring Boot Statistics with Prometheus

---

## 🔍 모니터링 가능한 메트릭

### 📊 자동 수집 메트릭

#### HTTP 요청
- `http_server_requests_seconds_count` - API 호출 횟수
- `http_server_requests_seconds_sum` - API 총 응답 시간
- `http_server_requests_seconds_max` - API 최대 응답 시간

#### JVM 메모리
- `jvm_memory_used_bytes` - 힙/논힙 메모리 사용량
- `jvm_memory_max_bytes` - 최대 메모리
- `jvm_gc_pause_seconds` - GC 일시정지 시간

#### 시스템
- `system_cpu_usage` - CPU 사용률
- `process_uptime_seconds` - 프로세스 실행 시간

#### 데이터베이스 (HikariCP)
- `hikaricp_connections_active` - 활성 DB 커넥션
- `hikaricp_connections_idle` - 유휴 커넥션
- `hikaricp_connections_pending` - 대기 중 커넥션

#### Redis
- `redis_commands_completed_total` - Redis 명령 실행 횟수
- `redis_connections_active` - 활성 Redis 연결

---

## 🛠️ Prometheus 쿼리 예제

### API 응답 시간 (P95)
```promql
histogram_quantile(0.95,
  sum(rate(http_server_requests_seconds_bucket[5m])) by (le, uri)
)
```

### 초당 요청 수 (RPS)
```promql
sum(rate(http_server_requests_seconds_count[1m])) by (uri, method)
```

### 에러율 (5xx)
```promql
sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m])) /
sum(rate(http_server_requests_seconds_count[5m])) * 100
```

### JVM 힙 메모리 사용률
```promql
(jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}) * 100
```

### DB 커넥션 풀 사용률
```promql
(hikaricp_connections_active / hikaricp_connections_max) * 100
```

---

## 🔧 문제 해결

### Prometheus가 메트릭을 수집하지 못할 때

**원인:** Spring Boot가 Docker 네트워크에서 접근 불가

**해결:**
```bash
# Windows/Mac에서 확인
curl http://host.docker.internal:8085/actuator/prometheus

# Linux라면 prometheus.yml 수정
- targets: ['172.17.0.1:8085']  # Docker 브리지 IP
```

### Grafana에서 데이터가 안 보일 때

**확인 순서:**
1. Prometheus UI에서 메트릭 확인: http://localhost:9090/targets
2. Spring Boot 메트릭 노출 확인: http://localhost:8085/actuator/prometheus
3. Grafana 데이터 소스 연결 확인: Configuration → Data Sources → Prometheus

---

## 📦 포함된 파일

```
monitoring/
├── prometheus.yml              # Prometheus 설정
├── grafana/
│   └── provisioning/
│       ├── datasources/
│       │   └── prometheus.yml  # Grafana 데이터 소스 자동 설정
│       └── dashboards/
│           └── dashboard.yml   # 대시보드 프로비저닝 설정
└── README.md                   # 이 문서
```

---

## 🧹 정리

### 모니터링 스택 중지
```bash
# 컨테이너 중지 (데이터 유지)
docker-compose -f docker-compose-monitoring.yml stop

# 컨테이너 삭제 (데이터 유지)
docker-compose -f docker-compose-monitoring.yml down

# 컨테이너 + 볼륨 삭제 (데이터 삭제)
docker-compose -f docker-compose-monitoring.yml down -v
```

---

## 📚 참고 자료

- [Prometheus 공식 문서](https://prometheus.io/docs/)
- [Grafana 공식 문서](https://grafana.com/docs/)
- [Spring Boot Actuator](https://docs.spring.io/spring-boot/docs/current/reference/html/actuator.html)
- [Micrometer](https://micrometer.io/docs)

---

## 🎯 다음 단계

1. ✅ 로컬 환경 모니터링 구축
2. 🔲 커스텀 메트릭 추가 (비즈니스 로직)
3. 🔲 알림 규칙 설정 (Alertmanager)
4. 🔲 서버 환경(Kubernetes) Grafana 구축
