package com.airegtracer.app.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * @className : FastAPITestScheduler
 * @description : FastAPI 테스트 엔드포인트 호출 스케줄러
 *                매일 12시에 /api/v1/test/monitoring, /api/v1/test/report 호출
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        최초생성 - FastAPI 테스트 호출 스케줄러
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FastAPITestScheduler {

    private final RestTemplate restTemplate;

    @Value("${app.fastapi.base-url}")
    private String fastapiBaseUrl;

    /**
     * 매일 12시에 FastAPI 테스트 엔드포인트 호출
     *
     * Cron 표현식: "0 0 12 * * *"
     * - 초: 0
     * - 분: 0
     * - 시: 12
     * - 일: * (매일)
     * - 월: * (매월)
     * - 요일: * (모든 요일)
     */
    @Scheduled(cron = "0 0 12 * * *", zone = "Asia/Seoul")
    public void callFastAPITestEndpoints() {
        log.info("=== FastAPI Test Endpoints Scheduler Started ===");
        log.info("Current time: {}", java.time.LocalDateTime.now());

        // 1. /api/v1/test/monitoring 호출
        callMonitoringTest();

        // 2. /api/v1/test/report 호출
        callReportTest();

        log.info("=== FastAPI Test Endpoints Scheduler Completed ===");
    }

    /**
     * /api/v1/test/monitoring 호출
     */
    private void callMonitoringTest() {
        String url = fastapiBaseUrl + "/api/v1/test/monitoring";

        try {
            log.info("Calling FastAPI Test Monitoring: {}", url);

            String response = restTemplate.getForObject(url, String.class);

            log.info("FastAPI Test Monitoring Response: {}", response);

        } catch (Exception e) {
            log.error("Failed to call FastAPI Test Monitoring: url={}, error={}", url, e.getMessage(), e);
        }
    }

    /**
     * /api/v1/test/report 호출
     */
    private void callReportTest() {
        String url = fastapiBaseUrl + "/api/v1/test/report";

        try {
            log.info("Calling FastAPI Test Report: {}", url);

            String response = restTemplate.getForObject(url, String.class);

            log.info("FastAPI Test Report Response: {}", response);

        } catch (Exception e) {
            log.error("Failed to call FastAPI Test Report: url={}, error={}", url, e.getMessage(), e);
        }
    }

    /**
     * 테스트용 메서드 (수동 호출 가능)
     *
     * 스케줄러 동작 확인용
     */
    public void testManualCall() {
        log.info("=== Manual Test Call ===");
        callFastAPITestEndpoints();
    }
}
