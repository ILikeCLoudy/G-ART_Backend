package com.airegtracer.app.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * @className : RestTemplateConfig
 * @description : RestTemplate 설정 클래스 - FastAPI 호출용
 *
 * @author wjddu
 * @Date 2025-12-09
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-09  wjddu     Initial creation
 *   2025-12-09  wjddu     중복 Timeout 설정 제거, Buffering 방식 개선
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Configuration
public class RestTemplateConfig {

    @Value("${app.fastapi.timeout-ms:120000}")
    private int timeoutMs;

    /**
     * FastAPI 호출용 RestTemplate Bean 생성
     *
     * Timeout 설정:
     * - Connection Timeout: FastAPI 서버 연결 시도 제한 (기본 120초)
     * - Read Timeout: FastAPI 응답 대기 시간 제한 (AI 처리 시간 고려)
     *
     * Buffering:
     * - 응답 본문을 버퍼링하여 에러 발생 시에도 재시도 가능
     * - 로깅 및 에러 핸들링 향상
     *
     * @param builder RestTemplateBuilder (Spring Boot Auto-configuration)
     * @return RestTemplate
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder.connectTimeout(Duration.ofMillis(timeoutMs)).readTimeout(Duration.ofMillis(timeoutMs))     // 읽기 타임아웃
                .requestFactory(() -> new BufferingClientHttpRequestFactory(
                        new SimpleClientHttpRequestFactory()
                ))  // 응답 본문 버퍼링 활성화
                .build();
    }
}
