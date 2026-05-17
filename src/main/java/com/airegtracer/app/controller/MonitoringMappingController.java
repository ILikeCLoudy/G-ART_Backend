package com.airegtracer.app.controller;

import com.airegtracer.app.dto.CountryCategoryMappingDTO;
import com.airegtracer.app.service.MonitoringMappingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @className : MonitoringMappingController
 * @description : 모니터링 매핑 관리 Admin API
 *
 * @author wjddu
 * @Date 2025-12-12
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-12    wjddu        최초생성 - 모니터링 대상 관리 API
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/monitoring-mappings")
@RequiredArgsConstructor
@Tag(name = "Admin - Monitoring Mapping", description = "모니터링 대상 국가 × 카테고리 매핑 관리 API")
public class MonitoringMappingController {

    private final MonitoringMappingService monitoringMappingService;

    /**
     * 모든 모니터링 매핑 조회 (활성/비활성 포함)
     * GET /api/admin/monitoring-mappings
     */
    @Operation(
        summary = "모든 모니터링 매핑 조회",
        description = "활성 및 비활성 모니터링 매핑을 모두 조회합니다.\n\n" +
                      "**응답 구조:**\n" +
                      "- id: 매핑 ID\n" +
                      "- country: 국가명\n" +
                      "- product_category: 제품 카테고리\n" +
                      "- is_active: 활성화 여부\n" +
                      "- created_at: 생성일\n" +
                      "- updated_at: 수정일"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = CountryCategoryMappingDTO.class)
            )
        )
    })
    @GetMapping
    public ResponseEntity<List<CountryCategoryMappingDTO>> getAllMappings() {
        log.info("Fetching all monitoring mappings (active and inactive)");

        List<CountryCategoryMappingDTO> mappings = monitoringMappingService.getAllMappings();

        log.info("Found {} monitoring mappings", mappings.size());

        return ResponseEntity.ok(mappings);
    }

    /**
     * 활성 모니터링 매핑만 조회
     * GET /api/admin/monitoring-mappings/active
     */
    @Operation(
        summary = "활성 모니터링 매핑 조회",
        description = "활성화된 모니터링 매핑만 조회합니다."
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공"
        )
    })
    @GetMapping("/active")
    public ResponseEntity<List<CountryCategoryMappingDTO>> getActiveMappings() {
        log.info("Fetching active monitoring mappings only");

        List<CountryCategoryMappingDTO> mappings = monitoringMappingService.getActiveMappings();

        log.info("Found {} active monitoring mappings", mappings.size());

        return ResponseEntity.ok(mappings);
    }

    /**
     * 새 모니터링 매핑 생성
     * POST /api/admin/monitoring-mappings
     */
    @Operation(
        summary = "모니터링 매핑 생성",
        description = "새로운 국가 × 카테고리 모니터링 매핑을 생성합니다.\n\n" +
                      "**Request Body:**\n" +
                      "- country: 국가명 (필수)\n" +
                      "- product_category: 제품 카테고리 (필수)\n\n" +
                      "**주의:** 이미 존재하는 조합이면 409 에러 반환"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "생성 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Country 또는 Category가 존재하지 않음"
        ),
        @ApiResponse(
            responseCode = "409",
            description = "이미 존재하는 매핑"
        )
    })
    @PostMapping
    public ResponseEntity<CountryCategoryMappingDTO> createMapping(
        @Parameter(description = "생성할 매핑 정보 (country, product_category 필수)", required = true)
        @Valid @RequestBody CountryCategoryMappingDTO request
    ) {
        log.info("Creating monitoring mapping: country={}, category={}",
                request.getCountry(), request.getProductCategory());

        CountryCategoryMappingDTO created = monitoringMappingService.createMapping(
                request.getCountry(),
                request.getProductCategory()
        );

        log.info("Monitoring mapping created successfully: id={}", created.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * 모니터링 매핑 활성화/비활성화 토글
     * PATCH /api/admin/monitoring-mappings/{id}/toggle
     */
    @Operation(
        summary = "모니터링 매핑 활성화/비활성화 토글",
        description = "특정 매핑의 활성화 상태를 전환합니다.\n\n" +
                      "- 활성 → 비활성\n" +
                      "- 비활성 → 활성"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "토글 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "매핑을 찾을 수 없음"
        )
    })
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<CountryCategoryMappingDTO> toggleMapping(
        @Parameter(description = "매핑 ID", required = true, example = "1")
        @PathVariable Long id
    ) {
        log.info("Toggling monitoring mapping: id={}", id);

        CountryCategoryMappingDTO toggled = monitoringMappingService.toggleMapping(id);

        log.info("Monitoring mapping toggled: id={}, newState={}", id, toggled.getIsActive());

        return ResponseEntity.ok(toggled);
    }

    /**
     * 모니터링 매핑 삭제 (국가×카테고리 조합)
     * DELETE /api/admin/monitoring-mappings/{country}/{category}
     */
    @Operation(
        summary = "모니터링 매핑 삭제",
        description = "특정 국가×카테고리 모니터링 매핑을 완전히 삭제합니다.\n\n" +
                      "**삭제 범위:**\n" +
                      "1. FastAPI MongoDB:\n" +
                      "   - Setting (해당 국가×카테고리) 삭제\n\n" +
                      "2. Spring Boot RDB:\n" +
                      "   - MonitoringCountryCategory 삭제\n" +
                      "   - MonitoringSource 전체 삭제 (Cascade)\n\n" +
                      "**주의:** 실제 삭제이므로 주의 필요. 일반적으로는 비활성화 사용 권장"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "204",
            description = "삭제 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "매핑을 찾을 수 없음"
        )
    })
    @DeleteMapping("/{country}/{category}")
    public ResponseEntity<Void> deleteMapping(
        @Parameter(description = "국가명", required = true, example = "Taiwan")
        @PathVariable String country,
        @Parameter(description = "카테고리명", required = true, example = "tobacco")
        @PathVariable String category
    ) {
        log.info("Deleting monitoring mapping: country={}, category={}", country, category);

        monitoringMappingService.deleteMapping(country, category);

        log.info("Monitoring mapping deleted successfully: country={}, category={}", country, category);

        return ResponseEntity.noContent().build();
    }
}
