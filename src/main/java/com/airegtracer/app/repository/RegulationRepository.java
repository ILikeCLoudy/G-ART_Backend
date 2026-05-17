package com.airegtracer.app.repository;

import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.RegulationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 *
 * @className : RegulationRepository
 * @description : 규제 Repository
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 2.1
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        - 범용 규제 모니터링 플랫폼 확장
 *                              - ProductCategory 관련 쿼리 추가
 *                              - 날짜 범위 조회 쿼리 추가 (BETWEEN)
 *                              - PREVIOUS 찾기 쿼리 추가
 *                              - AffectedProduct Fetch Join 쿼리 추가
 *   2025-12-08    wjddu        - 사용하지 않는 쿼리 메서드 삭제
 *                              - findByImpactLevelGreaterThanEqual 삭제
 *                              - findByPublishedAtBetween 삭제
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Repository
public interface RegulationRepository extends JpaRepository<RegulationEntity, Long> {

    // ============================================
    // 기본 조회 쿼리
    // ============================================

    /**
     * 국가별 규제 조회
     *
     * @param country Country 엔티티
     * @return 규제 리스트
     */
    List<RegulationEntity> findByCountry(CountryEntity country);

    /**
     * 국가명으로 규제 조회
     *
     * @param countryName 국가명
     * @return 규제 리스트
     */
    @Query("SELECT r FROM RegulationEntity r WHERE r.country.country = :countryName")
    List<RegulationEntity> findByCountryName(@Param("countryName") String countryName);

    /**
     * 국가명 + 카테고리명으로 규제 조회
     *
     * Page 2 - product_category 파라미터 필터링용
     *
     * @param countryName 국가명
     * @param categoryName 카테고리명
     * @return 규제 리스트
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category cat " +
           "WHERE c.country = :countryName " +
           "AND cat.productCategory = :categoryName " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findByCountryNameAndCategoryName(
        @Param("countryName") String countryName,
        @Param("categoryName") String categoryName
    );

    // ============================================
    // Page 1 - Dashboard 쿼리
    // ============================================

    /**
     * 최근 규제 조회 (lastUpdate 기준 내림차순) - DEPRECATED
     *
     * @deprecated Use findLatestRegulationPerCountryAndCategory instead
     *
     * Page 1 Dashboard - Recent Regulatory Updates용
     * 인덱스: idx_regulation_date 사용
     *
     * @param pageable 페이징 (LIMIT 제어)
     * @return 최근 규제 리스트
     */
    @Deprecated
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country " +
           "LEFT JOIN FETCH r.category " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findRecentRegulationsWithCountryAndCategory(Pageable pageable);

    /**
     * 국가별 × 카테고리별 최신 규제 조회 (각 조합당 1개씩)
     *
     * Page 1 Dashboard - Recent Regulatory Updates용 (V2)
     *
     * 예시:
     * - Australia + tobacco → 최신 1개
     * - Australia + e-cigarette → 최신 1개
     * - Taiwan + tobacco → 최신 1개
     *
     * 구현: 서브쿼리로 (country_id, category_id) 조합별 MAX(last_update) 찾고,
     *       해당 날짜의 규제만 조회
     *
     * @return 국가 × 카테고리별 최신 규제 리스트
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category cat " +
           "WHERE (c.id, cat.id, r.lastUpdate) IN (" +
           "    SELECT r2.country.id, r2.category.id, MAX(r2.lastUpdate) " +
           "    FROM RegulationEntity r2 " +
           "    GROUP BY r2.country.id, r2.category.id" +
           ") " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findLatestRegulationPerCountryAndCategory();


    /**
     * 특정 날짜의 규제 조회
     *
     * Dashboard에서 당일 변경 감지용
     *
     * @param date 조회 날짜
     * @return 규제 리스트
     */
    @Query("SELECT r FROM RegulationEntity r WHERE r.lastUpdate = :date")
    List<RegulationEntity> findByLastUpdate(@Param("date") LocalDate date);

