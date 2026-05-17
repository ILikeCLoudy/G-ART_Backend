# 🎯 Grafana 모니터링 완전 설정 가이드

## 📋 목차
1. [사전 준비사항](#사전-준비사항)
2. [로컬 환경 구축](#로컬-환경-구축)
3. [Grafana 초기 설정](#grafana-초기-설정)
4. [대시보드 구성](#대시보드-구성)
5. [커스텀 메트릭 설정](#커스텀-메트릭-설정)
6. [문제 해결](#문제-해결)
7. [서버 환경 (TODO)](#서버-환경-todo)

---

## 사전 준비사항

### 필수 확인 사항
- ✅ Spring Boot Actuator 설정 완료 (`application.yaml`)
- ✅ Prometheus 메트릭 노출 (`/actuator/prometheus`)
- ✅ Docker Desktop 설치 및 실행 중
- ✅ 포트 확인: 8085 (Spring Boot), 9090 (Prometheus), 3000 (Grafana)

### 환경 정보
```
프로젝트: C:\workspace\TeamProJect
Spring Boot 포트: 8085
Prometheus 포트: 9090
Grafana 포트: 3000
```

---

## 로컬 환경 구축

### 1단계: 모니터링 스택 시작

```bash
# 프로젝트 루트에서 실행
cd C:\workspace\TeamProJect

# Docker Compose로 Prometheus + Grafana 시작
docker-compose -f docker-compose-monitoring.yml up -d

# 로그 확인 (문제 발생 시)
docker-compose -f docker-compose-monitoring.yml logs -f

# 컨테이너 상태 확인
docker-compose -f docker-compose-monitoring.yml ps
```

**예상 출력:**
```
NAME                IMAGE                    STATUS
grit-grafana        grafana/grafana:latest   Up
grit-prometheus     prom/prometheus:latest   Up
```

### 2단계: Spring Boot 애플리케이션 실행

**방법 1: Gradle**
```bash
./gradlew bootRun
```

**방법 2: IntelliJ IDEA**
- Run > Run 'GritApplication'
- 또는 `Shift + F10`

**실행 확인:**
```bash
# Health Check
curl http://localhost:8085/actuator/health

# Prometheus 메트릭 확인
curl http://localhost:8085/actuator/prometheus | head -20
```

### 3단계: 접속 URL 확인

| 서비스 | URL | 계정 정보 | 설명 |
|--------|-----|-----------|------|
| **Spring Boot** | http://localhost:8085 | - | 메인 애플리케이션 |
| **Actuator Health** | http://localhost:8085/actuator/health | - | 헬스체크 엔드포인트 |
| **Prometheus Metrics** | http://localhost:8085/actuator/prometheus | - | 메트릭 원본 데이터 |
| **Prometheus UI** | http://localhost:9090 | - | Prometheus 쿼리 인터페이스 |
| **Grafana** | http://localhost:3000 | admin / admin | 대시보드 UI |

---

## Grafana 초기 설정

### 1단계: 로그인

1. 브라우저에서 http://localhost:3000 접속
2. 초기 계정 입력:
   - **Username:** `admin`
   - **Password:** `admin`
3. 새 비밀번호 설정 요청 → **Skip** 가능

### 2단계: Data Source 확인

1. 좌측 메뉴 **Configuration** (⚙️) → **Data Sources**
2. **Prometheus** 데이터 소스가 자동 생성되어 있어야 함
3. Prometheus 클릭 → **Save & Test** 버튼 클릭
4. ✅ **"Data source is working"** 메시지 확인

**만약 데이터 소스가 없다면:**
```yaml
# monitoring/grafana/provisioning/datasources/prometheus.yml 확인
apiVersion: 1
datasources:
  - name: Prometheus
    type: prometheus
    access: proxy
    url: http://prometheus:9090
    isDefault: true
```

### 3단계: Prometheus Targets 확인

1. http://localhost:9090/targets 접속
2. **spring-boot-grit** job 상태 확인:
   - 🟢 **UP** → 정상 수집 중
   - 🔴 **DOWN** → Spring Boot 미실행 또는 네트워크 문제

**DOWN 상태일 때 확인사항:**
```bash
# Spring Boot 실행 확인
curl http://localhost:8085/actuator/prometheus

# Windows에서 host.docker.internal 해석 확인
ping host.docker.internal

# 방화벽 확인 (PowerShell 관리자 권한)
netsh advfirewall firewall show rule name=all | findstr 8085
```

---

## 대시보드 구성

### 방법 1: 기존 대시보드 Import (추천)

#### Step 1: Import 메뉴 접속
1. 좌측 메뉴 **Dashboards** (📊) → **Import**
2. **Import via grafana.com** 섹션에 Dashboard ID 입력

#### Step 2: 추천 Dashboard ID

| ID | 이름 | 설명 | 추천도 |
|----|------|------|--------|
| **11378** | Spring Boot 2.1+ Statistics | 가장 많이 사용 | ⭐⭐⭐⭐⭐ |
| **4701** | JVM (Micrometer) | JVM 메모리/GC 상세 | ⭐⭐⭐⭐ |
| **12900** | Spring Boot Observability | 최신 Spring Boot 3.x | ⭐⭐⭐⭐ |
| **10280** | Spring Boot Statistics | HTTP 요청 중심 | ⭐⭐⭐ |

#### Step 3: Import 절차
1. Dashboard ID 입력 (예: `11378`)
2. **Load** 버튼 클릭
3. **Prometheus** 데이터 소스 선택 (드롭다운)
4. **Import** 버튼 클릭
5. 대시보드 자동 생성 및 표시

#### Step 4: 대시보드 확인

**정상 동작 시:**
- 각 패널에 그래프/숫자가 표시됨
- 시간 범위: 우상단 **Last 6 hours** 등으로 조정 가능
- Auto-refresh: 우상단 **🔄 30s** 등으로 설정

**"No Data" 표시 시:**
1. Spring Boot 실행 확인
2. Prometheus Targets UP 확인
3. 시간 범위를 **Last 5 minutes**로 축소
4. 패널 Edit → Query 확인

### 방법 2: 커스텀 대시보드 생성

#### Step 1: 새 대시보드 생성
1. 좌측 메뉴 **Dashboards** → **New Dashboard**
2. **Add visualization** 클릭
3. 데이터 소스: **Prometheus** 선택

#### Step 2: Panel 추가 - API 요청 수

**제목:** Total API Requests (1분당)

**PromQL Query:**
```promql
sum(rate(http_server_requests_seconds_count[1m]))
```

**설정:**
- Visualization: **Stat** (큰 숫자 표시)
- Unit: **requests/sec**
- Decimals: 2

#### Step 3: Panel 추가 - 응답 시간 (P95)

**제목:** API Response Time (P95)

**PromQL Query:**
```promql
histogram_quantile(0.95,
  sum(rate(http_server_requests_seconds_bucket[5m])) by (le)
)
```

**설정:**
- Visualization: **Time series** (시간 그래프)
- Unit: **seconds (s)**
- Legend: Show

#### Step 4: Panel 추가 - JVM 힙 메모리 사용률

**제목:** JVM Heap Memory Usage (%)

**PromQL Query:**
```promql
(jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}) * 100
```

**설정:**
- Visualization: **Gauge** (게이지)
- Unit: **Percent (0-100)**
- Thresholds:
  - 🟢 0-70: Green
  - 🟡 70-85: Yellow
  - 🔴 85-100: Red

#### Step 5: Panel 추가 - DB 커넥션 풀

**제목:** HikariCP Active Connections

**PromQL Query:**
```promql
hikaricp_connections_active
```

**설정:**
- Visualization: **Time series**
- Unit: **short**

#### Step 6: 대시보드 저장
1. 우상단 **💾 Save dashboard** 클릭
2. 이름: `Grit Custom Monitoring`
3. **Save** 클릭

---

## 커스텀 메트릭 설정

### 유용한 PromQL 쿼리 모음

#### 1. 엔드포인트별 요청 수
```promql
sum(rate(http_server_requests_seconds_count[1m])) by (uri, method)
```

#### 2. 5xx 에러율
```promql
sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m])) /
sum(rate(http_server_requests_seconds_count[5m])) * 100
```

#### 3. 가장 느린 엔드포인트 (P99)
```promql
histogram_quantile(0.99,
  sum(rate(http_server_requests_seconds_bucket[5m])) by (le, uri)
)
```

#### 4. Redis 연결 수
```promql
redis_commands_completed_total
```

#### 5. GC 일시정지 시간 (P95)
```promql
histogram_quantile(0.95,
  sum(rate(jvm_gc_pause_seconds_bucket[5m])) by (le, action, cause)
)
```

#### 6. CPU 사용률
```promql
system_cpu_usage * 100
```

#### 7. 프로세스 실행 시간
```promql
process_uptime_seconds / 3600
```
(단위: 시간)

#### 8. DB 커넥션 풀 사용률
```promql
(hikaricp_connections_active / hikaricp_connections_max) * 100
```

### Alert 설정 예제

#### High Memory Usage Alert

1. Panel Edit → Alert 탭
2. **Create alert rule from this panel**
3. 조건 설정:
   - **WHEN:** `avg() OF query(A, 5m, now) IS ABOVE 85`
   - Query A: JVM Heap 사용률 쿼리
4. **Evaluate every:** 1m
5. **For:** 5m (5분 이상 지속 시 알림)
6. **Annotations:**
   - Summary: `JVM Heap Memory over 85%`
   - Description: `Current usage: {{ $values.A }}%`

---

## 문제 해결

### 문제 1: Grafana에서 "No Data" 표시

**원인:**
1. Spring Boot 미실행
2. Prometheus가 메트릭 수집 실패
3. 시간 범위가 데이터 없는 구간

**해결 순서:**

**Step 1: Spring Boot 실행 확인**
```bash
curl http://localhost:8085/actuator/health
# 응답: {"status":"UP"}
```

**Step 2: Prometheus Targets 확인**
```
http://localhost:9090/targets
→ spring-boot-grit 상태가 UP인지 확인
```

**Step 3: 메트릭 원본 확인**
```bash
curl http://localhost:8085/actuator/prometheus | grep "http_server_requests"
```

**Step 4: Grafana 시간 범위 조정**
- 우상단 시간 선택 → **Last 5 minutes**로 변경
- **Refresh** (🔄) 클릭

**Step 5: Query 직접 테스트**
1. Grafana에서 **Explore** (🔍) 메뉴
2. Query 입력:
   ```promql
   up{job="spring-boot-grit"}
   ```
3. **Run query** → 값이 1이면 정상

### 문제 2: Prometheus가 메트릭 수집 못함 (DOWN 상태)

**원인:** Docker 컨테이너가 `host.docker.internal:8085`에 접근 불가

**확인:**
```bash
# Docker 컨테이너 내부에서 테스트
docker exec -it grit-prometheus wget -qO- http://host.docker.internal:8085/actuator/prometheus
```

**해결 방법 (Windows):**

**방법 1: WSL2에서 Spring Boot 실행**
```bash
# WSL2 Ubuntu 터미널에서
cd /mnt/c/workspace/TeamProJect
./gradlew bootRun
```

**방법 2: prometheus.yml 수정 (Windows 네트워크 문제 시)**
```yaml
# monitoring/prometheus.yml
scrape_configs:
  - job_name: 'spring-boot-grit'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['172.17.0.1:8085']  # Docker 브리지 IP
```

**IP 확인 방법:**
```bash
# Windows에서 Docker 네트워크 IP 확인
ipconfig | findstr "vEthernet"
```

**방법 3: 방화벽 규칙 추가**
```powershell
# PowerShell 관리자 권한
New-NetFirewallRule -DisplayName "Allow Java 8085" -Direction Inbound -Protocol TCP -LocalPort 8085 -Action Allow
```

### 문제 3: Docker Compose 실행 실패

**오류:**
```
Error response from daemon: Ports are not available: exposing port TCP 0.0.0.0:3000
```

**원인:** 포트 충돌 (다른 프로그램이 3000번 포트 사용 중)

**해결:**
```bash
# Windows에서 포트 사용 확인
netstat -ano | findstr :3000

# 해당 프로세스 종료
taskkill /F /PID <PID번호>

# 또는 docker-compose-monitoring.yml 포트 변경
ports:
  - "3001:3000"  # 3001로 변경
```

### 문제 4: UTF-16 인코딩 오류 (.env 파일)

**오류:**
```
unexpected character "\x00" in variable name
```

**원인:** Windows Notepad가 UTF-16으로 저장

**해결:**
```bash
# VSCode에서 .env 파일 열기
# 우하단 인코딩 클릭 → "Save with Encoding" → UTF-8 선택
```

### 문제 5: Git이 .env를 계속 추적

**문제:** `.gitignore`에 추가했는데도 `git status`에 나타남

**원인:** 이미 Git 캐시에 추적 중

**해결:**
```bash
# Git 캐시에서 제거 (로컬 파일은 유지)
git rm --cached .env
git rm -r --cached logs/

# 커밋
git commit -m "Remove .env and logs from tracking"
```

---

## 서버 환경 (TODO)

### Kubernetes 환경 정보

**현재 상태:**
- 프로덕션 Ingress: `grit.skala25a.project.skala-ai.com`
- Namespace: (확인 필요)
- Prometheus Operator: (설치 여부 확인 필요)

### 계획된 작업

#### 1단계: Kubernetes 환경 조사
```bash
# Namespace 확인
kubectl get namespaces

# Grit Service 확인
kubectl get svc -A | grep grit

# Ingress Class 확인
kubectl get ingressclass

# Prometheus Operator 설치 여부
kubectl get crd | grep monitoring
```

#### 2단계: Prometheus 배포

**Option A: Prometheus Operator 사용 (권장)**
```yaml
# grit-service-monitor.yaml
apiVersion: monitoring.coreos.com/v1
kind: ServiceMonitor
metadata:
  name: grit-monitoring
spec:
  selector:
    matchLabels:
      app: grit
  endpoints:
  - port: http
    path: /actuator/prometheus
    interval: 15s
```

**Option B: ConfigMap + Deployment**
```yaml
# prometheus-config.yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: prometheus-config
data:
  prometheus.yml: |
    global:
      scrape_interval: 15s
    scrape_configs:
      - job_name: 'grit'
        kubernetes_sd_configs:
          - role: pod
```

#### 3단계: Grafana Deployment
```yaml
# grafana-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: grafana
spec:
  replicas: 1
  template:
    spec:
      containers:
      - name: grafana
        image: grafana/grafana:latest
        ports:
        - containerPort: 3000
```

#### 4단계: Grafana Ingress
```yaml
# grafana-ingress.yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: grafana-ingress
spec:
  rules:
  - host: grafana.skala25a.project.skala-ai.com
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: grafana
            port:
              number: 3000
```

#### 5단계: Dashboard 배포

**Grafana ConfigMap으로 대시보드 프로비저닝:**
```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: grafana-dashboards
data:
  grit-dashboard.json: |
    {
      "dashboard": {
        "title": "Grit Production Monitoring"
        ...
      }
    }
```

---

## 📚 참고 자료

### 공식 문서
- [Prometheus 공식 문서](https://prometheus.io/docs/)
- [Grafana 공식 문서](https://grafana.com/docs/)
- [Spring Boot Actuator](https://docs.spring.io/spring-boot/docs/current/reference/html/actuator.html)
- [Micrometer](https://micrometer.io/docs)
- [PromQL 기본](https://prometheus.io/docs/prometheus/latest/querying/basics/)

### Grafana Dashboard 갤러리
- [Spring Boot Dashboard 11378](https://grafana.com/grafana/dashboards/11378)
- [JVM Dashboard 4701](https://grafana.com/grafana/dashboards/4701)
- [전체 Dashboard 검색](https://grafana.com/grafana/dashboards/)

### Kubernetes Monitoring
- [Prometheus Operator](https://github.com/prometheus-operator/prometheus-operator)
- [kube-prometheus-stack](https://github.com/prometheus-community/helm-charts/tree/main/charts/kube-prometheus-stack)

---

## 🎯 체크리스트

### 로컬 환경 구축
- [ ] Docker Compose 실행 성공
- [ ] Spring Boot 실행 중 (포트 8085)
- [ ] Prometheus Targets UP 상태
- [ ] Grafana 로그인 성공 (admin/admin)
- [ ] Data Source 연결 확인
- [ ] 대시보드 Import 완료
- [ ] 메트릭 데이터 표시 확인

### 서버 환경 구축 (예정)
- [ ] Kubernetes 환경 조사 완료
- [ ] Prometheus 배포 완료
- [ ] Grafana 배포 완료
- [ ] Ingress 설정 완료 (grafana.skala25a.project.skala-ai.com)
- [ ] Dashboard 구성 완료
- [ ] Alert 설정 완료

---

## 🔧 유지보수

### 정기 작업

**일일 점검:**
- Grafana 대시보드 확인 (이상 메트릭 체크)
- Prometheus Targets 상태 확인

**주간 점검:**
- Dashboard 업데이트 확인
- Alert 규칙 리뷰

**월간 점검:**
- Grafana/Prometheus 버전 업데이트
- Dashboard 최적화 (불필요한 쿼리 제거)

### 백업

**Grafana 대시보드 백업:**
```bash
# Dashboard JSON export
curl -H "Authorization: Bearer <API_KEY>" \
  http://localhost:3000/api/dashboards/uid/<DASHBOARD_UID> \
  > dashboard-backup.json
```

**Prometheus 데이터 백업:**
```bash
# 볼륨 백업
docker run --rm -v grit_prometheus-data:/data -v $(pwd):/backup \
  alpine tar czf /backup/prometheus-backup.tar.gz /data
```

---

## 📞 문제 발생 시 연락처

**프로젝트 관련:**
- Repository: (GitHub URL)
- 담당자: (팀 담당자 정보)

**기술 지원:**
- Prometheus 커뮤니티: https://prometheus.io/community/
- Grafana 커뮤니티: https://community.grafana.com/

---

**작성일:** 2025-11-12
**최종 수정:** 2025-11-12
**작성자:** 이정엽
**버전:** 1.0
