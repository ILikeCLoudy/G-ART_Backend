package com.airegtracer.app.repository;

import com.airegtracer.app.entity.AllowedCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * @className : AllowedCategoryRepository
 * @description : 모니터링 허용 카테고리 화이트리스트 Repository
 *
 * @author wjddu
 * @Date 2025-12-11
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-11    wjddu        최초생성
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Repository
public interface AllowedCategoryRepository extends JpaRepository<AllowedCategoryEntity, Long> {

    /**
     * 카테고리명으로 화이트리스트 조회
     *
     * @param categoryName 카테고리명
     * @return Optional<AllowedCategoryEntity>
     */
    Optional<AllowedCategoryEntity> findByCategoryName(String categoryName);

    /**
     * 카테고리명 존재 여부 확인
     *
     * @param categoryName 카테고리명
     * @return 존재 여부
     */
    boolean existsByCategoryName(String categoryName);
}
