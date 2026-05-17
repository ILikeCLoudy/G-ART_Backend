package com.airegtracer.app.repository;

import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.MonitoringCountryCategoryEntity;
import com.airegtracer.app.entity.ProductCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * @className : MonitoringCountryCategoryRepository
 * @description : 국가 × 카테고리 모니터링 매핑 Repository
 *
 * @author SKAX
 * @Date 2025-12-09
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-09    SKAX         최초생성
 *   2025-12-12    wjddu        Dashboard Whitelist 조회 메서드 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Repository
public interface MonitoringCountryCategoryRepository
        extends JpaRepository<MonitoringCountryCategoryEntity, Long> {

    /** 특정 국가의 모니터링 카테고리 전체 */
    List<MonitoringCountryCategoryEntity> findByCountry_Id(Long countryId);

    /** 국가 + 카테고리로 하나 찾기 */
    Optional<MonitoringCountryCategoryEntity> findByCountry_IdAndCategory_Id(Long countryId, Long categoryId);

    /**
     * 활성화된 모니터링 매핑 전체 조회 (Country, Category Fetch Join)
     *
     * Dashboard용 - N+1 문제 방지
     *
     * @return 활성 매핑 목록
     */
    @Query("SELECT m FROM MonitoringCountryCategoryEntity m " +
           "LEFT JOIN FETCH m.country c " +
           "LEFT JOIN FETCH m.category cat " +
           "WHERE m.isActive = true " +
           "ORDER BY c.country ASC, cat.productCategory ASC")
    List<MonitoringCountryCategoryEntity> findAllActiveWithCountryAndCategory();

    /**
     * 모든 매핑 조회 (활성/비활성 포함, Country, Category Fetch Join)
     *
     * Admin API용
     *
     * @return 전체 매핑 목록
     */
    @Query("SELECT m FROM MonitoringCountryCategoryEntity m " +
           "LEFT JOIN FETCH m.country c " +
           "LEFT JOIN FETCH m.category cat " +
           "ORDER BY m.isActive DESC, c.country ASC, cat.productCategory ASC")
    List<MonitoringCountryCategoryEntity> findAllWithCountryAndCategory();

    /**
     * 특정 국가 × 카테고리 매핑 존재 여부 확인
     *
     * @param country 국가 엔티티
     * @param category 카테고리 엔티티
     * @return 존재 여부
     */
    boolean existsByCountryAndCategory(CountryEntity country, ProductCategoryEntity category);

    /**
     * 특정 국가 × 카테고리 매핑 조회
     *
     * @param country 국가 엔티티
     * @param category 카테고리 엔티티
     * @return 매핑 엔티티 (Optional)
     */
    Optional<MonitoringCountryCategoryEntity> findByCountryAndCategory(CountryEntity country, ProductCategoryEntity category);

    /**
     * 특정 국가의 활성 매핑 목록 조회
     *
     * @param country 국가 엔티티
     * @return 활성 매핑 목록
     */
    @Query("SELECT m FROM MonitoringCountryCategoryEntity m " +
           "LEFT JOIN FETCH m.category cat " +
           "WHERE m.country = :country AND m.isActive = true " +
           "ORDER BY cat.productCategory ASC")
    List<MonitoringCountryCategoryEntity> findAllActiveByCountry(@Param("country") CountryEntity country);

    /**
     * 특정 카테고리의 활성 매핑 목록 조회
     *
     * @param category 카테고리 엔티티
     * @return 활성 매핑 목록
     */
    @Query("SELECT m FROM MonitoringCountryCategoryEntity m " +
           "LEFT JOIN FETCH m.country c " +
           "WHERE m.category = :category AND m.isActive = true " +
           "ORDER BY c.country ASC")
    List<MonitoringCountryCategoryEntity> findAllActiveByCategory(@Param("category") ProductCategoryEntity category);

    /**
     * 활성 매핑 개수 조회
     *
     * @return 활성 매핑 개수
     */
    long countByIsActiveTrue();
}
