package com.airegtracer.app.controller;

import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.repository.ProductCategoryRepository;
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
import java.util.stream.Collectors;

/**
 * @className : ProductCategoryController
 * @description : 제품 카테고리 조회 API
 *
 *                Admin Page 2에서 카테고리 Dropdown에 사용
 *                - 전체 카테고리 조회 (GET /api/categories)
 *
 * @author wjddu
 * @Date 2025-12-12
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-12    wjddu        최초생성 - Admin Page 2 카테고리 Dropdown용
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
@Tag(name = "Product Category", description = "제품 카테고리 API - Admin Page 2 Dropdown용")
public class ProductCategoryController {

    private final ProductCategoryRepository productCategoryRepository;

    /**
     * 전체 카테고리 조회
     * GET /api/categories
     *
     * 용도:
     * - Admin Page 2에서 카테고리 Dropdown에 사용
     * - Frontend에서 카테고리 목록을 받아서 select option 생성
     *
     * @return 카테고리 응답 DTO 리스트
     */
    @Operation(
        summary = "전체 카테고리 조회",
        description = "등록된 모든 제품 카테고리를 조회합니다.\n\n" +
                      "**용도:**\n" +
                      "- Admin Page 2 제품 등록 시 카테고리 Dropdown에 사용\n\n" +
                      "**응답 구조:**\n" +
                      "- id: 카테고리 ID\n" +
                      "- product_category: 카테고리명\n" +
                      "- created_at: 생성일"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = CategoryResponse.class)
            )
        )
    })
    @GetMapping
    public ResponseEntity<List<CategoryResponse>> getCategories() {
        log.info("Fetching all product categories");

        List<ProductCategoryEntity> categories = productCategoryRepository.findAll();

        List<CategoryResponse> response = categories.stream()
                .map(CategoryResponse::from)
                .collect(Collectors.toList());

        log.info("Found {} categories", response.size());

        return ResponseEntity.ok(response);
    }

    /**
     * 카테고리 응답 DTO
     */
    public record CategoryResponse(
        Long id,
        String productCategory,
        String createdAt
    ) {
        public static CategoryResponse from(ProductCategoryEntity entity) {
            return new CategoryResponse(
                entity.getId(),
                entity.getProductCategory(),
                entity.getCreatedAt() != null
                    ? entity.getCreatedAt().toString()
                    : null
            );
        }
    }
}
