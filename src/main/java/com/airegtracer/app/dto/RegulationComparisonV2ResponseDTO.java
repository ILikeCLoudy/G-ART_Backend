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
 * @className : RegulationComparisonV2ResponseDTO
 * @description : Page 2 규제 비교 API Response DTO (V2 - 새로운 스펙)
 *
 *                GET /api/regulations/{country}
 *                GET /api/regulations/{country}/{date}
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
@Schema(description = "규제 비교 Response (V2)")
public class RegulationComparisonV2ResponseDTO {

    /**
     * 국가명
     */
    @Schema(description = "국가명", example = "Taiwan")
    private String country;

    /**
     * 이전 규제 정보 (단일 쌍 API 호환용)
     */
    @Schema(description = "이전 규제 정보 (deprecated - comparisons 사용 권장)")
    private RegulationSummary previous;

    /**
     * 최신 규제 정보 (단일 쌍 API 호환용)
     */
    @Schema(description = "최신 규제 정보 (deprecated - comparisons 사용 권장)")
    private RegulationSummary recent;

    /**
     * 규제 비교 쌍 목록 (선택한 날짜부터 현재까지의 모든 연속 쌍)
     */
    @Schema(description = "규제 비교 쌍 목록 (날짜별 이전vs최신 쌍)")
    private List<ComparisonPair> comparisons;

    /**
     * 영향 받는 제품 목록 (최상위 레벨)
     */
    @Schema(description = "영향 받는 제품 목록 (전체 제품)")
    @JsonProperty("affected_product")
    private List<AffectedProductItem> affectedProduct;

    /**
     * 날짜 목록 (드롭다운용)
     */
    @Schema(description = "규제 날짜 목록 (최신→과거 순서)", example = "[\"2025-12-10\", \"2025-11-15\"]")
    private List<String> dates;

    /**
     * 규제 비교 쌍 (previous vs recent)
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "규제 비교 쌍")
    public static class ComparisonPair {

        /**
         * 이전 규제
         */
        @Schema(description = "이전 규제 정보")
        private RegulationSummary previous;

        /**
         * 최신 규제
         */
        @Schema(description = "최신 규제 정보")
        private RegulationSummary recent;
    }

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
         * 규제 제목
         */
        @Schema(description = "규제 제목", example = "담배 세금 인상")
        private String title;

        /**
         * 규제 날짜
         */
        @Schema(description = "규제 날짜 (yyyy-MM-dd)", example = "2025-12-10")
        private LocalDate date;

        /**
         * 규제 원문
         */
        @Schema(description = "규제 원문 (영어)", example = "The excise tax on tobacco products...")
        @JsonProperty("original")
        private String original;

        /**
         * 규제 번역문
         */
        @Schema(description = "규제 번역문 (한글)", example = "담배 제품에 대한 소비세는...")
        @JsonProperty("translation")
        private String translation;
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
        @Schema(description = "변경 전 가격", example = "100 NT$")
        @JsonProperty("before_price")
        private String beforePrice;

        /**
         * 변경 후 가격
         */
        @Schema(description = "변경 후 가격", example = "150 NT$")
        @JsonProperty("after_price")
        private String afterPrice;

        /**
         * 가격 변동 비율
         */
        @Schema(description = "가격 변동 비율", example = "+50.0%")
        private String percentage;
    }
}
