package com.airegtracer.app.controller;

import com.airegtracer.app.dto.CountryDTO;
import com.airegtracer.app.service.CountryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @className : CountryController
 * @description : 국가 관리 API 컨트롤러 클래스
 * @author wjddu
 * @Date 2025-11-12
 * @version 1.0
 */
@RestController
@RequestMapping("/api/countries")
@RequiredArgsConstructor
@Tag(name = "Country", description = "국가 관리 API - 국가 정보 생성 및 조회")
public class CountryController {

    private final CountryService countryService;

    /**
     * 국가 정보 생성 API
     * POST /api/admin/countries
     *
     * @param dto 국가 생성 요청 DTO
     * @return 생성된 국가 정보
     */
    @Operation(
            summary = "국가 정보 생성",
            description = "새로운 국가 정보를 생성합니다.\n\n" +
                    "**필수 정보:**\n" +
                    "- 국가명 (name)\n" +
                    "- 흡연 가능 연령 (age)"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "생성 성공",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CountryDTO.Response.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "잘못된 요청 (validation 실패)"
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류"
            )
    })
    @PostMapping
    public CountryDTO.Response create(@RequestBody CountryDTO.Create dto) {
        return countryService.create(dto);
    }

    @PostMapping("/bulk")
    public void createBulk(@RequestBody List<CountryDTO.Create> list) {
        countryService.bulkCreate(list);
    }

    /**
     * 전체 국가 목록 조회 API
     * GET /api/countries
     *
     * @return 국가 목록
     */
    @Operation(
            summary = "전체 국가 목록 조회",
            description = "시스템에 등록된 모든 국가 정보를 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "조회 성공",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = CountryDTO.Response.class))
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류"
            )
    })
    @GetMapping
    public List<CountryDTO.Response> list() {
        return countryService.list();
    }

    @GetMapping("/{id}")
    public CountryDTO.Response get(@PathVariable Long id) {
        return countryService.findById(id);   // 이제 정상 작동
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        countryService.delete(id);
    }
}