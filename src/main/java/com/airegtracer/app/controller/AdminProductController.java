package com.airegtracer.app.controller;

import com.airegtracer.app.dto.ProductDTO;
import com.airegtracer.app.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 *
 * @className : AdminProductController
 * @description : 관리자용 상품 관리 컨트롤러 - 상품 생성/수정/삭제 API (ADMIN 권한 필요)
 *
 * @modification : 2025-12-13(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-13
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-13    wjddu        Initial creation
 *   2025-12-14    wjddu        동적 속성(Attribute) 저장 로직 추가
 *   2025-12-16    wjddu        Bulk 생성/수정 API 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
@Tag(name = "AdminProduct", description = "관리자용 상품 관리 API")
public class AdminProductController {

    private static final Logger log = LoggerFactory.getLogger(AdminProductController.class);

    private final ProductService productService;

    @Operation(summary = "상품 단건 생성")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "생성 성공", content = @Content(schema = @Schema(implementation = Long.class))),
            @ApiResponse(responseCode = "400", description = "유효성 검사 실패"),
            @ApiResponse(responseCode = "404", description = "국가/카테고리 미존재")
    })
    @PostMapping
    public Long create(@RequestBody ProductDTO.Create dto) {
        return productService.create(dto);
    }

    @Operation(summary = "상품 목록 조회(관리자)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductDTO.Response.class))))
    })
    @GetMapping
    public List<ProductDTO.Response> list() {
        // Admin Page 2 진입 시 FastAPI → DB 동기화 한 번 수행
        try {
            productService.syncFromFastApi();
        } catch (Exception e) {
            // 동기화 실패 시 로그만 남기고 기존 DB 데이터 반환
            log.warn("FastAPI product sync failed: {}", e.getMessage());
        }
        return productService.findAll();
    }

    @Operation(summary = "상품 수정")
    @PutMapping("/{id}")
    public void update(@PathVariable Long id, @RequestBody ProductDTO.Update dto) {
        productService.update(id, dto);
    }

    @Operation(summary = "상품 삭제")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }

    /**
     * 제품 삭제 - country + product_name 쿼리 파라미터로 삭제 (FastAPI 연동용)
     */
    @DeleteMapping(params = {"country", "product_name"})
    public void deleteByCountryAndName(@RequestParam("country") String country,
                                       @RequestParam("product_name") String productName) {
        productService.deleteByCountryAndName(country, productName);
    }

    /**
     * FastAPI → DB 제품 동기화 트리거
     */
    @PostMapping("/sync")
    public int syncFromFastApi() {
        return productService.syncFromFastApi();
    }
}
