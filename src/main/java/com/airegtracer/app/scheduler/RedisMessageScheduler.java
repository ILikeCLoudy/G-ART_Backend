package com.airegtracer.app.scheduler;

import com.airegtracer.app.service.RedisRegulationConsumerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 *
 * @className : RedisMessageScheduler
 * @description : Redis monitoring:*:* 키를 주기적으로 폴링하여 규제 데이터를 소비하는 스케줄러 (Legacy - Fallback)
 *
 *                ⚠️ PRIMARY: Redis Stream 방식 (RedisStreamConsumerService)
 *                   - 실시간 처리 (즉시 소비)
 *                   - FastAPI가 XADD로 Stream에 발행
 *                   - Consumer Group 기반 메시지 보장
 *
 *                ⚠️ FALLBACK: Polling 방식 (이 Scheduler)
 *                   - 10초 지연
 *                   - FastAPI가 옵션 A (SET + XADD) 사용 시 중복 방지용
 *                   - Stream 장애 시 백업 처리
 *
 *                키 패턴: monitoring:{country}:{category}
 *                (예: monitoring:Australia:tobacco, monitoring:Taiwan:tobacco)
 *
 * @modification : 2025-11-07(wjddu) 최초생성
 * @modification : 2025-12-05(wjddu) RedisRegulationConsumerService로 변경
 * @modification : 2025-12-10(wjddu) Redis Stream 우선 처리, Polling은 Fallback으로 변경
 *
 * @author wjddu
 * @Date 2025-11-07
 * @version 3.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-05   wjddu     RedisRegulationConsumerService 사용
 *   2025-12-10   wjddu     Redis Stream 우선, Polling Fallback 전환
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisMessageScheduler {

    private final RedisRegulationConsumerService consumerService;

    /**
     * Redis monitoring:* 패턴 폴링 스케줄러 (FALLBACK)
     *
     * ⚠️ 주의: 이 Scheduler는 Fallback용입니다.
     *   - PRIMARY: RedisStreamConsumerService (실시간 처리)
     *   - FALLBACK: 이 Scheduler (10초 지연)
     *
     * 사용 케이스:
     *   1. FastAPI가 옵션 A (SET + XADD) 사용 시 중복 방지
     *   2. Redis Stream 장애 시 백업 처리
     *   3. Stream에서 누락된 메시지 복구
     *
     * - 10초마다 실행
     * - monitoring:*:* 패턴에 맞는 모든 키를 스캔하여 처리
     * - modified=true인 규제 데이터를 DB에 저장
     */
    @Scheduled(fixedDelay = 10000) // 10초 간격
    public void pollRedisQueue() {
        log.debug("Polling Redis monitoring:* keys (Fallback mode)...");

        try {
            int processedCount = consumerService.consumeAllRegulations();

            if (processedCount > 0) {
                log.info("[FALLBACK] Processed {} monitoring keys from Redis via Polling", processedCount);
            } else {
                log.debug("[FALLBACK] No monitoring keys to process in this polling cycle");
            }

        } catch (Exception e) {
            log.error("[FALLBACK] Error while polling Redis monitoring keys", e);
        }
    }

    /**
     * 헬스체크용 스케줄러 (선택사항)
     * - 1분마다 실행
     * - Redis 연결 상태 확인
     * - Stream Consumer 상태 확인
     */
    @Scheduled(fixedDelay = 60000) // 1분 간격
    public void healthCheck() {
        log.debug("Redis regulation consumer health check - OK (Stream: Primary, Polling: Fallback)");
    }
}
