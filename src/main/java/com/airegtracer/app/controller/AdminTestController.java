package com.airegtracer.app.controller;

import com.airegtracer.app.scheduler.FastAPITestScheduler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * @className : AdminTestController
 * @description : 관리자 테스트용 Controller
 *                스케줄러 수동 실행 등
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        최초생성
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/test")
@RequiredArgsConstructor
@Tag(name = "Admin Test", description = "관리자 테스트 API (개발/테스트 환경 전용)")
public class AdminTestController {

    private final FastAPITestScheduler fastapiTestScheduler;

    /**
     * FastAPI 테스트 엔드포인트 수동 호출
     *
     * 스케줄러를 기다리지 않고 즉시 테스트
     *
     * 호출 엔드포인트:
     * - GET /api/v1/test/monitoring
     * - GET /api/v1/test/report
     *
     * @return 실행 결과
     */
    @PostMapping("/fastapi-test")
    @Operation(
            summary = "FastAPI 테스트 엔드포인트 수동 호출",
            description = """
                    매일 12시 스케줄러를 기다리지 않고 즉시 FastAPI 테스트 엔드포인트 호출

                    호출되는 엔드포인트:
                    - GET {FASTAPI_BASE_URL}/api/v1/test/monitoring
                    - GET {FASTAPI_BASE_URL}/api/v1/test/report

                    ⚠️ 개발/테스트 환경 전용 API입니다.
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "FastAPI 테스트 엔드포인트 호출 성공",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Map.class),
                            examples = @ExampleObject(
                                    value = """
                                            {
                                              "status": "success",
                                              "message": "FastAPI test endpoints called successfully. Check logs for details."
                                            }
                                            """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "FastAPI 호출 실패",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Map.class),
                            examples = @ExampleObject(
                                    value = """
                                            {
                                              "status": "error",
                                              "message": "Failed to call FastAPI test endpoints: Connection timeout"
                                            }
                                            """
                            )
                    )
            )
    })
    public ResponseEntity<Map<String, String>> triggerFastAPITest() {
        log.info("Manual trigger: FastAPI test endpoints");

        try {
            fastapiTestScheduler.testManualCall();

            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "FastAPI test endpoints called successfully. Check logs for details."
            ));

        } catch (Exception e) {
            log.error("Failed to trigger FastAPI test: {}", e.getMessage(), e);

            return ResponseEntity.status(500).body(Map.of(
                    "status", "error",
                    "message", "Failed to call FastAPI test endpoints: " + e.getMessage()
            ));
        }
    }
}
