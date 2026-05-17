package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * @className : AllowedCategoryEntity
 * @description : 모니터링 허용 제품 카테고리 화이트리스트 Entity
 *
 *                Redis 수신 데이터 검증용 화이트리스트
 *                이 테이블에 없는 카테고리는 Redis 데이터 수신 시 거부됨
 *
 * @author wjddu
 * @Date 2025-12-11
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-11    wjddu        최초생성 - Hard Validation 전략
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "allowed_category",
       indexes = @Index(name = "idx_allowed_category_name", columnList = "category_name"))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AllowedCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 허용된 제품 카테고리명
     * ProductCategory 테이블의 product_category 컬럼과 매칭
     */
    @Column(name = "category_name", unique = true, nullable = false, length = 100)
    private String categoryName;

    /**
     * 화이트리스트 추가 시점
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 생성 팩토리 메서드
     *
     * @param categoryName 카테고리명
     * @return AllowedCategoryEntity
     */
    public static AllowedCategoryEntity create(String categoryName) {
        return AllowedCategoryEntity.builder()
                .categoryName(categoryName.trim())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
