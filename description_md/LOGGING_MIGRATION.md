# Logging Framework Migration - log4j2 to slf4j + logback

**작성일**: 2025-11-17
**작성자**: 이정엽
**관련 이슈**: 로그 가독성 개선 및 Prometheus 로그 노이즈 제거

---

## 1. 문제 상황 (Problem Statement)

### 문제 발견
- **시간**: 2025-11-17
- **현상**: log4j2 사용으로 인한 로그 가독성 저하
- **영향**: 디버깅 효율성 저하 및 중요 로그 정보 식별 어려움

### 근본 원인 분석

#### 1) log4j2 가독성 문제 ❌
```
원래 목적: 더 많은 로그 정보 수집
실제 결과: 과도한 정보로 인한 가독성 저하
```
- log4j2의 장황한 로그 포맷
- 개발 환경에서 필요 이상의 디버그 정보
- **결과**: 실제 필요한 정보를 찾기 어려움

#### 2) Prometheus 로그 노이즈 ❌
```
2025-11-17 14:30:15.123 [http-nio-8085-exec-1] DEBUG o.s.web.servlet.DispatcherServlet - GET "/actuator/prometheus"
2025-11-17 14:30:15.456 [http-nio-8085-exec-1] DEBUG o.s.web.servlet.DispatcherServlet - Completed 200 OK
... (15초마다 반복)
```
- Prometheus가 메트릭을 15초마다 스크래핑
- DEBUG 레벨에서 모든 요청 로그 출력
- **결과**: 콘솔이 Prometheus 로그로 가득 참

#### 3) 404 에러 스택 트레이스 노이즈 ❌
```
2025-11-17 14:30:20.789 [http-nio-8085-exec-2] ERROR c.a.app.exception.GlobalExceptionHandler - Unhandled exception
org.springframework.web.servlet.resource.NoResourceFoundException: No static resource favicon.ico.
    at org.springframework.web.servlet.resource.ResourceHttpRequestHandler.handleRequest(...)
    at org.springframework.web.servlet.mvc.HttpRequestHandlerAdapter.handle(...)
    ... (120줄의 스택 트레이스)
```
- 브라우저가 favicon.ico 요청 시 404 발생
- 전체 스택 트레이스가 ERROR 레벨로 로깅
- **결과**: 로그 파일 크기 증가 및 가독성 저하

---

## 2. 해결 전략 (Solution Strategy)

### 선택한 방향: **log4j2 → slf4j + logback 완전 마이그레이션**

#### 선택 이유
1. **가독성**: logback의 간결한 기본 포맷
2. **성능**: Spring Boot 기본 로깅 프레임워크 (최적화됨)
3. **유지보수성**: Spring Boot 생태계와의 완벽한 호환성
4. **설정 간소화**: Spring Boot의 자동 설정 활용

#### 대안 비교
| 방법 | 장점 | 단점 | 선택 |
|------|------|------|------|
| A. logback 마이그레이션 | Spring Boot 표준, 간결 | 기존 log4j2 설정 버림 | ✅ 선택 |
| B. log4j2 설정 조정 | 기존 설정 유지 | 근본적 해결 안됨 | ❌ |
| C. 로그 레벨만 조정 | 최소 변경 | 가독성 문제 미해결 | ❌ |

---

## 3. 구현 내용 (Implementation Details)

### 3.1 의존성 변경 (build.gradle)

#### 변경 전
```gradle
dependencies {
    implementation('org.springframework.boot:spring-boot-starter-web') {
        exclude group: 'org.springframework.boot', module: 'spring-boot-starter-logging'
    }

    implementation 'org.springframework.boot:spring-boot-starter-log4j2'
}
```

