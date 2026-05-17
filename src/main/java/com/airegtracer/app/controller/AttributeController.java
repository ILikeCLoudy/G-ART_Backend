package com.airegtracer.app.controller;

import com.airegtracer.app.dto.AttributeDTO;
import com.airegtracer.app.service.AttributeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author SKAX
 * @version 1.1
 * @className : AttributeController
 * @description : 제품 속성 동적 관리 API - Product 테이블에 런타임 컬럼 추가
 * @modification : 25. 12. 8.(SKAX) 최초생성
 *                 25. 12. 10.(wjddu) OpenAPI 어노테이션 추가
 * @Date 25. 12. 8.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * 25. 12. 10.   wjddu       OpenAPI 어노테이션 추가
 * <p>
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api/attributes")
@RequiredArgsConstructor
@Tag(name = "Attribute", description = "제품 속성 동적 관리 API - Product 테이블 컬럼 추가/조회")
public class AttributeController {

    private final AttributeService attributeService;

    /**
     * 제품 속성 여러 개 등록 API
     * POST /api/attributes
     *
     * Product 테이블에 동적으로 컬럼을 추가합니다.
     * 예: brand(브랜드), capacity(용량), nicotine(니코틴 함량) 등
     *
     * @param req 속성 생성 요청 목록
     */
    @Operation(
        summary = "제품 속성 여러 개 등록",
        description = "Product 테이블에 동적으로 컬럼을 추가합니다.\n\n" +
                      "**동작 방식:**\n" +
                      "1. 속성 메타데이터를 attribute 테이블에 저장 (name, label)\n" +
                      "2. ALTER TABLE product ADD COLUMN {name} VARCHAR(255) 실행\n" +
                      "3. 이미 존재하는 속성은 skip\n\n" +
                      "**예시:**\n" +
                      "- name: 'brand', label: '브랜드'\n" +
                      "- name: 'capacity', label: '용량'\n" +
                      "- name: 'nicotine', label: '니코틴 함량'\n\n" +
                      "**주의:**\n" +
                      "- name은 영문자, 숫자, 언더스코어(_)만 허용\n" +
                      "- name은 영문자 또는 언더스코어로 시작해야 함"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "속성 등록 성공 (이미 존재하는 속성은 skip)"
        ),
        @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (속성명 형식 오류)"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류 (DB 오류 등)"
        )
    })
    @PostMapping
    public void addAttributes(@RequestBody List<AttributeDTO.Create> req) {
        attributeService.addAttributes(req);
    }

    /**
     * 현재 등록된 속성 전체 조회 API
     * GET /api/attributes
     *
     * @return 속성 목록
     */
    @Operation(
        summary = "현재 등록된 속성 전체 조회",
        description = "Product 테이블에 등록된 모든 동적 속성 정보를 조회합니다.\n\n" +
                      "**응답 정보:**\n" +
                      "- id: 속성 ID\n" +
                      "- name: 속성명 (컬럼명)\n" +
                      "- label: 속성 표시명 (UI용)"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                array = @ArraySchema(schema = @Schema(implementation = AttributeDTO.Response.class))
            )
        ),
        @ApiResponse(
            responseCode = "500",
            description = "서버 오류"
        )
    })
    @GetMapping
    public List<AttributeDTO.Response> list() {
        return attributeService.list();
    }
}

