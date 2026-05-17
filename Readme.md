## 글로벌 규제 모니터링 및 대응 자동화 AI 시스템

### 프로젝트 소개

Grit(Global Regulation Intelligence Tracker)은 전 세계 담배 규제를 실시간으로 모니터링하고 AI 기반 분석을 제공하는 Spring Boot 백엔드 시스템입니다.

**주요 특징:**
- AI Agent를 통한 자동 규제 데이터 수집 (Redis Queue 기반)
- 규제 변경 사항 Diff 추적 및 이력 관리
- 국가별 영향도 분석 (High Risk/Low Risk 분류)
- 실시간 대시보드 통계 제공
- RESTful API를 통한 Frontend 연동

### 버전 명시
version == 0.1

### 수정 사항

**v0.1 (2025-11-21)**
- Spring Boot 3.5.7 + Java 21 기반 프로젝트 초기 구성
- Redis Message Queue 패턴 구현 (AI Agent 연동)
- Regulation, Diff, Country, Product Entity 및 Repository 완성
- Dashboard API 구현 (통계 및 최근 업데이트)
- Regulation Detail API 구현 (날짜별 규제 조회)
- Actuator + Prometheus 메트릭 설정
- CORS, Request Logging 설정
- OpenAPI 3.0.3 명세서 작성 (Swagger Editor 호환)
- K6 통합 부하 테스트 스크립트 작성 (15개 테스트 시나리오)
- AIRegulationMessageDTO에 title 필드 추가

### 기능

#### 1. Dashboard
- 전체 국가 수, High Risk 국가 수 통계
- 최근 7일 규제 업데이트 목록 제공

#### 2. Regulation Management
- 국가별 규제 상세 정보 조회 (날짜 필터링 지원)
- 규제 변경 사항 Diff 추적 (oldValue/newValue 비교)
- 세금(tax), 관세(tariff), 제품명 리스트 관리
- 영향도(impact_level) 자동 분류

#### 3. AI Agent Integration
- Redis Queue를 통한 비동기 데이터 수신
- AI 생성 규제 요약(summary) 및 제목(title) 처리
- 자동 데이터 파싱 및 Regulation Entity 생성

#### 4. Product & Country CRUD
- 제품 정보 등록/조회/수정/삭제
- 국가 정보 등록/조회/수정/삭제

#### 5. Authentication (JWT)
- 로그인, 토큰 갱신, 토큰 검증 API

#### 6. Monitoring & Observability
- Prometheus 메트릭 노출 (/actuator/prometheus)
- Request Logging Filter (모든 API 호출 기록)
- Health Check 엔드포인트

### 테크 스택

**Framework**
- Spring Boot 3.5.7
- Spring Data JPA (Hibernate)
- Spring Boot Actuator

**Language**
- Java 21

**Database**
- MySQL 8.x (Port 3306)
- Redis (AI Agent Message Queue)

**Library**
- Lombok (Code Generation)
- SpringDoc OpenAPI (API Documentation)
- Micrometer Prometheus (Metrics)
- Jackson (JSON Processing)
- spring-dotenv (Environment Variables)

**Build Tool**
- Gradle 8.x

**Development Environment**
- IntelliJ IDEA
- Windows (개발 환경)
- Git (Version Control)

**Testing**
- JUnit 5
- K6 (Load Testing)

**Deployment Environment**
- Java 21 Runtime
- MySQL 8.x
- Redis Server

**Monitoring**
- Prometheus (Metrics Collection)
- Grafana (Visualization - Optional)

### 디렉토리 구조

