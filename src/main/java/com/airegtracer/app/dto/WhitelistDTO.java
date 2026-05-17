package com.airegtracer.app.dto;

import com.airegtracer.app.entity.AllowedCategoryEntity;
import com.airegtracer.app.entity.AllowedCountryEntity;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * @className : WhitelistDTO
 * @description : 화이트리스트 관리 DTO
 *
 * @author wjddu
 * @Date 2025-12-11
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-11    wjddu        최초생성
 *
 * Copyright (C) by GRIT All right reserved.
 */
public class WhitelistDTO {

    // ==================== Country Whitelist ====================

    /**
     * 허용 국가 추가 요청
     */
    @Schema(description = "허용 국가 추가 요청")
    public record AddCountryRequest(
            @Schema(description = "국가명", example = "Japan")
            @JsonProperty("country_name")
            String countryName
    ) {}

    /**
     * 허용 국가 응답
     */
    @Schema(description = "허용 국가 응답")
    public record CountryResponse(
            @Schema(description = "ID", example = "1")
            Long id,

            @Schema(description = "국가명", example = "Australia")
            @JsonProperty("country_name")
            String countryName,

            @Schema(description = "추가 시점", example = "2025-12-11T10:00:00")
            @JsonProperty("created_at")
            LocalDateTime createdAt
    ) {
        public static CountryResponse from(AllowedCountryEntity entity) {
            return new CountryResponse(
                    entity.getId(),
                    entity.getCountryName(),
                    entity.getCreatedAt()
            );
        }
    }

    // ==================== Category Whitelist ====================

    /**
     * 허용 카테고리 추가 요청
     */
    @Schema(description = "허용 카테고리 추가 요청")
    public record AddCategoryRequest(
            @Schema(description = "카테고리명", example = "tobacco")
            @JsonProperty("category_name")
            String categoryName
    ) {}

    /**
     * 허용 카테고리 응답
     */
    @Schema(description = "허용 카테고리 응답")
    public record CategoryResponse(
            @Schema(description = "ID", example = "1")
            Long id,

            @Schema(description = "카테고리명", example = "tobacco")
            @JsonProperty("category_name")
            String categoryName,

            @Schema(description = "추가 시점", example = "2025-12-11T10:00:00")
            @JsonProperty("created_at")
            LocalDateTime createdAt
    ) {
        public static CategoryResponse from(AllowedCategoryEntity entity) {
            return new CategoryResponse(
                    entity.getId(),
                    entity.getCategoryName(),
                    entity.getCreatedAt()
            );
        }
    }
}
