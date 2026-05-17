package com.airegtracer.app.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 *
 * @className : RequestLoggingFilter
 * @description : Request에 따른 로그를 필터링하여 제공하는 클래스
 *
 * @modification : 2025-11-06(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 *   ----------▨▨▨▨--------▨▨▨▨▨▨----------
 *
 * Copyright (C) by GRIT All right reserved.
 */

/**
 * SLF4J MDC 기반 요청 추적 필터
 * 모든 HTTP 요청에 대해 고유한 requestId를 생성하여 병렬 처리 시 로그 추적 가능
 */
@Slf4j
@Component
@Order(1)
public class RequestLoggingFilter implements Filter {

    private static final String REQUEST_ID = "requestId";
    private static final String USER_ID = "userId";
    private static final String REQUEST_URI = "requestUri";
    private static final String REQUEST_METHOD = "requestMethod";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;

        try {
            // 고유한 요청 ID 생성
            String requestId = UUID.randomUUID().toString().substring(0, 8);
            MDC.put(REQUEST_ID, requestId);

            // 요청 URI와 메서드 저장
            MDC.put(REQUEST_URI, httpRequest.getRequestURI());
            MDC.put(REQUEST_METHOD, httpRequest.getMethod());

            // 사용자 ID (인증 구현 시 실제 사용자 정보로 대체)
            // 예시: 헤더나 세션에서 userId 추출 가능
            String userId = httpRequest.getHeader("X-User-Id");
            if (userId != null) {
                MDC.put(USER_ID, userId);
            } else {
                MDC.put(USER_ID, "anonymous");
            }

            // 요청 시작 로그
//            log.info("Request started: {} {}", httpRequest.getMethod(), httpRequest.getRequestURI());
//
//            long startTime = System.currentTimeMillis();

            // 다음 필터 체인 실행
            chain.doFilter(request, response);

            // 요청 완료 로그 (응답 시간 포함)
//            long duration = System.currentTimeMillis() - startTime;
//            log.info("Request completed in {}ms", duration);

        } finally {
            // MDC 정리 (메모리 누수 방지 - Thread Pool 사용 시 필수)
            MDC.clear();
        }
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        log.info("RequestLoggingFilter initialized");
    }

    @Override
    public void destroy() {
        log.info("RequestLoggingFilter destroyed");
    }
}
