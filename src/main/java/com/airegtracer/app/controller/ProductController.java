package com.airegtracer.app.controller;

import com.airegtracer.app.dto.ProductDTO;
import com.airegtracer.app.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * @className : ProductController
 * @description : 제품 관리 API 컨트롤러
 * 국가 + 카테고리에 속하는 제품을 관리한다.
 *
 * @author
 * @Date 2025-12
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * 제품 생성 API
     * POST /api/admin/products
     */
    @Operation(
            summary = "제품 생성",
            description = """
                    새로운 제품을 등록합니다.

                    ■ 요청 필드
                    - product_name : 제품명
                    - countryId : 국가 ID
                    - categoryId : 카테고리 ID
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "생성 성공",
                    content = @Content(schema = @Schema(implementation = ProductDTO.Response.class))
            ),
            @ApiResponse(responseCode = "400", description = "유효성 실패"),
            @ApiResponse(responseCode = "404", description = "국가 또는 카테고리 ID 미존재"),
            @ApiResponse(responseCode = "500", description = "서버 오류")
    })
    /** 제품 1개 등록 */
    @PostMapping
    public Long create(@RequestBody ProductDTO.Create dto) {
        return productService.create(dto);
    }


    /** 제품 목록 조회 */
    @GetMapping
    public List<ProductDTO.Response> list() {
        return productService.findAll();
    }

    // 추가: 제품 단건 조회
    @Operation(summary = "제품 단건 조회")
    @GetMapping("/{id}")
    public ProductDTO.Response get(@PathVariable Long id) {
        return productService.findById(id);
    }

    // 추가: 제품 수정
    @Operation(summary = "제품 수정")
    @PutMapping("/{id}")
    public void update(@PathVariable Long id, @RequestBody ProductDTO.Update dto) {
        productService.update(id, dto);
    }

    // 추가: 제품 삭제
    @Operation(summary = "제품 삭제")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }

}
