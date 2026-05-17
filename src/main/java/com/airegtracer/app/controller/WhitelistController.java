package com.airegtracer.app.controller;

import com.airegtracer.app.dto.WhitelistDTO;
import com.airegtracer.app.service.WhitelistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @className : WhitelistController
 * @description : 화이트리스트 관리 API 컨트롤러
 *
 *                Redis 수신 데이터 검증을 위한 화이트리스트 관리
 *                - 허용 국가 추가/삭제/조회
 *                - 허용 카테고리 추가/삭제/조회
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
@Slf4j
@RestController
@RequestMapping("/api/admin/whitelist")
@RequiredArgsConstructor
@Tag(name = "Whitelist", description = "화이트리스트 관리 API - Redis 수신 데이터 검증용 허용 목록 관리")
public class WhitelistController {

    private final WhitelistService whitelistService;

    // ==================== Country Whitelist ====================

    @Operation(
            summary = "허용 국가 추가",
            description = """
                    모니터링 허용 국가를 화이트리스트에 추가합니다.

                    **동작:**
                    1. allowed_country 테이블에 국가명 추가
                    2. 이후 Redis에서 해당 국가 데이터 수신 시 검증 통과
                    3. 중복 추가 시 400 에러 반환

                    **예시:**
                    - country_name: "Japan" 추가
                    - FastAPI가 Japan 규제 데이터 전송
                    - ✅ 검증 통과 → DB 저장 성공
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "추가 성공"),
            @ApiResponse(responseCode = "400", description = "중복된 국가"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @PostMapping("/countries")
    public ResponseEntity<Long> addAllowedCountry(@RequestBody WhitelistDTO.AddCountryRequest request) {
        log.info("Adding country to whitelist: {}", request.countryName());
        Long id = whitelistService.addAllowedCountry(request);
        return ResponseEntity.ok(id);
    }

    @Operation(
            summary = "허용 국가 목록 조회",
            description = "현재 화이트리스트에 등록된 모든 국가를 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @GetMapping("/countries")
    public ResponseEntity<List<WhitelistDTO.CountryResponse>> getAllowedCountries() {
        log.info("Fetching all allowed countries");
        List<WhitelistDTO.CountryResponse> countries = whitelistService.getAllowedCountries();
        return ResponseEntity.ok(countries);
    }

    @Operation(
            summary = "허용 국가 삭제",
            description = """
                    화이트리스트에서 국가를 제거합니다.

                    **효과:**
                    - 이후 Redis에서 해당 국가 데이터 수신 시 검증 실패 (저장 안 됨)
                    - 기존 Country 테이블 및 Regulation 데이터는 유지됨

                    **예시:**
                    - Japan 삭제
                    - FastAPI가 Japan 규제 데이터 전송
                    - ❌ 검증 실패 → DB 저장 거부
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "404", description = "국가 미존재"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @DeleteMapping("/countries/{id}")
    public ResponseEntity<Void> removeAllowedCountry(@PathVariable Long id) {
        log.info("Removing country from whitelist: id={}", id);
        whitelistService.removeAllowedCountry(id);
        return ResponseEntity.ok().build();
    }

    // ==================== Category Whitelist ====================

    @Operation(
            summary = "허용 카테고리 추가",
            description = """
                    모니터링 허용 제품 카테고리를 화이트리스트에 추가합니다.

                    **동작:**
                    1. allowed_category 테이블에 카테고리명 추가
                    2. 이후 Redis에서 해당 카테고리 데이터 수신 시 검증 통과
                    3. 중복 추가 시 400 에러 반환
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "추가 성공"),
            @ApiResponse(responseCode = "400", description = "중복된 카테고리"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @PostMapping("/categories")
    public ResponseEntity<Long> addAllowedCategory(@RequestBody WhitelistDTO.AddCategoryRequest request) {
        log.info("Adding category to whitelist: {}", request.categoryName());
        Long id = whitelistService.addAllowedCategory(request);
        return ResponseEntity.ok(id);
    }

    @Operation(
            summary = "허용 카테고리 목록 조회",
            description = "현재 화이트리스트에 등록된 모든 카테고리를 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @GetMapping("/categories")
    public ResponseEntity<List<WhitelistDTO.CategoryResponse>> getAllowedCategories() {
        log.info("Fetching all allowed categories");
        List<WhitelistDTO.CategoryResponse> categories = whitelistService.getAllowedCategories();
        return ResponseEntity.ok(categories);
    }

    @Operation(
            summary = "허용 카테고리 삭제",
            description = """
                    화이트리스트에서 카테고리를 제거합니다.

                    **효과:**
                    - 이후 Redis에서 해당 카테고리 데이터 수신 시 검증 실패 (저장 안 됨)
                    - 기존 ProductCategory 테이블 및 Regulation 데이터는 유지됨
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "404", description = "카테고리 미존재"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> removeAllowedCategory(@PathVariable Long id) {
        log.info("Removing category from whitelist: id={}", id);
        whitelistService.removeAllowedCategory(id);
        return ResponseEntity.ok().build();
    }
}