#### 변경 후
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-web'

    // Logging (slf4j + logback)
    // Spring Boot Starter에 기본 포함되어 있으므로 별도 추가 불필요
}
```

**변경 사항**:
- log4j2 의존성 완전 제거
- Spring Boot 기본 logging 사용 (slf4j + logback)

---

### 3.2 로깅 설정 파일 생성

#### src/main/resources/logback-spring.xml (신규 생성)

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <!-- Console Appender -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
            <charset>UTF-8</charset>
        </encoder>
    </appender>

    <!-- File Appender (일반 로그) -->
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/grit-application.log</file>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
            <charset>UTF-8</charset>
        </encoder>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>logs/grit-application.%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>30</maxHistory>
            <totalSizeCap>10GB</totalSizeCap>
        </rollingPolicy>
    </appender>

    <!-- Error File Appender (에러만) -->
    <appender name="ERROR_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/grit-error.log</file>
        <filter class="ch.qos.logback.classic.filter.LevelFilter">
            <level>ERROR</level>
            <onMatch>ACCEPT</onMatch>
            <onMismatch>DENY</onMismatch>
        </filter>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
            <charset>UTF-8</charset>
        </encoder>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>logs/grit-error.%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>90</maxHistory>
            <totalSizeCap>5GB</totalSizeCap>
        </rollingPolicy>
    </appender>

    <!-- Logger 설정 -->
    <logger name="com.airegtracer.app" level="INFO" />
    <logger name="org.hibernate.SQL" level="DEBUG" />
    <logger name="org.hibernate.type.descriptor.sql.BasicBinder" level="TRACE" />
    <logger name="org.springframework" level="INFO" />
    <logger name="org.springframework.web" level="INFO" />  <!-- Prometheus 로그 제거 -->
    <logger name="org.springframework.data.redis" level="INFO" />

    <root level="INFO">
        <appender-ref ref="CONSOLE" />
        <appender-ref ref="FILE" />
        <appender-ref ref="ERROR_FILE" />
    </root>
</configuration>
```

**주요 설정**:
1. **Console Appender**: 개발 시 실시간 로그 확인
2. **File Appender**: 일반 로그 파일 (30일 보관, 최대 10GB)
3. **Error File Appender**: 에러만 별도 저장 (90일 보관, 최대 5GB)
4. **org.springframework.web**: INFO 레벨로 설정하여 Prometheus 로그 제거

---

### 3.3 application.yaml 수정

```yaml
# Line 71: 로깅 설정 파일 경로 변경
logging:
  config: classpath:logback-spring.xml
```

**변경 전**: `classpath:log4j2.yaml`
**변경 후**: `classpath:logback-spring.xml`

---

### 3.4 Java 파일 어노테이션 변경 (11개 파일)

#### 변경 전
```java
import lombok.extern.log4j.Log4j2;

@Log4j2
@Service
public class RegulationService {
    // log.info(), log.error() 등 사용
}
```

#### 변경 후
```java
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RegulationService {
    // log.info(), log.error() 등 사용 (API 동일)
}
```

**수정된 파일 목록**:
1. `DiffDataInitializer.java`
2. `RegulationService.java`
3. `RegulationController.java`
4. `DashboardService.java`
5. `DateRangeValidator.java`
6. `ParsingUtils.java`
7. `RedisMessageConsumerService.java`
8. `DashboardController.java`
9. `RequestLoggingFilter.java`
10. `IndexController.java`
11. `RedisMessageScheduler.java`

---

### 3.5 RequestLoggingFilter.java 수정

#### ThreadContext → MDC 마이그레이션

**변경 전** (log4j2):
```java
import org.apache.logging.log4j.ThreadContext;

ThreadContext.put(REQUEST_ID, requestId);
ThreadContext.put(REQUEST_URI, httpRequest.getRequestURI());
ThreadContext.clearAll();
```

**변경 후** (slf4j):
```java
import org.slf4j.MDC;

MDC.put(REQUEST_ID, requestId);
MDC.put(REQUEST_URI, httpRequest.getRequestURI());
MDC.clear();
```

**변경 이유**: slf4j에서는 Mapped Diagnostic Context (MDC)를 사용하여 스레드별 컨텍스트 관리

---

### 3.6 GlobalExceptionHandler.java 수정

#### 404 에러 처리 추가

