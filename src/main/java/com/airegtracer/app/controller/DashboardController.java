package com.airegtracer.app.controller;

import com.airegtracer.app.dto.DashboardResponseDTO;
import com.airegtracer.app.dto.RecentUpdateItemDTO;
import com.airegtracer.app.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 *
 * @className : DashboardController
 * @description : 대시보드 Api 컨트롤러 클래스
 *
 * @modification : 2025-11-05(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-05
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-08    wjddu        List<RecentUpdateItemDTO> 직접 반환으로 변경
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Slf4j
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "대시보드 API - 최근 규제 업데이트 정보 제공")
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * 대시보드 최근 규제 업데이트 조회 API
     * GET /api/dashboard/recent-updates
     *
     * @return 최근 규제 업데이트 응답 DTO
     */
    @Operation(
        summary = "대시보드 최근 규제 업데이트 조회",
        description = "대시보드 화면에 필요한 가장 최신 규제 업데이트를 조회합니다.\n\n" +
                      "**제공 정보:**\n" +
                      "- lastUpdate: 마지막 업데이트 날짜 (오늘이면 'today', 아니면 'yyyy-MM-dd')\n" +
                      "- country: 국가명\n" +
                      "- product_category: 제품 카테고리 (tobacco, alcohol 등)\n" +
                      "- monitoring: 실시간 모니터링 여부 (오늘 업데이트=1, 과거=0)\n\n" +
                      "**정렬:** lastUpdate 기준 내림차순 (최신순)\n" +
                      "**개수:** 가장 최신 1개 (국가, 카테고리 상관없이 가장 마지막에 들어온 규제)"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = DashboardResponseDTO.class)
            )
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @GetMapping("/recent-updates")
    public ResponseEntity<DashboardResponseDTO> getRecentUpdates() {
        log.info("Fetching recent regulation updates...");

        // Service Layer에서 내부 DTO 조회
        List<RecentUpdateItemDTO> serviceData = dashboardService.getRecentUpdates();

        // 가장 최신 규제의 실제 날짜 조회 (yyyy-MM-dd)
        String latestUpdateDate = dashboardService.getLatestUpdateDate();

        // API Layer용 DTO로 변환
        List<DashboardResponseDTO.RecentUpdateItem> apiData = serviceData.stream()
                .map(item -> {
                    // lastUpdate가 "today"이면 monitoring = 1, 아니면 0
                    int monitoring = "today".equals(item.getLastUpdate()) ? 1 : 0;

                    return DashboardResponseDTO.RecentUpdateItem.builder()
                            .lastUpdate(item.getLastUpdate())
                            .country(item.getCountry())
                            .productCategory(item.getProductCategory())
                            .monitoring(monitoring)
                            .build();
                })
                .collect(Collectors.toList());

        DashboardResponseDTO response = DashboardResponseDTO.builder()
                .lastUpdateRequested(latestUpdateDate)  // 가장 최신 날짜 설정
                .recentUpdates(apiData)
                .build();

        log.info("Fetched {} recent updates, latest date: {}", apiData.size(), latestUpdateDate);

        return ResponseEntity.ok(response);
    }
}
