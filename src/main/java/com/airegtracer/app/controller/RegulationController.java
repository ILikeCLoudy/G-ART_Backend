package com.airegtracer.app.controller;

import com.airegtracer.app.dto.RegulationComparisonV2ResponseDTO;
import com.airegtracer.app.service.RegulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 *
 * @className : RegulationController
 * @description : 규제 정보 조회 API 컨트롤러 클래스
 *
 * @modification : 2025-11-07(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-07
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-08   wjddu     Page 2-1 규제 리스트 API 추가 (startDate, endDate)
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Slf4j
@RestController
@RequestMapping("/api/regulations")
@RequiredArgsConstructor
@Validated
@Tag(name = "Regulation", description = "규제 정보 API - 국가별 규제 상세 정보 제공 (Page 2)")
public class RegulationController {

    private final RegulationService regulationService;

    /**
     * 국가별 규제 날짜 목록 조회 API
     * GET /api/regulations/{country}/dates
     *
     * @param country 국가명 (영문)
     * @return 규제 날짜 목록 (LocalDateTime, 최신순 정렬)
     */
    @Operation(
        summary = "국가별 규제 날짜 목록 조회",
        description = "특정 국가의 규제 변경 날짜 목록을 조회합니다. (최신순 정렬)\n\n" +
                      "**Path Parameters:**\n" +
                      "- country: 국가명 (예: Australia, Taiwan)\n" +
                      "- product_category: 제품 카테고리 (예: tobacco, e-cigarette, alcohol)\n\n" +
                      "Frontend의 날짜 선택 드롭다운에서 사용됩니다."
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공 - 날짜 목록 반환 (yyyy-MM-dd 형식)"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "해당 국가의 규제 데이터 없음"
        )
    })
    @GetMapping("/{country}/{productCategory}/dates")
    public ResponseEntity<List<String>> getRegulationDates(
        @Parameter(description = "국가명 (영문)", example = "Australia")
        @PathVariable
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\\s]+$", message = "Country name must contain only English letters and spaces")
        String country,

        @Parameter(description = "제품 카테고리", example = "tobacco")
        @PathVariable
        @NotBlank(message = "Product category cannot be blank")
        String productCategory
    ) {
        log.info("Fetching regulation dates for country: {}, category: {}", country, productCategory);

        List<String> dates = regulationService.getRegulationDates(country, productCategory);

        if (dates.isEmpty()) {
            log.warn("No regulation dates found for country: {}, category: {}", country, productCategory);
            return ResponseEntity.notFound().build();
        }

        log.info("Found {} regulation dates for country: {}, category: {}", dates.size(), country, productCategory);

        return ResponseEntity.ok(dates);
    }

    /**
     * Page 2 V2: 규제 비교 조회 (최신 규제 기준)
     * GET /api/regulations/{country}
     *
     * @param country 국가명
     * @return 최신 규제 vs 이전 규제 비교 데이터
     */
    @Operation(
        summary = "규제 비교 조회 V2 (최신)",
        description = "특정 국가의 최신 규제와 이전 규제를 비교합니다.\n\n" +
                      "**Path Parameters:**\n" +
                      "- country: 국가명 (예: Australia, Taiwan)\n" +
                      "- product_category: 제품 카테고리 (예: tobacco, e-cigarette, alcohol)\n\n" +
                      "**응답 구조:**\n" +
                      "- country: 국가명\n" +
                      "- previous: 이전 규제 (title, date, original, translation)\n" +
                      "- recent: 최신 규제 (title, date, original, translation)\n" +
                      "- affected_product: 영향 받는 제품 목록 (최신 규제 기준)\n" +
                      "- dates: 드롭다운용 날짜 목록 (최신→과거 순서)\n\n" +
                      "**주의:** 최신 규제가 없으면 404 반환"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = RegulationComparisonV2ResponseDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "404",
            description = "해당 국가의 규제 정보가 없음"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @GetMapping("/{country}/{productCategory}")
    public ResponseEntity<RegulationComparisonV2ResponseDTO> getComparisonV2(
        @Parameter(description = "국가명 (예: Taiwan, Australia)", required = true)
        @PathVariable
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\\s]+$", message = "Country name must contain only letters and spaces")
        String country,

        @Parameter(description = "제품 카테고리", example = "tobacco", required = true)
        @PathVariable
        @NotBlank(message = "Product category cannot be blank")
        String productCategory
    ) {
        log.info("Fetching regulation comparison V2 for country: {}, category: {}", country, productCategory);

        RegulationComparisonV2ResponseDTO response = regulationService.getComparisonV2(country, productCategory);

        log.info("Regulation comparison V2 fetched: country={}, category={}, recent={}, previous={}",
                country, productCategory,
                response.getRecent() != null ? response.getRecent().getDate() : null,
                response.getPrevious() != null ? response.getPrevious().getDate() : null);

        return ResponseEntity.ok(response);
    }

    /**
     * Page 2 V2: 규제 비교 조회 (특정 날짜 기준)
     * GET /api/regulations/{country}/{date}
     *
     * @param country 국가명
     * @param date 비교할 날짜 (yyyy-MM-dd)
     * @return 지정된 날짜의 규제 vs 이전 규제 비교 데이터
     */
    @Operation(
        summary = "규제 비교 조회 V2 (특정 날짜)",
        description = "특정 국가의 지정된 날짜 규제와 이전 규제를 비교합니다.\n\n" +
                      "**Path Parameters:**\n" +
                      "- country: 국가명 (예: Australia, Taiwan)\n" +
                      "- product_category: 제품 카테고리 (예: tobacco, e-cigarette, alcohol)\n" +
                      "- date: 비교할 날짜 (형식: yyyy-MM-dd)\n\n" +
                      "**응답 구조:**\n" +
                      "- country: 국가명\n" +
                      "- previous: 이전 규제 (title, date, original, translation)\n" +
                      "- recent: 지정된 날짜의 규제 (title, date, original, translation)\n" +
                      "- affected_product: 영향 받는 제품 목록 (지정 날짜 규제 기준)\n" +
                      "- dates: 드롭다운용 날짜 목록 (최신→과거 순서)\n\n" +
                      "**주의:** 해당 날짜의 규제가 없으면 404 반환"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = RegulationComparisonV2ResponseDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "404",
            description = "해당 국가 또는 날짜의 규제 정보가 없음"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @GetMapping("/{country}/{productCategory}/{date}")
    public ResponseEntity<RegulationComparisonV2ResponseDTO> getComparisonV2WithDate(
        @Parameter(description = "국가명 (예: Taiwan, Australia)", required = true)
        @PathVariable
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\\s]+$", message = "Country name must contain only letters and spaces")
        String country,

        @Parameter(description = "제품 카테고리", example = "tobacco", required = true)
        @PathVariable
        @NotBlank(message = "Product category cannot be blank")
        String productCategory,

        @Parameter(description = "비교할 날짜 (형식: yyyy-MM-dd)", required = true, example = "2025-12-10")
        @PathVariable
        @DateTimeFormat(pattern = "yyyy-MM-dd")
        LocalDate date
    ) {
        log.info("Fetching regulation comparison V2 for country: {}, date: {}, category: {}",
                country, date, productCategory);

        RegulationComparisonV2ResponseDTO response = regulationService.getComparisonV2WithDate(country, date, productCategory);

        log.info("Regulation comparison V2 fetched: country={}, date={}, category={}, recent={}, previous={}",
                country, date, productCategory,
                response.getRecent() != null ? response.getRecent().getDate() : null,
                response.getPrevious() != null ? response.getPrevious().getDate() : null);

        return ResponseEntity.ok(response);
    }
}
