package com.airegtracer.app.controller;
import com.airegtracer.app.dto.MonitoringDTO;
import com.airegtracer.app.service.MonitoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/**
 * @author SKAX
 * @version 1.1
 * @className : MonitoringController
 * @description : AI 모니터링 소스 관리 API - 국가별 모니터링 소스 등록/삭제
 * @modification : 25. 12. 9.(SKAX) 최초생성
 *                 25. 12. 10.(wjddu) OpenAPI 어노테이션 추가
 * @Date 25. 12. 9.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * 25. 12. 10.   wjddu       OpenAPI 어노테이션 추가
 * <p>
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "Monitoring Source", description = "AI 모니터링 소스 관리 API - 국가×카테고리별 모니터링 소스 CRUD")
public class MonitoringController {

    private final MonitoringService monitoringService;

    /**
     * 전체 국가×카테고리×소스 구조 조회 API
     * GET /api/admin/dashboard/countries
     *
     * @return 국가별 모니터링 설정 (Country → Category → Sources)
     */
    @Operation(
        summary = "전체 국가×카테고리×소스 구조 조회",
        description = "AI가 모니터링하는 전체 구조를 계층적으로 조회합니다.\n\n" +
                      "**응답 구조:**\n" +
                      "```\n" +
                      "Country (Taiwan)\n" +
                      "  └─ Category (tobacco)\n" +
                      "      ├─ Source 1 (정부 웹사이트)\n" +
                      "      ├─ Source 2 (뉴스 API)\n" +
                      "      └─ Source 3 (RSS 피드)\n" +
                      "```\n\n" +
                      "**Source Type:**\n" +
                      "- WEB: 웹사이트 URL\n" +
                      "- API: API 엔드포인트\n" +
                      "- RSS: RSS 피드 URL\n" +
                      "- OTHER: 기타"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = MonitoringDTO.CountryResponse.class))
            )
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @GetMapping("/countries")
    public List<MonitoringDTO.CountryResponse> listAll() {
        return monitoringService.listAll();
    }

    /**
     * 모니터링 소스 1개 추가 API
     * POST /api/admin/dashboard/sources
     *
     * @param req 소스 생성 요청 DTO
     * @return 생성된 소스 ID
     */
    @Operation(
        summary = "모니터링 소스 1개 추가",
        description = "특정 국가×카테고리 조합에 모니터링 소스를 추가합니다.\n\n" +
                      "**동작 방식:**\n" +
                      "1. 국가 ID와 카테고리 ID로 조합 조회\n" +
                      "2. 조합이 없으면 자동 생성\n" +
                      "3. 소스 추가 (type, name, value)\n\n" +
                      "**요청 예시:**\n" +
                      "```json\n" +
                      "{\n" +
                      "  \"countryId\": 1,\n" +
                      "  \"categoryId\": 1,\n" +
                      "  \"type\": \"WEB\",\n" +
                      "  \"name\": \"대만 정부 웹사이트\",\n" +
                      "  \"value\": \"https://gov.tw/tobacco\"\n" +
                      "}\n" +
                      "```"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "소스 추가 성공 - 생성된 소스 ID 반환",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Long.class)
            )
        ),
        @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (존재하지 않는 국가 또는 카테고리 ID)"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @PostMapping("/sources")
    public Long addSource(@RequestBody MonitoringDTO.SourceCreate req) {
        return monitoringService.addSource(req);
    }

    /**
     * 모니터링 소스 1개 삭제 API
     * DELETE /api/admin/dashboard/sources/{id}
     *
     * @param id 삭제할 소스 ID
     */
    @Operation(
        summary = "모니터링 소스 1개 삭제",
        description = "특정 소스를 삭제합니다.\n\n" +
                      "**주의:** 해당 소스만 삭제되며, 국가×카테고리 조합은 유지됩니다."
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "소스 삭제 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "존재하지 않는 소스 ID"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @DeleteMapping("/sources/{id}")
    public void deleteSource(
        @Parameter(description = "삭제할 소스 ID", required = true, example = "1")
        @PathVariable Long id
    ) {
        monitoringService.deleteSource(id);
    }

    /**
     * 특정 국가×카테고리 조합 삭제 API
     * DELETE /api/admin/dashboard/settings/{country}/{category}
     *
     * @param country 국가명 (예: Taiwan)
     * @param category 카테고리명 (예: tobacco)
     */
    @Operation(
        summary = "특정 국가×카테고리 조합 삭제",
        description = "특정 국가의 특정 카테고리 모니터링 설정을 삭제합니다.\n\n" +
                      "**삭제 범위:**\n" +
                      "1. FastAPI MongoDB:\n" +
                      "   - Setting (해당 국가×카테고리) 삭제\n" +
                      "   - Product는 **유지** (AdminPage2에서 별도 관리)\n\n" +
                      "2. Spring Boot RDB:\n" +
                      "   - MonitoringCountryCategory (해당 조합) 삭제\n" +
                      "   - MonitoringSource (해당 조합의 소스) 전체 삭제 (Cascade)\n\n" +
                      "**주의:**\n" +
                      "- 복구 불가능한 작업이므로 신중히 사용\n" +
                      "- FastAPI에 1번의 API 호출로 효율적 삭제"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "국가×카테고리 조합 삭제 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "존재하지 않는 국가 또는 카테고리"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @DeleteMapping("/settings/{country}/{category}")
    public void deleteCountryCategoryConfig(
        @Parameter(description = "국가명", required = true, example = "Taiwan")
        @PathVariable String country,
        @Parameter(description = "카테고리명", required = true, example = "tobacco")
        @PathVariable String category
    ) {
        monitoringService.deleteCountryCategoryConfig(country, category);
    }

    /**
     * 특정 국가의 모니터링 설정 전체 삭제 API
     * DELETE /api/admin/dashboard/settings/{country}
     *
     * @param country 국가명 (예: Taiwan)
     */
    @Operation(
        summary = "특정 국가의 모니터링 설정 전체 삭제",
        description = "특정 국가의 모든 모니터링 설정 및 관련 데이터를 삭제합니다.\n\n" +
                      "**삭제 범위:**\n" +
                      "1. FastAPI MongoDB:\n" +
                      "   - Setting (모니터링 설정) 전체 삭제\n" +
                      "   - Product는 **유지** (AdminPage2에서 별도 관리)\n\n" +
                      "2. Spring Boot RDB:\n" +
                      "   - Country 삭제\n" +
                      "   - MonitoringCountryCategory 전체 삭제\n" +
                      "   - MonitoringSource 전체 삭제 (Cascade)\n" +
                      "   - Regulation 전체 삭제\n" +
                      "   - Product 전체 삭제\n\n" +
                      "**주의:**\n" +
                      "- 복구 불가능한 작업이므로 신중히 사용\n" +
                      "- FastAPI에 1번의 API 호출로 효율적 삭제"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "국가 모니터링 설정 전체 삭제 성공"
        ),
        @ApiResponse(
            responseCode = "404",
            description = "존재하지 않는 국가"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @DeleteMapping("/settings/{country}")
    public void deleteCountryConfig(
        @Parameter(description = "국가명", required = true, example = "Taiwan")
        @PathVariable String country
    ) {
        monitoringService.deleteCountryConfig(country);
    }
}
