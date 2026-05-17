package com.airegtracer.app.repository;

import com.airegtracer.app.entity.AllowedCountryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * @className : AllowedCountryRepository
 * @description : 모니터링 허용 국가 화이트리스트 Repository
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
public interface AllowedCountryRepository extends JpaRepository<AllowedCountryEntity, Long> {

    /**
     * 국가명으로 화이트리스트 조회
     *
     * @param countryName 국가명
     * @return Optional<AllowedCountryEntity>
     */
    Optional<AllowedCountryEntity> findByCountryName(String countryName);

    /**
     * 국가명 존재 여부 확인
     *
     * @param countryName 국가명
     * @return 존재 여부
     */
    boolean existsByCountryName(String countryName);
}