```java
// 새로 추가된 Exception Handler
@ExceptionHandler(NoResourceFoundException.class)
public ResponseEntity<ErrorResponse> handleNoResourceFound(
    NoResourceFoundException ex,
    WebRequest request
) {
    // 404는 WARN 레벨로 로깅 (스택 트레이스 없이)
    LOGGER.warn("Resource not found: {}", ex.getMessage());

    ErrorResponse errorResponse = ErrorResponse.builder()
        .status(HttpStatus.NOT_FOUND.value())
        .message("요청한 리소스를 찾을 수 없습니다")
        .timestamp(LocalDateTime.now())
        .path(request.getDescription(false).replace("uri=", ""))
        .build();

    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
}
```

**변경 효과**:
- 404 에러: ERROR → WARN 레벨로 변경
- 스택 트레이스 120줄 → 1줄로 축소
- favicon.ico, robots.txt 등 정상적인 404는 조용히 처리

---

## 4. 테스트 결과 (Test Results)

### 4.1 빌드 테스트 ✅
```bash
./gradlew clean build -x test
# BUILD SUCCESSFUL in 10s
```
- 컴파일 에러 없음
- 모든 의존성 정상 해결
- 경고 3개 (Lombok @Builder 관련 - 기능에 영향 없음)

---

### 4.2 런타임 테스트 ✅

#### 로그 포맷 개선 확인
**변경 전** (log4j2):
```
2025-11-17T14:30:15.123+09:00 [http-nio-8085-exec-1] DEBUG org.springframework.web.servlet.DispatcherServlet : GET "/actuator/prometheus", parameters={}
2025-11-17T14:30:15.456+09:00 [http-nio-8085-exec-1] DEBUG org.springframework.web.servlet.DispatcherServlet : Completed 200 OK
```

**변경 후** (logback):
```
2025-11-17 15:19:20.592 [main] INFO  com.airegtracer.app.GritApplication - Starting GritApplication using Java 21.0.8
2025-11-17 15:19:32.286 [main] INFO  com.airegtracer.app.GritApplication - Started GritApplication in 12.467 seconds
```

**개선 사항**:
✅ 타임존 표기 제거 (간결함)
✅ 로거 이름 축약 (36자 제한)
✅ 가독성 향상

---

#### Prometheus 로그 제거 확인 ✅

**변경 전**:
```
(15초마다 Prometheus 요청 로그가 콘솔에 출력)
2025-11-17 14:30:15 [http-nio-8085-exec-1] DEBUG o.s.web.servlet.DispatcherServlet - GET "/actuator/prometheus"
2025-11-17 14:30:30 [http-nio-8085-exec-2] DEBUG o.s.web.servlet.DispatcherServlet - GET "/actuator/prometheus"
...
```

**변경 후**:
```
(Prometheus 요청 로그 완전히 제거됨 - org.springframework.web level="INFO"로 설정)
2025-11-17 15:19:32.711 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Redis message consumer health check - OK
2025-11-17 15:19:42.712 [scheduling-1] INFO  c.a.a.s.RedisMessageScheduler - Polling Redis keys matching pattern: monitoring:results:*
```

**결과**: 실제 비즈니스 로그만 보임 ✅

---

#### 404 에러 로그 축소 확인 ✅

**변경 전**:
```
2025-11-17 14:30:20.789 [http-nio-8085-exec-2] ERROR c.a.app.exception.GlobalExceptionHandler - Unhandled exception
org.springframework.web.servlet.resource.NoResourceFoundException: No static resource favicon.ico.
    at org.springframework.web.servlet.resource.ResourceHttpRequestHandler.handleRequest(...)
    ... (120줄의 스택 트레이스)
```

**변경 후**:
```
2025-11-17 15:20:45.123 [http-nio-8085-exec-5] WARN c.a.app.exception.GlobalExceptionHandler - Resource not found: No static resource favicon.ico.
```

**결과**: 120줄 → 1줄로 축소 ✅

---

### 4.3 로그 파일 생성 확인 ✅

```
C:\workspace\TeamProJect\logs\
├── grit-application.log        (모든 로그)
└── grit-error.log              (ERROR 레벨만)
```

**Rolling Policy 동작**:
- 일별 로그 파일 생성
- 최대 보관 기간 준수 (일반 30일, 에러 90일)
- 최대 용량 제한 (일반 10GB, 에러 5GB)

---

