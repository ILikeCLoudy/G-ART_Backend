package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @className : StrategicReportResponseDTO
 * @description : Page 3 - Strategic Response Report API 응답 DTO
 *                FastAPI로부터 받은 AI 생성 전략 보고서 데이터를 Frontend에 전달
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
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Strategic Response Report - AI 생성 전략 보고서 (Page 3)")
public class StrategicReportResponseDTO {

    /**
     * 보고서 요약 (Abstract)
     */
    @Schema(
        description = "보고서 요약 - 규제 변화의 핵심 내용 요약",
        example = "Taiwan has increased tobacco tax by 15% effective from 2025-11-01. This regulation primarily affects premium cigarette brands..."
    )
    @JsonProperty("abstract")
    private String reportAbstract;

    /**
     * 영향 평가 (Evaluation)
     */
    @Schema(
        description = "영향 평가 - 규제가 시장 및 제품에 미치는 영향 분석",
        example = "The tax increase will lead to a 10-15% price increase for most tobacco products. Premium brands like ESSE will be most affected..."
    )
    private String evaluation;

    /**
     * 대응 전략 (Strategy)
     */
    @Schema(
        description = "대응 전략 - AI가 생성한 규제 대응 권장 전략",
        example = "1. Adjust pricing strategy for premium products\n2. Focus on value proposition marketing\n3. Explore new market segments..."
    )
    private String strategy;

    /**
     * 결론 (Conclusion)
     */
    @Schema(
        description = "결론 - 보고서 종합 결론",
        example = "The regulatory change requires immediate action in pricing and marketing strategies. Companies should prepare for market shifts..."
    )
    private String conclusion;

    /**
     * 참고 자료 (Reference)
     */
    @Schema(
        description = "참고 자료 - 보고서 작성에 사용된 출처 및 참고 문헌",
        example = "1. Taiwan Ministry of Finance Official Announcement\n2. Industry Analysis Report 2025\n3. Historical Tax Impact Studies..."
    )
    private String reference;

    /**
     * 부록 (Appendix)
     */
    @Schema(
        description = "부록 - 추가 데이터 및 상세 분석",
        example = "Detailed price impact analysis by product category:\n- Premium: +15%\n- Standard: +12%\n- Economy: +10%..."
    )
    private String appendix;

    /**
     * 보고서 ID (FastAPI에서 생성)
     */
    @Schema(
        description = "보고서 고유 ID - PDF 다운로드 시 사용",
        example = "report_20251209_taiwan_tobacco_12345"
    )
    @JsonProperty("report_id")
    private String reportId;

    /**
     * PDF 다운로드 URL (FastAPI endpoint)
     */
    @Schema(
        description = "PDF 다운로드 URL - FastAPI endpoint",
        example = "/api/v1/report_20251209_taiwan_tobacco_12345/download"
    )
    @JsonProperty("pdf_url")
    private String pdfUrl;
}
