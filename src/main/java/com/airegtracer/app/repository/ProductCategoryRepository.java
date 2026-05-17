package com.airegtracer.app.repository;

import com.airegtracer.app.entity.ProductCategoryEntity;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 *
 * @className : ProductCategoryRepository
 * @description : 제품 카테고리 Repository
 *
 * @author wjddu
 * @Date 2025-12-05
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        최초생성 - 범용 규제 모니터링 플랫폼 확장
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Repository
public interface ProductCategoryRepository extends JpaRepository<ProductCategoryEntity, Long> {

    /**
     * 카테고리명으로 조회
     * <p>
     * Redis 데이터 매핑 시 사용
     * 예: "product_category": "tobacco" → ProductCategoryEntity 조회
     *
     * @param productCategory 카테고리명
     * @return Optional<ProductCategoryEntity>
     */

    Optional<ProductCategoryEntity> findByProductCategory(String productCategory);

    /**
     * 카테고리명 존재 여부 확인
     *
     * 관리자 페이지 CRUD 검증용
     *
     * @param productCategory 카테고리명
     * @return 존재 여부
     */
    boolean existsByProductCategory(String productCategory);

    /**
     * 카테고리명으로 삭제
     *
     * 관리자 페이지 DELETE용
     *
     * @param productCategory 카테고리명
     */
    void deleteByProductCategory(String productCategory);

    /**
     * 특정 카테고리의 규제 개수 조회
     *
     * 통계/분석용
     *
     * @param categoryId 카테고리 ID
     * @return 규제 개수
     */
    @Query("SELECT COUNT(r) FROM RegulationEntity r WHERE r.category.id = :categoryId")
    long countRegulationsByCategoryId(@Param("categoryId") Long categoryId);

}
