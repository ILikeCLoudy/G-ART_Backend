package com.airegtracer.app.controller;

import com.airegtracer.app.dto.ReportResponseDTO;
import com.airegtracer.app.dto.ReportWithDatesDTO;
import com.airegtracer.app.dto.StrategicReportResponseDTO;
import com.airegtracer.app.service.StrategicReportService;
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

/**
 * @className : StrategicReportController
 * @description : Strategic Response Report API 컨트롤러 클래스 (Page 3)
 *                FastAPI Proxy 역할
 *
 * @author wjddu
 * @Date 2025-12-09
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-09  wjddu     Initial creation (RegulationController에서 분리)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
@Validated
@Tag(name = "Strategic Report", description = "전략 보고서 API - FastAPI 기반 AI 생성 보고서 제공")
public class StrategicReportController {

    private final StrategicReportService strategicReportService;
    private final RegulationService regulationService;

    /**
     * [DEPRECATED] Page 3: Strategic Response Report 조회 API (FastAPI 프록시)
     * GET /api/report/{country}?product_category=tobacco&date=2025-12-09
     *
     * ⚠️ DEPRECATED: Use V2 endpoints instead (GET /api/report/{country} or /api/report/{country}/{date})
     *
     * @param country 국가명
     * @param productCategory 제품 카테고리
     * @param date 보고서 생성 기준 날짜 (Optional, yyyy-MM-dd)
     * @return Strategic Report 데이터 (FastAPI로부터 받은 데이터 그대로 전달)
     */
    /*
    @Deprecated
    @Operation(
        summary = "[DEPRECATED] Strategic Response Report 조회 (Page 3)",
        description = "⚠️ DEPRECATED: Use V2 endpoints instead.\n\n" +
                      "FastAPI로부터 AI 생성 전략 보고서를 조회합니다.\n\n" +
                      "**동작 방식:**\n" +
                      "- Spring Boot → FastAPI `/api/v1/report` 호출\n" +
                      "- FastAPI 응답을 DB에 저장하지 않고 바로 Frontend에 전달\n\n" +
                      "**제공 정보:**\n" +
                      "- abstract: 보고서 요약\n" +
                      "- evaluation: 영향 평가\n" +
                      "- strategy: 대응 전략\n" +
                      "- conclusion: 결론\n" +
                      "- reference: 참고 자료\n" +
                      "- appendix: 부록\n" +
                      "- report_id: 보고서 ID (PDF 다운로드용)\n" +
                      "- pdf_url: PDF 다운로드 URL\n\n" +
                      "**날짜 형식:** yyyy-MM-dd (예: 2025-12-09) - ISO - 8601"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공 - FastAPI로부터 받은 전략 보고서",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = StrategicReportResponseDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (필수 파라미터 누락 또는 잘못된 날짜 형식)"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류 (FastAPI 호출 실패 포함)"
        ),
        @ApiResponse(
            responseCode = "504",
            description = "Gateway Timeout - FastAPI 응답 지연"
        )
    })
    @GetMapping("/{country}")
    public ResponseEntity<StrategicReportResponseDTO> getStrategicReport(
        @Parameter(description = "국가명 (예: Taiwan, Australia)", required = true, example = "Taiwan")
        @PathVariable("country")
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\\s]+$", message = "Country name must contain only letters and spaces")
        String country,

        @Parameter(description = "제품 카테고리 (예: tobacco, alcohol)", required = true, example = "tobacco")
        @RequestParam("product_category")
        @NotBlank(message = "Product category is required")
        String productCategory,

        @Parameter(description = "보고서 생성 기준 날짜 (형식: yyyy-MM-dd, Optional)", example = "2025-12-09")
        @RequestParam(value = "date", required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate date
    ) {
        log.info("Fetching Strategic Report: country={}, productCategory={}, date={}",
                country, productCategory, date);

        try {
            // LocalDate → ISO String 변환 (FastAPI는 date_time으로 받음)
            String dateTime = (date != null) ? date.toString() : null;

            // FastAPI 호출 (StrategicReportService)
            StrategicReportResponseDTO report = strategicReportService.getStrategicReport(
                    country,
                    productCategory,
                    dateTime
            );

            log.info("Strategic Report fetched successfully: reportId={}", report.getReportId());

            return ResponseEntity.ok(report);

        } catch (Exception e) {
            log.error("Failed to fetch Strategic Report: country={}, category={}, error={}",
                    country, productCategory, e.getMessage(), e);

            // FastAPI 호출 실패 시 500 에러 반환
            throw new RuntimeException("Failed to fetch Strategic Report from FastAPI", e);
        }
    }
    */

    /**
     * Page 3 V2: Strategic Report 조회 (최신) - 새로운 API 스펙
     * GET /api/report/{country}
     *
     * @param country 국가명
     * @return 최신 전략 보고서
     */
    @Operation(
        summary = "Strategic Report 조회 V2 (최신)",
        description = "특정 국가의 최신 전략 보고서를 조회합니다 (FastAPI 프록시).\n\n" +
                      "**Path Parameters:**\n" +
                      "- country: 국가명 (예: Australia, Taiwan)\n" +
                      "- product_category: 제품 카테고리 (예: tobacco, e-cigarette, alcohol)\n\n" +
                      "**응답 구조:**\n" +
                      "- report_id: 보고서 ID\n" +
                      "- pdf_url: PDF 다운로드 URL\n" +
                      "- abstract: 개요\n" +
                      "- evaluation: 영향 평가\n" +
                      "- strategy: 전략적 권장 사항\n" +
                      "- conclusion: 결론\n" +
                      "- reference: 출처 및 참고 문헌\n" +
                      "- appendix: 부록\n\n" +
                      "**주의:** FastAPI 호출 실패 시 500 에러 반환"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ReportWithDatesDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "404",
            description = "해당 국가의 보고서 정보가 없음"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류 (FastAPI 호출 실패 포함)"
        )
    })
    @GetMapping("/{country}/{productCategory}")
    public ResponseEntity<ReportWithDatesDTO> getReportV2(
        @Parameter(description = "??? (?: Taiwan, Australia)", required = true)
        @PathVariable
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\s]+$", message = "Country name must contain only letters and spaces")
        String country,

        @Parameter(description = "?? ????", example = "tobacco", required = true)
        @PathVariable
        @NotBlank(message = "Product category cannot be blank")
        String productCategory
    ) {
        log.info("Fetching Report V2 for country: {} (latest), category: {}", country, productCategory);

        try {
            ReportResponseDTO report = strategicReportService.getReportV2(country, productCategory);
            ReportWithDatesDTO response = ReportWithDatesDTO.builder()
                    .report(report)
                    .dates(regulationService.getRegulationDates(country, productCategory))
                    .build();
            log.info("Report V2 fetched successfully: country={}, category={}, reportId={}",
                    country, productCategory, report.getReportId());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Failed to fetch Report V2: country={}, category={}, error={}",
                    country, productCategory, e.getMessage(), e);
            throw new RuntimeException("Failed to fetch Report V2 from FastAPI", e);
        }
    }

    /**
     * Page 3 V2: Strategic Report 조회 (특정 날짜) - 새로운 API 스펙
     * GET /api/report/{country}/{date}
     *
     * @param country 국가명
     * @param date 보고서 날짜 (yyyy-MM-dd)
     * @return 지정된 날짜의 전략 보고서
     */
    @Operation(
        summary = "Strategic Report 조회 V2 (특정 날짜)",
        description = "특정 국가의 지정된 날짜 전략 보고서를 조회합니다 (FastAPI 프록시).\n\n" +
                      "**Path Parameters:**\n" +
                      "- country: 국가명 (예: Australia, Taiwan)\n" +
                      "- product_category: 제품 카테고리 (예: tobacco, e-cigarette, alcohol)\n" +
                      "- date: 보고서 날짜 (형식: yyyy-MM-dd)\n\n" +
                      "**응답 구조:**\n" +
                      "- report_id: 보고서 ID\n" +
                      "- pdf_url: PDF 다운로드 URL\n" +
                      "- abstract: 개요\n" +
                      "- evaluation: 영향 평가\n" +
                      "- strategy: 전략적 권장 사항\n" +
                      "- conclusion: 결론\n" +
                      "- reference: 출처 및 참고 문헌\n" +
                      "- appendix: 부록\n\n" +
                      "**주의:** FastAPI 호출 실패 시 500 에러 반환"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ReportWithDatesDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "404",
            description = "해당 국가 또는 날짜의 보고서 정보가 없음"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류 (FastAPI 호출 실패 포함)"
        )
    })
    @GetMapping("/{country}/{productCategory}/{date}")
    public ResponseEntity<ReportWithDatesDTO> getReportV2WithDate(
        @Parameter(description = "??? (?: Taiwan, Australia)", required = true)
        @PathVariable
        @NotBlank(message = "Country name is required")
        @Pattern(regexp = "^[A-Za-z\s]+$", message = "Country name must contain only letters and spaces")
        String country,

        @Parameter(description = "?? ????", example = "tobacco", required = true)
        @PathVariable
        @NotBlank(message = "Product category cannot be blank")
        String productCategory,

        @Parameter(description = "??? ?? ??", example = "2025-12-09", required = true)
        @PathVariable
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate date
    ) {
        log.info("Fetching Report V2 for country: {}, date: {}, category: {}", country, date, productCategory);

        try {
            ReportResponseDTO report = strategicReportService.getReportV2WithDate(country, date, productCategory);
            ReportWithDatesDTO response = ReportWithDatesDTO.builder()
                    .report(report)
                    .dates(regulationService.getRegulationDates(country, productCategory))
                    .build();
            log.info("Report V2 fetched successfully: country={}, category={}, reportId={}",
                    country, productCategory, report.getReportId());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Failed to fetch Report V2: country={}, date={}, category={}, error={}",
                    country, date, productCategory, e.getMessage(), e);
            throw new RuntimeException("Failed to fetch Report V2 from FastAPI", e);
        }
    }
}
