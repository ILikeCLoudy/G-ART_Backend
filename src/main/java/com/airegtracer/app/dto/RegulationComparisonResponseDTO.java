package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * @className : RegulationComparisonResponseDTO
 * @description : Page 2-2 Regulation Comparison API 응답 DTO
 *
 * @author wjddu
 * @Date 2025-12-08
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-08    wjddu        최초생성 - Page 2-2 LATEST vs PREVIOUS 비교
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "규제 비교 API 응답 DTO - LATEST vs PREVIOUS")
public class RegulationComparisonResponseDTO {

    /**
     * 최신 규제 (LATEST)
     */
    @Schema(description = "최신 규제 정보")
    private RegulationSummary latest;

    /**
     * 이전 규제 (PREVIOUS)
     */
    @Schema(description = "이전 규제 정보 (없으면 null)")
    private RegulationSummary previous;

    /**
     * 규제 요약 정보
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "규제 요약 정보")
    public static class RegulationSummary {

        /**
         * 규제 ID
         */
        @Schema(description = "규제 ID", example = "123")
        private Long id;

        /**
         * 마지막 업데이트 날짜
         */
        @Schema(description = "마지막 업데이트 날짜 (yyyy-MM-dd)", example = "2025-12-05")
        private LocalDate date;

        /**
         * AI 생성 규제 제목
         */
        @Schema(description = "AI 생성 규제 제목", example = "Tobacco Excise Tax Amendment 2025")
        private String title;

        /**
         * 규제 원문
         */
        @Schema(description = "규제 원문", example = "Section 5: Excise tax on tobacco products...")
        private String original;

        /**
         * 규제 번역문
         */
        @Schema(description = "규제 번역문 (국문)", example = "제5조: 담배 제품에 대한 소비세는...")
        private String translation;

        /**
         * 영향 받는 제품 목록
         */
        @Schema(description = "영향 받는 제품 목록 (가격 변동 포함)")
        @JsonProperty("affected_products")
        private List<AffectedProductItem> affectedProducts;
    }

    /**
     * 영향 받는 제품 항목
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "영향 받는 제품 항목")
    public static class AffectedProductItem {

        /**
         * 제품명
         */
        @Schema(description = "제품명", example = "Marlboro")
        private String name;

        /**
         * 변경 전 가격
         */
        @Schema(description = "변경 전 가격", example = "15 AUD")
        @JsonProperty("before_price")
        private String beforePrice;

        /**
         * 변경 후 가격
         */
        @Schema(description = "변경 후 가격", example = "18 AUD")
        @JsonProperty("after_price")
        private String afterPrice;

        /**
         * 가격 변동 비율 (Spring Boot에서 계산)
         */
        @Schema(description = "가격 변동 비율", example = "+20.0%")
        private String percentage;
    }
}
