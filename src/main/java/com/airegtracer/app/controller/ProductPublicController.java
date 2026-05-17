package com.airegtracer.app.controller;

import com.airegtracer.app.dto.ProductDTO;
import com.airegtracer.app.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 *
 * @className : ProductPublicController
 * @description : 공개용 제품 목록 API - 국가별/카테고리별 제품 조회 (AdminPage2)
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
 *   2025-12-15    wjddu        필터링 조건 최적화 (국가/카테고리)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api/v1/product")
@RequiredArgsConstructor
public class ProductPublicController {

    private final ProductService productService;

    @GetMapping
    public List<ProductDTO.PublicResponse> list(
            @RequestParam(name = "country", required = false) String country,
            @RequestParam(name = "product_category", required = false) String productCategory
    ) {
        return productService.findPublic(country, productCategory);
    }
}