```
TeamProJect/
├── src/
│   ├── main/
│   │   ├── java/com/airegtracer/app/
│   │   │   ├── GritApplication.java          # Spring Boot 진입점
│   │   │   ├── config/                       # 설정 클래스
│   │   │   │   ├── CorsConfig.java           # CORS 설정
│   │   │   │   └── RedisConfig.java          # Redis 연결 설정
│   │   │   ├── controller/                   # REST API 컨트롤러
│   │   │   │   ├── DashboardController.java  # 대시보드 API
│   │   │   │   ├── RegulationController.java # 규제 상세 API
│   │   │   │   ├── ProductController.java    # 제품 CRUD
│   │   │   │   ├── CountryController.java    # 국가 CRUD
│   │   │   │   └── AuthController.java       # JWT 인증
│   │   │   ├── service/                      # 비즈니스 로직
│   │   │   │   ├── DashboardService.java
│   │   │   │   ├── RegulationService.java
│   │   │   │   ├── RedisMessageConsumerService.java  # AI Agent 메시지 처리
│   │   │   │   ├── ProductService.java
│   │   │   │   ├── CountryService.java
│   │   │   │   └── SchedulerService.java     # 배치 작업
│   │   │   ├── repository/                   # JPA Repository
│   │   │   │   ├── RegulationRepository.java
│   │   │   │   ├── DiffRepository.java
│   │   │   │   ├── ProductRepository.java
│   │   │   │   └── CountryRepository.java
│   │   │   ├── entity/                       # JPA Entity
│   │   │   │   ├── RegulationEntity.java
│   │   │   │   ├── DiffEntity.java
│   │   │   │   ├── ProductEntity.java
│   │   │   │   └── CountryEntity.java
│   │   │   ├── dto/                          # Data Transfer Object
│   │   │   │   ├── DashboardDTO.java
│   │   │   │   ├── RegulationDetailDTO.java
│   │   │   │   └── AIRegulationMessageDTO.java
│   │   │   └── filter/                       # HTTP Filter
│   │   │       └── RequestLoggingFilter.java
│   │   └── resources/
│   │       ├── application.yaml              # Spring Boot 설정
│   │       └── .env                          # 환경 변수 (민감 정보)
│   └── test/
│       └── java/com/airegtracer/app/
│           └── GritApplicationTests.java     # 테스트
├── k6/                                       # K6 부하 테스트
│   ├── all-tests-integrated.js               # 통합 부하 테스트 (15개 시나리오)
│   ├── test.js
│   └── serverTest.js
├── k6-results/                               # 테스트 결과 (HTML/CSV/JSON)
├── description_md/                           # 기술 문서
│   └── K6_LOAD_TEST_DESIGN.md                # K6 테스트 설계 문서
├── OPENAPI.yaml                              # OpenAPI 3.0.3 API 명세서
├── CLAUDE.md                                 # Claude Code 프로젝트 가이드
├── Readme.md                                 # 프로젝트 README
├── build.gradle                              # Gradle 빌드 설정
├── settings.gradle
└── gradlew                                   # Gradle Wrapper

```

### 기타 사항

#### API 문서 확인
- **Swagger UI**: http://localhost:8085/swagger-ui/index.html (서버 실행 후)
- **OpenAPI Spec**: https://editor.swagger.io (OPENAPI.yaml 업로드)

#### 환경 변수 설정
`.env` 파일에 다음 항목 설정 필요:
- `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DATABASE`
- `MYSQL_USERNAME`, `MYSQL_PASSWORD`
- `REDIS_HOST`, `REDIS_PORT`

#### 빌드 및 실행
```powershell or bash
# 빌드
./gradlew build

# 실행 (포트 8085)
./gradlew bootRun

# 테스트
./gradlew test

# K6 부하 테스트
k6 run k6/all-tests-integrated.js
```

#### 성능 테스트
- K6 통합 테스트: 15개 시나리오, 7개 티어 (68분 소요)
- 목표 TPS: 400 (P95 < 500ms)
- 상세 내용: `description_md/K6_LOAD_TEST_DESIGN.md` 참고

#### Database Schema
- Hibernate DDL 모드: `update` (개발 환경)
- 프로덕션 환경에서는 `validate` 모드 권장

#### 보안
- SQL Injection 방어: Named Parameters 사용
- CORS: Frontend 도메인 화이트리스트 설정
- JWT 인증: Bearer Token 방식

#### 아키텍처 패턴
- 3-Layer Architecture (Controller - Service - Repository)
- DTO Pattern (Entity와 API 응답 분리)
- Redis Message Queue Pattern (AI Agent 비동기 연동)

### 작성자
이정엽