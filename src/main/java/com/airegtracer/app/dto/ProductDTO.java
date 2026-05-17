package com.airegtracer.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 *
 * @className : ProductDTO
 * @description : 제품 정보 DTO - Record 기반 요청/응답 객체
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
 *   2025-12-13    wjddu        Initial creation - Record 기반 DTO
 *   2025-12-14    wjddu        AttributeValue 내부 Record 추가
 *   2025-12-16    wjddu        PublicResponse DTO 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
public class ProductDTO {

    @Schema(name = "ProductCreate", description = "제품 생성 요청 DTO")
    public record Create(
            @NotBlank @Size(max = 30)
            String productName,

            @NotBlank
            String countryName,

            @NotBlank @Size(max = 3)
            String countryCode,

            @NotBlank
            String categoryName,

            @NotBlank
            String price,

            List<AttributeValue> attributes
    ) {

        /** product 테이블 INSERT 용 Map 생성 */
        public Map<String, String> values() {
            Map<String, String> map = new LinkedHashMap<>();

            // 1) 제품명 넣기 (필수)
            map.put("product_name", this.productName);

            map.put("price", this.price);

            // 2) 동적 속성 컬럼
            if (attributes != null) {
                for (AttributeValue attr : attributes) {
                    if (attr == null) continue;
                    String name = attr.name();
                    if (name == null || name.isBlank()) continue;

                    String value = attr.value();
                    // value가 null이면 빈 문자열 정도로 통일해도 됨
                    map.put(name, value != null ? value : "");
                }
            }

            return map;
        }

        /**
         * 동적 속성 값 DTO
         *
         * - name : product 테이블에 실제 존재하는 컬럼명 (AttributeEntity.name)
         * - label: (선택) 프론트/로그용 표시 이름. INSERT 시에는 사용하지 않음.
         * - value: 저장할 실제 값
         */
        public record AttributeValue(
                @NotBlank
                String name,
                String label,
                String value
        ) {}
    }

    /** 제품 응답 DTO (필요한 필드만 우선 노출) */
    public record Response(
            Long id,
            String productName,
            String country,
            String category,
            Map<String, String> attributes
    ) {}

    /**
     * 공개용 응답 DTO (AdminPage2 리스트용)
     */
    public record PublicResponse(
            String country_code,
            String country,
            String product_name,
            String product_category,
            String price,
            List<Map<String, String>> attribute
    ) {}

    // ⭐⭐⭐ Update DTO 제대로 구현
    @Schema(name = "ProductUpdate", description = "제품 수정 요청 DTO")
    public record Update(
            // 수정할 제품명 (선택)
            @Size(max = 30)
            String productName,

            // FastAPI 동기화를 위한 정보 (선택)
            String countryName,

            @Size(max = 3)
            String countryCode,

            String categoryName,

            // 수정할 가격 (선택)
            String price,

            // 수정할 동적 속성들 (선택)
            List<AttributeValue> attributes
    ) {
        /**
         * product 테이블 UPDATE 용 Map 생성
         * null이 아닌 필드만 포함
         */
        public Map<String, String> values() {
            Map<String, String> map = new LinkedHashMap<>();

            // 1) 제품명이 있으면 추가
            if (this.productName != null && !this.productName.isBlank()) {
                map.put("product_name", this.productName);
            }

            // 2) 가격이 있으면 추가
            if (this.price != null) {
                map.put("price", this.price);
            }

            // 3) 동적 속성 컬럼
            if (attributes != null) {
                for (AttributeValue attr : attributes) {
                    if (attr == null) continue;
                    String name = attr.name();
                    if (name == null || name.isBlank()) continue;

                    String value = attr.value();
                    map.put(name, value != null ? value : "");
                }
            }

            return map;
        }

        /**
         * 동적 속성 값 DTO (Create와 동일 구조)
         */
        public record AttributeValue(
                @NotBlank
                String name,
                String label,
                String value
        ) {}
    }
}
