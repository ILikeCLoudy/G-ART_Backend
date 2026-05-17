package com.airegtracer.app.repository;

import com.airegtracer.app.entity.CountryEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 *
 * @className : CountryRepository
 * @description : 국가 Repository
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        필드명 변경 (name → country)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Repository
public interface CountryRepository extends JpaRepository<CountryEntity, Long> {

    /**
     * 국가명으로 조회
     *
     * Redis 데이터 매핑 시 사용
     * API 경로 파라미터 조회 시 사용 (/api/regulations/{country})
     *
     * @param country 국가명 (예: "Australia", "Taiwan")
     * @return Optional<CountryEntity>
     */
    Optional<CountryEntity> findByCountry(String country);


    Optional<CountryEntity> findByCountryAndCode(String country, String code);

    /**
     * 국가 코드로 조회
     *
     * ISO 3166-1 alpha-2 코드 조회
     * 인덱스: idx_country_code 사용
     *
     * @param code 국가 코드 (예: "AU", "TW", "KR")
     * @return Optional<CountryEntity>
     */
    Optional<CountryEntity> findByCode(String code);

    /**
     * 국가명 존재 여부 확인
     *
     * 중복 검증용
     *
     * @param country 국가명
     * @return 존재 여부
     */
    boolean existsByCountry(String country);

    /**
     * 국가 코드 존재 여부 확인
     *
     * 중복 검증용
     *
     * @param code 국가 코드
     * @return 존재 여부
     */
    boolean existsByCode(String code);

    /**
     * 특정 국가의 규제 개수 조회
     *
     * 통계/분석용
     *
     * @param countryId 국가 ID
     * @return 규제 개수
     */

    @Query("SELECT COUNT(r) FROM RegulationEntity r WHERE r.country.id = :countryId")
    long countRegulationsByCountryId(@Param("countryId") Long countryId);
}