package com.airegtracer.app.repository;

import com.airegtracer.app.entity.AffectedProductEntity;
import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.RegulationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 *
 * @className : AffectedProductRepository
 * @description : 영향 받는 제품 Repository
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
public interface AffectedProductRepository extends JpaRepository<AffectedProductEntity, Long> {

    /**
     * 특정 Regulation의 영향 받는 제품 조회
     *
     * Page 2-1 우측 "Affected Products" 테이블용
     * 인덱스: idx_affected_product_regulation 사용
     *
     * @param regulation Regulation 엔티티
     * @return 영향 받는 제품 리스트
     */
    List<AffectedProductEntity> findByRegulation(RegulationEntity regulation);

    /**
     * 특정 Regulation ID의 영향 받는 제품 조회
     *
     * @param regulationId Regulation ID
     * @return 영향 받는 제품 리스트
     */
    @Query("SELECT a FROM AffectedProductEntity a WHERE a.regulation.id = :regulationId")
    List<AffectedProductEntity> findByRegulationId(@Param("regulationId") Long regulationId);

    /**
     * 특정 국가의 영향 받는 제품 조회
     *
     * 국가별 통계/분석용
     * 인덱스: idx_affected_product_country 사용
     *
     * @param country Country 엔티티
     * @return 영향 받는 제품 리스트
     */
    List<AffectedProductEntity> findByCountry(CountryEntity country);

    /**
     * 특정 국가 ID의 영향 받는 제품 조회
     *
     * @param countryId 국가 ID
     * @return 영향 받는 제품 리스트
     */
    @Query("SELECT a FROM AffectedProductEntity a WHERE a.country.id = :countryId")
    List<AffectedProductEntity> findByCountryId(@Param("countryId") Long countryId);

    /**
     * 특정 Regulation + Country 조합의 영향 받는 제품 조회
     *
     * 복합 조건 조회용
     *
     * @param regulation Regulation 엔티티
     * @param country Country 엔티티
     * @return 영향 받는 제품 리스트
     */
    List<AffectedProductEntity> findByRegulationAndCountry(RegulationEntity regulation, CountryEntity country);

    /**
     * 제품명으로 검색 (부분 일치)
     *
     * 관리자 페이지 검색 기능용
     *
     * @param name 제품명 (부분 일치)
     * @return 영향 받는 제품 리스트
     */
    @Query("SELECT a FROM AffectedProductEntity a WHERE a.name LIKE %:name%")
    List<AffectedProductEntity> findByNameContaining(@Param("name") String name);

    /**
     * 특정 Regulation의 영향 받는 제품 개수 조회
     *
     * 통계용
     *
     * @param regulationId Regulation ID
     * @return 제품 개수
     */
    @Query("SELECT COUNT(a) FROM AffectedProductEntity a WHERE a.regulation.id = :regulationId")
    long countByRegulationId(@Param("regulationId") Long regulationId);

    /**
     * 특정 국가의 영향 받는 제품 개수 조회
     *
     * 통계용
     *
     * @param countryId 국가 ID
     * @return 제품 개수
     */
    @Query("SELECT COUNT(a) FROM AffectedProductEntity a WHERE a.country.id = :countryId")
    long countByCountryId(@Param("countryId") Long countryId);

    /**
     * Regulation 삭제 시 AffectedProduct도 함께 삭제
     *
     * Cascade 설정으로 자동 처리되지만, 명시적 삭제 메서드 제공
     *
     * @param regulationId Regulation ID
     */
    void deleteByRegulationId(Long regulationId);
}
