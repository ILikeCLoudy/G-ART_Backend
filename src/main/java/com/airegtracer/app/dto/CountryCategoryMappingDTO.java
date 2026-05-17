package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @className : CountryCategoryMappingDTO
 * @description : 국가 × 카테고리 모니터링 매핑 DTO
 *
 * @author wjddu
 * @Date 2025-12-12
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-12    wjddu        최초생성
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "국가 × 카테고리 모니터링 매핑")
public class CountryCategoryMappingDTO {

    /**
     * 매핑 ID
     */
    @Schema(description = "매핑 ID", example = "1")
    private Long id;

    /**
     * 국가명
     */
    @Schema(description = "국가명", example = "Australia", required = true)
    private String country;

    /**
     * 제품 카테고리
     */
    @Schema(description = "제품 카테고리", example = "tobacco", required = true)
    @JsonProperty("product_category")
    private String productCategory;

    /**
     * 활성화 여부
     */
    @Schema(description = "모니터링 활성화 여부", example = "true", required = true)
    @JsonProperty("is_active")
    private Boolean isActive;

    /**
     * 생성일
     */
    @Schema(description = "생성일 (yyyy-MM-dd HH:mm:ss)", example = "2025-12-12 10:00:00")
    @JsonProperty("created_at")
    private String createdAt;

    /**
     * 수정일
     */
    @Schema(description = "수정일 (yyyy-MM-dd HH:mm:ss)", example = "2025-12-12 12:00:00")
    @JsonProperty("updated_at")
    private String updatedAt;
}
