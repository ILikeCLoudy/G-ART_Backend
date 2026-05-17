package com.airegtracer.app.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

/**
 *
 * @className : IndexController
 * @description : API 정보 제공 컨트롤러 - 서비스 상태 및 엔드포인트 목록
 *
 * @modification : 2025-11-05(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-05
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-05    wjddu        Initial creation
 *   2025-11-14    wjddu        엔드포인트 목록 확장
 *   2025-12-08    wjddu        OpenAPI 문서화 예시 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@Tag(name = "Index", description = "API 정보 제공 - 서비스 상태 및 엔드포인트 목록")
public class IndexController {

    @Operation(
        summary = "API 정보 조회",
        description = "Grit API 서비스의 기본 정보 및 사용 가능한 엔드포인트 목록을 조회합니다.\n\n" +
                      "**제공 정보:**\n" +
                      "- 서비스명 및 버전\n" +
                      "- 서비스 상태\n" +
                      "- 사용 가능한 API 엔드포인트 목록"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                    {
                      "service": "Grit API",
                      "version": "1.0.0",
                      "status": "running",
                      "endpoints": {
                        "dashboard": "/api/dashboard/recent-updates",
                        "regulations": "/api/regulations",
                        "reports": "/api/reports",
                        "countries": "/api/admin/countries",
                        "swagger": "/swagger-ui/index.html",
                        "health": "/actuator/health"
                      }
                    }
                    """
                )
            )
        )
    })
    @GetMapping
    public ResponseEntity<Map<String, Object>> index() {
        log.info("API index endpoint called");

        Map<String, Object> response = new HashMap<>();
        response.put("service", "Grit API");
        response.put("version", "1.0.0");
        response.put("status", "running");
        Map<String, String> endpoints = new HashMap<>();
        endpoints.put("dashboard", "/api/dashboard/recent-updates");
        endpoints.put("regulations", "/api/regulations");
        endpoints.put("reports", "/api/reports");
        endpoints.put("countries", "/api/admin/countries");
        endpoints.put("swagger", "/swagger-ui/index.html");
        endpoints.put("health", "/actuator/health");
        response.put("endpoints", endpoints);

        return ResponseEntity.ok(response);
    }
}

