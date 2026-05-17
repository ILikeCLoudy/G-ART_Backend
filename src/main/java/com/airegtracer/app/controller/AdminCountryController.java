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
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 *
 * @className : AdminCountryController
 * @description : 관리자용 국가 관리 컨트롤러 - 국가 생성/수정/삭제 API
 *
 * @modification : 2025-12-10(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        Initial creation
 *   2025-12-12    wjddu        Bulk 생성 API 추가
 *   2025-12-14    wjddu        OpenAPI 문서화 보강
 *
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api/admin/countries")
@RequiredArgsConstructor
@Tag(name = "AdminCountry", description = "관리자용 국가 관리 API")
public class AdminCountryController {

    private final CountryService countryService;

    @Operation(summary = "국가 단건 생성")
    @PostMapping
    public CountryDTO.Response create(@RequestBody CountryDTO.Create dto) {
        return countryService.create(dto);
    }

    @Operation(summary = "국가 + 카테고리 Bulk 생성")
    @PostMapping("/bulk")
    public void createBulk(@RequestBody List<CountryDTO.Create> list) {
        countryService.bulkCreate(list);
    }

    @Operation(
            summary = "국가 목록 조회(관리자)",
            description = "관리자용 리스트 엔드포인트. 공개 조회와 동일 데이터를 반환하지만 ADMIN 권한이 필요합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CountryDTO.Response.class))))
    })
    @GetMapping
    public List<CountryDTO.Response> list() {
        return countryService.list();
    }

    @Operation(summary = "국가 삭제")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        countryService.delete(id);
    }
}
