# Redis Stream Migration - FastAPI 요청 사항

**작성일**: 2025-12-10
**작성자**: Spring Boot Backend Team (이정엽)
**대상**: FastAPI Team
**목적**: Redis Message Queue(Pub/Sub) → Redis Stream 마이그레이션

---

## 📌 요약 (TL;DR)

**현재 방식**: `SET monitoring:{country}:{category}` (Polling 10초 지연)
**변경 방식**: `XADD monitoring_result_stream` (실시간 Stream 처리)

**FastAPI에서 변경할 코드**: **단 3줄**
**예상 작업 시간**: **10분**
**배포 조율**: **필요** (Spring Boot와 동시 배포 권장)

---

## 🔄 변경 사항 상세

### 1. 기존 코드 (As-Is)

```python
# FastAPI 현재 코드
import redis
import json

redis_client = redis.Redis(
    host="localhost",
    port=6379,
    password="redispass123",
    db=5
)

# 규제 데이터 저장
regulation_data = [
    {
        "country": "Australia",
        "product_category": "tobacco",
        "modified": True,
        "title": "Tobacco Tax Increase 2025",
        "original": "...",
        "translation": "...",
        "affected_product": [
            {
                "name": "Marlboro",
                "before_price": "15 AUD",
                "after_price": "18 AUD"
            }
        ]
    }
]

# ❌ 기존 방식 (제거 예정)
key = f"monitoring:{country}:{category}"
redis_client.set(key, json.dumps(regulation_data))
```

**문제점**:
- Spring Boot가 10초마다 폴링 (`KEYS monitoring:*:*`)
- 실시간성 부족
- Redis 부하 증가 (모든 키 스캔)

---

### 2. 변경 후 코드 (To-Be)

```python
# FastAPI 변경 코드 (Redis Stream 방식)
import redis
import json

redis_client = redis.Redis(
    host="localhost",
    port=6379,
    password="redispass123",
    db=5
)

# 규제 데이터 저장 (동일)
regulation_data = [
    {
        "country": "Australia",
        "product_category": "tobacco",
        "modified": True,
        "title": "Tobacco Tax Increase 2025",
        "original": "...",
        "translation": "...",
        "affected_product": [
            {
                "name": "Marlboro",
                "before_price": "15 AUD",
                "after_price": "18 AUD"
            }
        ]
    }
]

# ✅ 새로운 방식 (Redis Stream)
# 방법 1: 기존 키도 유지하고 Stream도 추가 (호환성 유지)
key = f"monitoring:{country}:{category}"
redis_client.set(key, json.dumps(regulation_data))  # 기존 방식 유지

# Stream에 이벤트 발행
redis_client.xadd(
    "monitoring_result_stream",  # Stream 이름 (고정)
    {
        "key": key,  # monitoring:{country}:{category}
        "country": country,  # 필터링용
        "category": category,  # 필터링용
        "timestamp": str(int(time.time()))  # 옵션
    }
)

# 방법 2: Stream만 사용 (완전 전환) - 더 깔끔함
redis_client.xadd(
    "monitoring_result_stream",
    {
        "country": country,
        "category": category,
        "data": json.dumps(regulation_data)  # JSON 직접 포함
    }
)
```

---

## 🎯 FastAPI 팀 액션 아이템

### ✅ Step 1: Redis Stream 명령어 테스트 (5분)

Redis CLI에서 먼저 테스트해보세요:

```bash
# Redis CLI 접속
redis-cli -h localhost -p 6379 -a redispass123 -n 5

# Stream에 데이터 추가
XADD monitoring_result_stream * country Australia category tobacco data '{"modified":true}'

# Stream 확인
XLEN monitoring_result_stream
XRANGE monitoring_result_stream - +
```

---

### ✅ Step 2: Python 코드 수정 (10분)

#### 옵션 A: 기존 SET 방식 유지 + Stream 추가 (추천)

**장점**:
- Spring Boot가 아직 배포 안 돼도 기존 방식으로 동작
- 점진적 마이그레이션 가능

```python
def save_regulation_to_redis(country: str, category: str, data: list):
    """
    규제 데이터를 Redis에 저장 (기존 방식 + Stream 방식)
    """
    key = f"monitoring:{country}:{category}"

    # 1. 기존 방식 (호환성)
    redis_client.set(key, json.dumps(data))

    # 2. Stream 발행 (NEW)
    redis_client.xadd(
        "monitoring_result_stream",
        {
            "key": key,
            "country": country,
            "category": category
        }
    )

    print(f"Saved to Redis: {key} (Stream enabled)")
```

#### 옵션 B: Stream만 사용 (데이터 직접 포함)

**장점**:
- 더 깔끔한 구조
- Redis 키 관리 불필요

