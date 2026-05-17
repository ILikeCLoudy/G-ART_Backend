package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @className : DashboardResponseDTO
 * @description : 대시보드 API 응답 전용 DTO (API Layer)
 *
 * @author wjddu
 * @Date 2025-12-08
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-08    wjddu        최초생성 - Service Layer와 API Layer 분리
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "대시보드 API 응답 DTO")
public class DashboardResponseDTO {

    /**
     * 가장 마지막에 들어온 규제의 실제 날짜 (yyyy-MM-dd)
     * 국가, 카테고리 상관없이 전체 규제 중 가장 최신 날짜
     */
    @Schema(description = "가장 최신 규제의 실제 날짜 (yyyy-MM-dd 형식)", example = "2025-12-10")
    @JsonProperty("last_update_requested")
    private String lastUpdateRequested;

    /**
     * 최근 규제 업데이트 목록
     */
    @Schema(description = "최근 규제 업데이트 목록 (최대 20개)")
    @JsonProperty("recent_updates")
    private List<RecentUpdateItem> recentUpdates;

    /**
     * 최근 규제 업데이트 항목 (API 응답 전용)
     *
     * Service Layer의 RecentUpdateItemDTO와 분리하여
     * API 스펙 변경에 유연하게 대응
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "최근 규제 업데이트 항목")
    public static class RecentUpdateItem {

        /**
         * 마지막 업데이트 날짜
         * - 오늘이면 "today"
         * - 그 외 "yyyy-MM-dd"
         */
        @Schema(description = "마지막 업데이트 날짜 (오늘이면 'today', 아니면 'yyyy-MM-dd')", example = "today")
        @JsonProperty("last_update")
        private String lastUpdate;

        /**
         * 국가명
         */
        @Schema(description = "국가명", example = "Australia")
        private String country;

        /**
         * 제품 카테고리
         */
        @Schema(description = "제품 카테고리 (tobacco, alcohol 등)", example = "tobacco")
        @JsonProperty("product_category")
        private String productCategory;

        /**
         * 실시간 모니터링 여부
         * - 오늘 업데이트된 규제면 1
         * - 과거 업데이트된 규제면 0
         */
        @Schema(description = "실시간 모니터링 여부 (오늘=1, 과거=0)", example = "1", allowableValues = {"0", "1"})
        private int monitoring;
    }
}
