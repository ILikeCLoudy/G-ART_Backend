package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 *
 * @className : RegulationDetailDTO
 * @description : 국가별 규제 상세 정보 페이지에 필요한 데이터를 전달하는 DTO 클래스
 *                (Image #2 - Taiwan Detail Page)
 *
 * @modification : 2025-11-07(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-07
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "국가별 규제 상세 정보 DTO - 특정 국가의 규제 상세 페이지 데이터")
public class RegulationDetailDTO {

    /**
     * 좌상단: 영향도 (0: active/초록, 1: pending/주황, 2: revised/빨강)
     */
    @Schema(
        description = "규제 영향도 (0: active/초록, 1: revised/빨강)",
        example = "1",
        allowableValues = {"0", "1"}
    )
    @JsonProperty("impact_level")
    private int impactLevel;

    /**
     * 좌단: 규제 변경 요약 (항상 오늘 날짜 기준 - Redis 또는 최신 Regulation)
     */
    @Schema(
        description = "규제 변경 요약 설명 (AI 생성, 오늘 날짜 기준)",
        example = "Taiwan has increased tobacco tax by 15% effective from 2025-11-01..."
    )
    private String summary;

    /**
     * 좌단: 규제 공포일 (항상 오늘 날짜 기준 - Redis 또는 최신 Regulation)
     */
    @Schema(
        description = "규제 공포일 (오늘 날짜 기준)",
        example = "2025-11-01"
    )
    @JsonProperty("published_at")
    private LocalDateTime publishedAt;

    /**
     * 중단: 이전 규제 요약 (Diff 테이블, 선택 날짜 기준)
     */
    @Schema(
        description = "이전 규제 요약 (변경 전 내용, 선택 날짜 기준)",
        example = "Previous regulation summary..."
    )
    @JsonProperty("old_value")
    private String oldValue;

    /**
     * 중단: 신규 규제 요약 (Diff 테이블, 선택 날짜 기준)
     */
    @Schema(
        description = "신규 규제 요약 (변경 후 내용, 선택 날짜 기준)",
        example = "New regulation summary..."
    )
    @JsonProperty("new_value")
    private String newValue;

    /**
     * 중단: 변경 탐지 일자 (Diff 테이블, 선택 날짜 기준)
     */
    @Schema(
        description = "변경 탐지 일자 (선택 날짜 기준)",
        example = "2025-11-07T14:30:00"
    )
    @JsonProperty("detected_at")
    private LocalDateTime detectedAt;

    /**
     * 우단: 국내세 (Regulation 테이블, 선택 날짜 기준)
     * @deprecated Use taxPercentage instead (String format for frontend display)
     */
    @Deprecated
    @Schema(
        description = "국내세 (선택 날짜 기준, Raw BigDecimal - deprecated)",
        example = "0.10",
        deprecated = true
    )
    private BigDecimal tax;

    /**
     * 우단: 관세 (Regulation 테이블, 선택 날짜 기준)
     * @deprecated Use tariffPercentage instead (String format for frontend display)
     */
    @Deprecated
    @Schema(
        description = "관세 (선택 날짜 기준, Raw BigDecimal - deprecated)",
        example = "0.05",
        deprecated = true
    )
    private BigDecimal tariff;

    /**
     * 우단: 국내세 (Percentage 형태, Frontend 표시용)
     */
    @Schema(
        description = "국내세 (Percentage 문자열, Frontend 표시용)",
        example = "10%"
    )
    @JsonProperty("tax_percentage")
    private String taxPercentage;

    /**
     * 우단: 관세 (Percentage 형태, Frontend 표시용)
     */
    @Schema(
        description = "관세 (Percentage 문자열, Frontend 표시용)",
        example = "5%"
    )
    @JsonProperty("tariff_percentage")
    private String tariffPercentage;

    /**
     * 우단: 제품명 목록 (Regulation 테이블, 선택 날짜 기준)
     * ManyToMany 관계로 여러 제품이 있을 수 있음
     */
    @Schema(
        description = "관련 제품명 목록 (선택 날짜 기준)",
        example = "[\"일반형 담배\", \"궐련형 담배\"]"
    )
    @JsonProperty("product_names")
    private List<String> productNames;

    /**
     * 우하단: 출처 URL (Regulation 테이블, 선택 날짜 기준)
     */
    @Schema(
        description = "규제 정보 출처 URL (선택 날짜 기준)",
        example = "https://www.example.gov.tw/regulation/2025/tobacco-tax"
    )
    private String url;

    /**
     * Page 2-1, 2-2: Regulation ID
     */
    @Schema(
        description = "규제 ID",
        example = "1"
    )
    private Long id;

    /**
     * Page 2-1, 2-2: 마지막 업데이트 날짜
     */
    @Schema(
        description = "마지막 업데이트 날짜",
        example = "2025-11-07"
    )
    private LocalDate date;

    /**
     * Page 2-1, 2-2: 규제 제목
     */
    @Schema(
        description = "규제 제목",
        example = "Taiwan Tobacco Tax Increase"
    )
    private String title;

    /**
     * Page 2-1, 2-2: 원문
     */
    @Schema(
        description = "규제 원문",
        example = "Original regulation text..."
    )
    private String original;

    /**
     * Page 2-1, 2-2: 번역문
     */
    @Schema(
        description = "규제 번역문",
        example = "Translated regulation text..."
    )
    private String translation;

    /**
     * Page 2-1, 2-2: 영향받는 제품 목록
     */
    @Schema(
        description = "영향받는 제품 목록 (가격 변동 포함)",
        example = "[{\"name\": \"ESSE prime\", \"before_price\": \"2000KRW\", \"after_price\": \"5000KRW\", \"percentage\": \"150.0%\"}]"
    )
    @JsonProperty("affected_products")
    private List<AffectedProductDTO> affectedProducts;

    /**
     * AffectedProduct DTO (nested class)
     *
     * Redis 데이터 구조와 매칭:
     * {
     *   "name": "ESSE prime",
     *   "before_price": "2000KRW",
     *   "after_price": "5000KRW"
     * }
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "영향받는 제품 정보 (가격 변동 포함)")
    public static class AffectedProductDTO {
        @Schema(description = "제품명", example = "ESSE prime")
        private String name;

        @Schema(description = "변경 전 가격", example = "2000KRW")
        @JsonProperty("before_price")
        private String beforePrice;

        @Schema(description = "변경 후 가격", example = "5000KRW")
        @JsonProperty("after_price")
        private String afterPrice;

        @Schema(description = "가격 변동 비율", example = "150.0%")
        private String percentage;
    }
}
