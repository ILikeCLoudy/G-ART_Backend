package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * @className : ReportResponseDTO
 * @description : Page 3 Strategic Report API Response DTO
 *
 *                GET /api/report/{country}
 *                GET /api/report/{country}/{date}
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        최초생성 - 새로운 Frontend 스펙에 맞춤
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Strategic Report Response")
public class ReportResponseDTO {

    /**
     * 보고서 ID
     */
    @Schema(description = "보고서 ID (FastAPI 생성)", example = "report_41ed7357ee3e")
    @JsonProperty("report_id")
    private String reportId;

    /**
     * PDF 다운로드 URL
     */
    @Schema(description = "PDF 다운로드 URL", example = "/api/v1/report_41ed7357ee3e/download")
    @JsonProperty("pdf_url")
    private String pdfUrl;

    /**
     * Abstract (개요) - FastAPI 필드명
     */
    @Schema(description = "리포트 개요", example = "This report analyzes the impact of recent tobacco regulations...")
    @JsonProperty("abstract")
    private String abstractText;

    /**
     * Evaluation (영향 평가) - FastAPI 필드명
     */
    @Schema(description = "영향 평가", example = "The new regulations will significantly affect premium cigarette brands...")
    @JsonProperty("evaluation")
    private String evaluation;

    /**
     * Strategy (전략적 권장 사항) - FastAPI 필드명
     */
    @Schema(description = "전략적 권장 사항", example = "1. Diversify product portfolio\n2. Focus on emerging markets...")
    @JsonProperty("strategy")
    private String strategy;

    /**
     * Conclusion (결론)
     */
    @Schema(description = "결론", example = "In conclusion, companies should adapt their strategies...")
    @JsonProperty("conclusion")
    private String conclusion;

    /**
     * Reference (출처 및 참고 문헌) - FastAPI 필드명
     */
    @Schema(description = "출처 및 참고 문헌", example = "1. WHO Tobacco Control Report 2025\n2. Taiwan FDA...")
    @JsonProperty("reference")
    private String reference;

    /**
     * Appendix (부록)
     */
    @Schema(description = "부록", example = "Appendix A: Detailed price comparison table...")
    @JsonProperty("appendix")
    private String appendix;

    /**
     * Impact score (정수)
     */
    @Schema(description = "영향 점수", example = "85")
    @JsonProperty("impact_score")
    private Integer impactScore;

    /**
     * Impact level (예: HIGH / MEDIUM / LOW)
     */
    @Schema(description = "영향 레벨", example = "HIGH")
    @JsonProperty("impact_level")
    private String impactLevel;
}