    /**
     * 각 국가별 최신 규제 조회
     *
     * Dashboard 통계용
     *
     * @return 국가별 최신 규제 리스트
     */
    @Query("SELECT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country " +
           "LEFT JOIN FETCH r.category " +
           "WHERE r.id IN (" +
           "    SELECT MAX(r2.id) FROM RegulationEntity r2 " +
           "    GROUP BY r2.country.id" +
           ") " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findLatestRegulationPerCountry();

    // ============================================
    // Page 2-1 - Regulation List 쿼리
    // ============================================

    /**
     * 특정 국가의 최신 규제 1개 조회 (디폴트)
     *
     * Page 2-1 디폴트 상태 (날짜 선택 안 했을 때)
     * 인덱스: idx_regulation_country_date 사용
     *
     * @param countryName 국가명
     * @param pageable Pageable.ofSize(1)
     * @return 최신 규제 리스트 (1개)
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE c.country = :countryName " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findLatestByCountryName(
        @Param("countryName") String countryName,
        Pageable pageable
    );

    /**
     * 특정 국가의 날짜 범위 규제 조회 (BETWEEN)
     *
     * Page 2-1 날짜 선택 시
     * 인덱스: idx_regulation_country_date 사용
     *
     * 예: 11/10 ~ 12/5 범위의 모든 규제
     *
     * @param countryName 국가명
     * @param startDate 시작 날짜 (inclusive)
     * @param endDate 종료 날짜 (inclusive)
     * @return 규제 리스트 (최신순)
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE c.country = :countryName " +
           "AND r.lastUpdate BETWEEN :startDate AND :endDate " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findByCountryAndDateRange(
        @Param("countryName") String countryName,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    // ============================================
    // Page 2-2 - Regulation Comparison 쿼리
    // ============================================

    /**
     * 특정 국가의 특정 날짜 규제 조회 (해당 날짜의 가장 최신 created_at 데이터)
     *
     * Page 2-2 LATEST 조회용 (date 기준, 같은 날짜 내에서는 created_at 최신순)
     * 인덱스: idx_regulation_country_date 사용
     *
     * 동작: 같은 날짜에 여러 규제가 있으면 created_at이 가장 늦은 것을 반환
     *
     * @param countryName 국가명
     * @param date 조회할 날짜
     * @param pageable Pageable.ofSize(1)
     * @return 해당 날짜의 최신 규제 리스트 (1개)
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE c.country = :countryName " +
           "AND r.lastUpdate = :date " +
           "ORDER BY r.createdAt DESC")
    List<RegulationEntity> findByCountryAndDate(
        @Param("countryName") String countryName,
        @Param("date") LocalDate date,
        Pageable pageable
    );

    /**
     * 특정 국가의 특정 날짜 이전 규제 조회 (PREVIOUS)
     *
     * Page 2-2 LATEST vs PREVIOUS 비교용
     * 인덱스: idx_regulation_country_date 사용
     *
     * 예: 12/16 규제의 PREVIOUS = 12/15 규제 (그 날의 가장 최신 created_at)
     *
     * 동작:
     * 1. lastUpdate가 currentDate보다 작은 날짜 중 가장 최근 날짜 찾기
     * 2. 그 날짜에 여러 규제가 있으면 created_at이 가장 늦은 것 반환
     *
     * @param countryName 국가명
     * @param currentDate 현재 규제의 lastUpdate
     * @param pageable Pageable.ofSize(1)
     * @return PREVIOUS 규제 리스트 (1개)
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE c.country = :countryName " +
           "AND r.lastUpdate < :currentDate " +
           "ORDER BY r.lastUpdate DESC, r.createdAt DESC")
    List<RegulationEntity> findPreviousRegulationByCountry(
        @Param("countryName") String countryName,
        @Param("currentDate") LocalDate currentDate,
        Pageable pageable
    );

    /**
     * 특정 Regulation의 PREVIOUS 찾기 (ID 기반 - Deprecated)
     *
     * @deprecated Use findPreviousRegulationByCountry instead
     *
     * @param countryId 국가 ID
     * @param currentDate 현재 규제의 lastUpdate
     * @param pageable Pageable.ofSize(1)
     * @return PREVIOUS 규제 (Optional)
     */
    @Deprecated
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE c.id = :countryId " +
           "AND r.lastUpdate < :currentDate " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findPreviousRegulation(
        @Param("countryId") Long countryId,
        @Param("currentDate") LocalDate currentDate,
        Pageable pageable
    );

    /**
     * Regulation ID로 상세 조회 (Fetch Join)
     *
     * Page 2-2 확장 시 사용
     *
     * @param id Regulation ID
     * @return Optional<RegulationEntity>
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country " +
           "LEFT JOIN FETCH r.category " +
           "LEFT JOIN FETCH r.affectedProducts " +
           "WHERE r.id = :id")
    Optional<RegulationEntity> findByIdWithDetails(@Param("id") Long id);

    // ============================================
    // ProductCategory 관련 쿼리
    // ============================================

    /**
     * 특정 카테고리의 규제 조회
     *
     * 카테고리별 필터링용
     * 인덱스: idx_regulation_category 사용
     *
     * @param categoryId 카테고리 ID
     * @return 규제 리스트
     */
    @Query("SELECT r FROM RegulationEntity r WHERE r.category.id = :categoryId ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 국가 + 카테고리 + 날짜 범위 조합 조회
     *
     * 복합 필터링용 (선택적 인덱스 필요 시)
     *
     * @param countryName 국가명
     * @param categoryId 카테고리 ID
     * @param startDate 시작 날짜
     * @param endDate 종료 날짜
     * @return 규제 리스트
     */
    @Query("SELECT DISTINCT r FROM RegulationEntity r " +
           "LEFT JOIN FETCH r.country c " +
           "LEFT JOIN FETCH r.category cat " +
           "WHERE c.country = :countryName " +
           "AND cat.id = :categoryId " +
           "AND r.lastUpdate BETWEEN :startDate AND :endDate " +
           "ORDER BY r.lastUpdate DESC")
    List<RegulationEntity> findByCountryAndCategoryAndDateRange(
        @Param("countryName") String countryName,
        @Param("categoryId") Long categoryId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    // ============================================
    // 통계 및 분석 쿼리
    // ============================================

    /**
     * 최근 24시간 내 생성된 Regulation 개수
     *
     * @param since 기준 시간
     * @return 규제 개수
     */
    @Query("SELECT COUNT(r) FROM RegulationEntity r WHERE r.createdAt >= :since")
    long countRegulationsCreatedSince(@Param("since") LocalDateTime since);

    /**
     * 특정 국가의 규제 개수
     *
     * @param countryId 국가 ID
     * @return 규제 개수
     */
    @Query("SELECT COUNT(r) FROM RegulationEntity r WHERE r.country.id = :countryId")
    long countByCountryId(@Param("countryId") Long countryId);

    /**
     * 특정 카테고리의 규제 개수
     *
     * @param categoryId 카테고리 ID
     * @return 규제 개수
     */
    @Query("SELECT COUNT(r) FROM RegulationEntity r WHERE r.category.id = :categoryId")
    long countByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 가장 최근 Regulation의 lastUpdate
     *
     * @return 최신 날짜
     */
    @Query("SELECT MAX(r.lastUpdate) FROM RegulationEntity r")
    LocalDate findLatestUpdateDate();
}