```python
def save_regulation_to_redis(country: str, category: str, data: list):
    """
    규제 데이터를 Redis Stream에 저장
    """
    redis_client.xadd(
        "monitoring_result_stream",
        {
            "country": country,
            "category": category,
            "data": json.dumps(data)  # JSON 직접 포함
        }
    )

    print(f"Published to monitoring_result_stream: {country}:{category}")
```

---

### ✅ Step 3: 배포 전 확인사항

#### 1) Redis 버전 확인
```bash
redis-cli INFO | grep redis_version
# redis_version:5.0.0 이상 필요 (Stream 지원)
```

#### 2) Redis 연결 테스트
```python
# test_redis_stream.py
import redis

client = redis.Redis(host="localhost", port=6379, password="redispass123", db=5)

# Stream 쓰기 테스트
stream_id = client.xadd("test_stream", {"message": "hello"})
print(f"Stream ID: {stream_id}")

# Stream 읽기 테스트
messages = client.xread({"test_stream": "0-0"}, count=1)
print(f"Messages: {messages}")

# 정리
client.delete("test_stream")
```

---

## 📋 데이터 스펙

### Stream 메시지 구조

#### 옵션 A: Key 참조 방식 (추천)
```json
{
  "key": "monitoring:Australia:tobacco",
  "country": "Australia",
  "category": "tobacco"
}
```

Spring Boot는 `key`를 보고 `GET monitoring:Australia:tobacco`로 데이터를 읽음

#### 옵션 B: 데이터 직접 포함 방식
```json
{
  "country": "Australia",
  "category": "tobacco",
  "data": "[{\"country\":\"Australia\",\"product_category\":\"tobacco\",\"modified\":true,...}]"
}
```

Spring Boot는 `data` 필드를 직접 파싱

---

## 🔄 배포 시나리오

### 시나리오 1: 점진적 마이그레이션 (안전함) ✅ 추천

1. **Day 1**: FastAPI 배포 (옵션 A - 기존 SET + Stream 추가)
2. **Day 2**: Spring Boot 배포 (Stream Consumer 활성화)
3. **Day 3**: 모니터링 (2가지 방식 병행)
4. **Day 7**: FastAPI 재배포 (기존 SET 제거, Stream만 사용)

### 시나리오 2: 동시 배포 (빠름)

1. **동시**: FastAPI + Spring Boot 동시 배포
2. **즉시**: Stream 방식으로 전환

---

## 🧪 테스트 체크리스트

FastAPI 배포 전 확인사항:

- [ ] Redis Stream 명령어 테스트 완료
- [ ] Python `redis` 패키지 버전 확인 (≥3.5.0)
- [ ] `xadd()` 메서드 정상 동작 확인
- [ ] 기존 `SET` 방식도 유지 (옵션 A 선택 시)
- [ ] 로그에 "Published to monitoring_result_stream" 출력 확인
- [ ] Stream 길이 모니터링 (`XLEN monitoring_result_stream`)

---

## ❓ FAQ

### Q1: 기존 `monitoring:*:*` 키는 어떻게 되나요?
**A**: 옵션 A 선택 시 그대로 유지됩니다. Spring Boot가 Stream으로 전환한 후에도 호환성 유지됩니다.

### Q2: Stream이 너무 커지면 메모리 문제가 생기지 않나요?
**A**: Spring Boot가 메시지를 ACK하면 자동으로 삭제되므로 메모리 걱정 없습니다.

### Q3: Stream 실패 시 재시도는?
**A**: Spring Boot Consumer Group이 자동으로 재시도합니다. FastAPI는 `xadd()`만 하면 됩니다.

### Q4: 여러 FastAPI 인스턴스에서 동시에 `xadd()` 해도 되나요?
**A**: 네, 문제없습니다. Redis Stream은 멀티 프로듀서를 지원합니다.

### Q5: `xadd()` 실패 시 어떻게 하나요?
**A**: 예외 처리 추가 권장:
```python
try:
    redis_client.xadd("monitoring_result_stream", {...})
except redis.RedisError as e:
    logger.error(f"Failed to publish to Redis Stream: {e}")
    # 폴백: 기존 SET 방식 사용
    redis_client.set(key, json.dumps(data))
```

---

## 📞 문의사항

**Spring Boot Backend Team**:
- Slack: #grit-backend
- Email: backend-team@grit.com

---

## 📚 참고 자료

- [Redis Streams 공식 문서](https://redis.io/docs/data-types/streams/)
- [redis-py Streams 사용법](https://redis-py.readthedocs.io/en/stable/commands.html#redis.commands.core.CoreCommands.xadd)
- [Redis Stream Tutorial](https://redis.io/docs/data-types/streams-tutorial/)

---

**문서 끝**