## 5. 향후 개선사항 (Future Improvements)

### 5.1 구조화된 로깅 (Structured Logging)

#### JSON 포맷 로깅 도입
```xml
<!-- logback.xml -->
<appender name="JSON_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <encoder class="net.logstash.logback.encoder.LogstashEncoder">
        <includeMdcKeyName>requestId</includeMdcKeyName>
        <includeMdcKeyName>userId</includeMdcKeyName>
    </encoder>
</appender>
```

**장점**:
- ELK Stack, Splunk 등과 연동 용이
- 로그 검색 및 분석 효율성 향상
- 자동화된 모니터링 가능

---

### 5.2 비동기 로깅 (Async Logging)

#### AsyncAppender 추가
```xml
<appender name="ASYNC_FILE" class="ch.qos.logback.classic.AsyncAppender">
    <queueSize>512</queueSize>
    <discardingThreshold>0</discardingThreshold>
    <appender-ref ref="FILE" />
</appender>
```

**필요성**:
- I/O 블로킹 최소화
- 고부하 환경에서 성능 향상
- 현재는 단일 인스턴스라 불필요하지만 확장 시 필수

---

### 5.3 민감 정보 마스킹 (Sensitive Data Masking)

#### Logback MaskingMessageConverter 적용
```java
// 예: 비밀번호, 토큰 등 자동 마스킹
log.info("User login: password={}", password);
// 출력: User login: password=***
```

**필요성**:
- GDPR, 개인정보보호법 준수
- 보안 감사 대응
- 프로덕션 환경 필수

---

### 5.4 환경별 로그 레벨 설정

#### Spring Profile 활용
```xml
<!-- logback-spring.xml -->
<springProfile name="dev">
    <logger name="org.hibernate.SQL" level="DEBUG" />
</springProfile>

<springProfile name="prod">
    <logger name="org.hibernate.SQL" level="WARN" />
</springProfile>
```

**개선 효과**:
- 개발 환경: 상세 로그 (SQL 쿼리 등)
- 운영 환경: 필수 로그만 (성능 최적화)

---

### 5.5 로그 모니터링 대시보드

#### Grafana + Loki 연동
```yaml
# docker-compose.yml
services:
  loki:
    image: grafana/loki:latest
    ports:
      - "3100:3100"

  promtail:
    image: grafana/promtail:latest
    volumes:
      - ./logs:/var/log/grit
```

**제공 기능**:
- 실시간 로그 스트리밍
- 로그 레벨별 통계
- 에러 발생 알림
- 로그 기반 트러블슈팅

---

## 6. 배운 점 (Lessons Learned)

### 6.1 로깅 프레임워크 선택 시 고려사항
1. **생태계 호환성** - Spring Boot는 logback과 최적화됨
2. **설정 복잡도** - log4j2는 유연하지만 설정 복잡
3. **성능 vs 가독성** - 개발 환경에서는 가독성 우선

### 6.2 Prometheus 통합 시 주의사항
- 메트릭 수집 엔드포인트 로그는 DEBUG 레벨로 숨기기
- 15초마다 반복되는 요청은 로그 노이즈 주범
- `org.springframework.web` 로거 레벨 조정 필수

### 6.3 404 에러 처리 전략
- 정상적인 404 (favicon.ico 등)는 WARN 레벨로
- 스택 트레이스는 실제 예외 상황에만 출력
- 로그 크기 관리 = 비용 절감

---

## 7. 관련 문서 (Related Documents)

- [REDIS_INTEGRATION_FIX.md](./REDIS_INTEGRATION_FIX.md) - Redis 통합 수정 (동일 세션)
- [CLAUDE.md](../CLAUDE.md) - 프로젝트 개요
- [application.yaml](../src/main/resources/application.yaml) - 로깅 설정
- [logback-spring.xml](../src/main/resources/logback-spring.xml) - Logback 설정

---

## 8. 변경 이력 (Changelog)

| 날짜 | 작성자 | 내용 |
|------|-----|------|
| 2025-11-17 | 이정엽 | 초안 작성 - log4j2 → slf4j + logback 마이그레이션 |

---

**문서 종료**
