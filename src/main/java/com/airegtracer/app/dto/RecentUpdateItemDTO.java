package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 *
 * @className : RecentUpdateItemDTO
 * @description : Recent Regulatory Updates 테이블의 각 행 데이터를 전달하는 DTO 클래스
 *
 * @modification : 2025-11-07(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-27
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자     수정내용
 *   ----------  --------  ----------
 *   2025-12-08  wjdduq     리팩토링에 따른 코드 전면 재수정
 * Copyright (C) by GRIT All right reserved.
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "최근 규제 업데이트 항목 - Recent Regulatory Updates 테이블의 각 행 데이터")
public class RecentUpdateItemDTO {

    /**
     * 마지막 업데이트 날짜 (lastUpdate == today이면 "today", 아니면 날짜 문자열)
     */
    @Schema(description = "마지막 업데이트 날짜 (오늘이면 'today', 아니면 'YYYY-MM-DD')", example = "today")
    @JsonProperty("last_update")
    private String lastUpdate;

    /**
     * 국가명
     */
    @Schema(description = "국가명", example = "Australia")
    private String country;

    /**
     * 제품 카테고리 (범용 플랫폼 확장)
     */
    @Schema(description = "제품 카테고리 (tobacco, alcohol, confectionery 등)", example = "tobacco")
    @JsonProperty("product_category")
    private String productCategory;
}
