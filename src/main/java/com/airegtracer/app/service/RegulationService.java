package com.airegtracer.app.service;

import com.airegtracer.app.dto.RegulationComparisonV2ResponseDTO;
import com.airegtracer.app.dto.RegulationDetailDTO;
import com.airegtracer.app.dto.RegulationListResponseDTO;
import com.airegtracer.app.entity.AffectedProductEntity;
import com.airegtracer.app.entity.RegulationEntity;
import com.airegtracer.app.repository.AffectedProductRepository;
import com.airegtracer.app.repository.RegulationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @className : RegulationService
 * @description : 규제 Service
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 2.1
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        새 Entity 구조 반영 (AffectedProduct, ProductCategory)
 *                              Page 2-1, 2-2 API 재설계
 *   2025-12-08    wjddu        getRegulationList 메서드 추가 (API Layer 분리)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegulationService {

    private final RegulationRepository regulationRepository;
    private final AffectedProductRepository affectedProductRepository;

    /**
     * Page 2-1: 특정 국가의 규제 조회
     *
     * 디폴트: 최신 1개
     * 날짜 범위 지정 시: BETWEEN 조회
     *
     * @param country 국가명
     * @param startDate 시작 날짜 (Optional)
     * @param endDate 종료 날짜 (Optional)
     * @return 규제 리스트
     */
    public List<RegulationDetailDTO> getRegulations(String country, LocalDate startDate, LocalDate endDate) {
        List<RegulationEntity> regulations;

        if (startDate != null && endDate != null) {
            // 날짜 범위 조회
            log.info("Fetching regulations for country={} between {} and {}", country, startDate, endDate);
            regulations = regulationRepository.findByCountryAndDateRange(country, startDate, endDate);
        } else {
            // 디폴트: 최신 1개
            log.info("Fetching latest regulation for country={}", country);
            regulations = regulationRepository.findLatestByCountryName(country, PageRequest.of(0, 1));
        }

        return regulations.stream()
                .map(this::toDetailDTO)
                .toList();
    }

    /**
     * Page 2-2: 특정 국가의 규제 비교 조회 (LATEST vs PREVIOUS)
     *
     * date가 없으면 가장 최근 규제를 LATEST로 사용
     *
     * @param country 국가명
     * @param date 비교할 날짜 (Optional, null이면 최신 규제)
     * @return LATEST vs PREVIOUS 비교 DTO
     */
    public Map<String, RegulationDetailDTO> getRegulationComparison(String country, LocalDate date) {
        RegulationEntity latest;

        if (date == null) {
            // date가 없으면 가장 최근 규제 조회
            log.info("No date specified, fetching latest regulation for country: {}", country);
            List<RegulationEntity> latestList = regulationRepository.findLatestByCountryName(
                    country, PageRequest.of(0, 1)
            );

            if (latestList.isEmpty()) {
                throw new IllegalArgumentException("No regulation found for country: " + country);
            }

            latest = latestList.get(0);
        } else {
            // date가 있으면 해당 날짜의 최신 규제 조회 (created_at 기준 가장 늦은 것)
            log.info("Fetching latest regulation for country: {} on date: {}", country, date);
            List<RegulationEntity> latestList = regulationRepository.findByCountryAndDate(
                    country, date, PageRequest.of(0, 1)
            );

            if (latestList.isEmpty()) {
                throw new IllegalArgumentException(
                        "No regulation found for country: " + country + " on date: " + date
                );
            }

            latest = latestList.get(0);
        }

        // PREVIOUS 조회 (LATEST보다 이전 날짜)
        List<RegulationEntity> previousList = regulationRepository.findPreviousRegulationByCountry(
                country,
                latest.getLastUpdate(),
                PageRequest.of(0, 1)
        );

        RegulationDetailDTO latestDTO = toDetailDTO(latest);
        RegulationDetailDTO previousDTO = previousList.isEmpty()
                ? null
                : toDetailDTO(previousList.get(0));

        return Map.of(
                "latest", latestDTO,
                "previous", previousDTO != null ? previousDTO : RegulationDetailDTO.builder().build()
        );
    }

    /**
     * Page 2-2: 특정 Regulation의 PREVIOUS 버전 조회 (ID 기반 - Deprecated)
     *
     * @deprecated Use getRegulationComparison(String country, LocalDate date) instead
     *
     * @param regulationId Regulation ID
     * @return LATEST vs PREVIOUS 비교 DTO
     */
    @Deprecated
    public Map<String, RegulationDetailDTO> getRegulationComparisonById(Long regulationId) {
        // LATEST 조회
        RegulationEntity latest = regulationRepository.findByIdWithDetails(regulationId)
                .orElseThrow(() -> new IllegalArgumentException("Regulation not found: " + regulationId));

        // PREVIOUS 조회
        List<RegulationEntity> previousList = regulationRepository.findPreviousRegulation(
                latest.getCountry().getId(),
                latest.getLastUpdate(),
                PageRequest.of(0, 1)
        );

        RegulationDetailDTO latestDTO = toDetailDTO(latest);
        RegulationDetailDTO previousDTO = previousList.isEmpty()
                ? null
                : toDetailDTO(previousList.get(0));

        return Map.of(
                "latest", latestDTO,
                "previous", previousDTO != null ? previousDTO : RegulationDetailDTO.builder().build()
        );
    }

    /**
     * RegulationEntity → RegulationDetailDTO 변환
     *
     * @param regulation RegulationEntity
     * @return RegulationDetailDTO
     */
    private RegulationDetailDTO toDetailDTO(RegulationEntity regulation) {
        // AffectedProduct 조회
        List<AffectedProductEntity> affectedProducts =
                affectedProductRepository.findByRegulation(regulation);

        // AffectedProduct → DTO 변환 (percentage 계산 포함)
        List<RegulationDetailDTO.AffectedProductDTO> affectedProductDTOs = affectedProducts.stream()
                .map(this::toAffectedProductDTO)
                .toList();

        return RegulationDetailDTO.builder()
                .id(regulation.getId())
                .date(regulation.getLastUpdate())
                .title(regulation.getTitle())
                .original(regulation.getOriginal())
                .translation(regulation.getTranslation())
                .affectedProducts(affectedProductDTOs)
                .build();
    }

    /**
     * AffectedProductEntity → AffectedProductDTO 변환
     *
     * percentage 계산 포함
     *
     * @param product AffectedProductEntity
     * @return AffectedProductDTO
     */
    private RegulationDetailDTO.AffectedProductDTO toAffectedProductDTO(AffectedProductEntity product) {
        String percentage = calculatePercentage(product.getBeforePrice(), product.getAfterPrice());

        return RegulationDetailDTO.AffectedProductDTO.builder()
                .name(product.getName())
                .beforePrice(product.getBeforePrice())
                .afterPrice(product.getAfterPrice())
                .percentage(percentage)
                .build();
    }

    /**
     * 가격 변동 비율 계산
     *
     * percentage = ((after - before) / before) * 100
     *
     * @param beforePrice 변경 전 가격 (예: "2000KRW")
     * @param afterPrice 변경 후 가격 (예: "5000KRW")
     * @return 퍼센트 문자열 (예: "15%", "N/A")
     */
    private String calculatePercentage(String beforePrice, String afterPrice) {
        try {
            // 숫자 부분만 추출 (간단한 파싱)
            BigDecimal before = extractNumber(beforePrice);
            BigDecimal after = extractNumber(afterPrice);

            if (before.compareTo(BigDecimal.ZERO) == 0) {
                return "N/A";  // 0으로 나누기 방지
            }

            BigDecimal diff = after.subtract(before);
            BigDecimal percentage = diff.divide(before, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));

            return String.format("%.1f%%", percentage);

        } catch (Exception e) {
            log.warn("Failed to calculate percentage: before={}, after={}", beforePrice, afterPrice, e);
            return "N/A";
        }
    }

    /**
     * 가격 문자열에서 숫자 추출
     *
     * "2000KRW" → 2000
     * "15USD" → 15
     *
     * @param priceStr 가격 문자열
     * @return BigDecimal 숫자
     */
    private BigDecimal extractNumber(String priceStr) {
        if (priceStr == null || priceStr.isEmpty()) {
            return BigDecimal.ZERO;
        }

        // 숫자만 추출 (정규식 사용)
        String numberPart = priceStr.replaceAll("[^0-9.]", "");

        return new BigDecimal(numberPart);
    }

    /**
     * 특정 국가의 규제 상세 정보 조회 (단일)
     *
     * Controller 호환용 메서드
     *
     * @param country 국가명
     * @param date 날짜 (null이면 최신 1개)
     * @return RegulationDetailDTO (없으면 null)
     */
    public RegulationDetailDTO getRegulationDetail(String country, LocalDate date) {
        List<RegulationDetailDTO> regulations = getRegulations(country, date, date);
        return regulations.isEmpty() ? null : regulations.get(0);
    }

    /**
     * 특정 국가의 규제 날짜 목록 조회
     *
     * Controller 호환용 메서드
     *
     * @param country 국가명
     * @param productCategory 제품 카테고리
     * @return 날짜 리스트 (YYYY-MM-DD 형식)
     */
    public List<String> getRegulationDates(String country, String productCategory) {
        List<RegulationEntity> regulations = regulationRepository.findByCountryNameAndCategoryName(country, productCategory);
        return regulations.stream()
                .map(r -> r.getLastUpdate().toString())
                .distinct()
                .sorted(Comparator.reverseOrder())
                .toList();
    }

    /**
     * Page 2-1: 규제 리스트 조회 (API Layer 전용)
     *
     * Service Layer와 API Layer 분리
     *
     * @param country 국가명
     * @param startDate 시작 날짜 (Optional)
     * @param endDate 종료 날짜 (Optional)
     * @return RegulationItem DTO 리스트
     */
    public List<RegulationListResponseDTO.RegulationItem> getRegulationList(
            String country,
            LocalDate startDate,
            LocalDate endDate) {

        log.info("Fetching regulations for country: {}, startDate: {}, endDate: {}", country, startDate, endDate);

        List<RegulationEntity> regulations;

        // 날짜 파라미터가 없으면 최신 1개만 조회
        if (startDate == null && endDate == null) {
            log.info("No date range specified, fetching latest regulation only");
            regulations = regulationRepository.findLatestByCountryName(country, PageRequest.of(0, 1));
        } else {
            // 날짜 범위 조회
            log.info("Fetching regulations in date range: {} ~ {}", startDate, endDate);
            regulations = regulationRepository.findByCountryAndDateRange(country, startDate, endDate);
        }

        log.info("Found {} regulations", regulations.size());

        // Entity → DTO 변환
        return regulations.stream()
                .map(this::convertToRegulationListItem)
                .collect(Collectors.toList());
    }

    /**
     * RegulationEntity → RegulationItem DTO 변환 (API Layer용)
     *
     * @param regulation RegulationEntity
     * @return RegulationItem DTO
     */
    private RegulationListResponseDTO.RegulationItem convertToRegulationListItem(RegulationEntity regulation) {
        // AffectedProduct 변환
        List<RegulationListResponseDTO.AffectedProductItem> affectedProducts =
                regulation.getAffectedProducts().stream()
                        .map(this::convertToAffectedProductListItem)
                        .collect(Collectors.toList());

        return RegulationListResponseDTO.RegulationItem.builder()
                .id(regulation.getId())
                .date(regulation.getLastUpdate())
                .title(regulation.getTitle())
                .original(regulation.getOriginal())
                .translation(regulation.getTranslation())
                .affectedProducts(affectedProducts)
                .build();
    }

    /**
     * AffectedProductEntity → AffectedProductItem DTO 변환 (API Layer용)
     *
     * percentage 계산 포함
     *
     * @param product AffectedProductEntity
     * @return AffectedProductItem DTO
     */
    private RegulationListResponseDTO.AffectedProductItem convertToAffectedProductListItem(
            AffectedProductEntity product) {

        // percentage 계산 (기존 로직 재사용)
        String percentage = calculatePercentage(product.getBeforePrice(), product.getAfterPrice());

        return RegulationListResponseDTO.AffectedProductItem.builder()
                .name(product.getName())
                .beforePrice(product.getBeforePrice())
                .afterPrice(product.getAfterPrice())
                .percentage(percentage)
                .build();
    }

    /**
     * Page 2: 규제 비교 V2 (최신 규제 비교)
     *
     * 새로운 Frontend 스펙에 맞춘 비교 API
     *
     * @param country 국가명
     * @param productCategory 제품 카테고리
     * @return 규제 비교 데이터 (previous, recent, affected_product, dates)
     */
    public RegulationComparisonV2ResponseDTO getComparisonV2(String country, String productCategory) {
        log.info("Fetching comparison V2 for country: {}, category: {}", country, productCategory);

        List<RegulationEntity> all = regulationRepository.findByCountryNameAndCategoryName(country, productCategory);
        if (all.isEmpty()) {
            throw new IllegalArgumentException("No regulation found for country: " + country + ", category: " + productCategory);
        }

        // 전체 날짜 목록 추출 (필터링 전) - 드롭다운용
        List<String> allDates = all.stream()
                .map(r -> r.getLastUpdate().toString())
                .distinct()
                .sorted(Comparator.reverseOrder())  // 최신순 정렬
                .collect(Collectors.toList());

        // Page 2-1 Default: 최신 규제 2개만 추출 (최신 1쌍만 비교)
        List<RegulationEntity> dailyLatest = pickDailyLatest(all, null, null);
        if (dailyLatest.isEmpty()) {
            throw new IllegalArgumentException("No regulation found for country: " + country + ", category: " + productCategory);
        }

        // 최신 2개만 가져와서 1쌍만 생성 (Page 2-1은 최신 규제 1쌍만 표시)
        List<RegulationEntity> latestTwo = dailyLatest.stream()
                .limit(2)
                .collect(Collectors.toList());

        // 비교 쌍 리스트 생성 (최대 1개 쌍)
        List<RegulationComparisonV2ResponseDTO.ComparisonPair> pairs = buildComparisonPairs(latestTwo);

        // 최신 규제 기준으로 영향 받는 제품 조회
        RegulationEntity latestReg = dailyLatest.get(0);
        List<AffectedProductEntity> affectedProducts = affectedProductRepository.findByRegulation(latestReg);
        List<RegulationComparisonV2ResponseDTO.AffectedProductItem> affectedProductItems = affectedProducts.stream()
                .map(this::toAffectedProductItemV2)
                .toList();

        return RegulationComparisonV2ResponseDTO.builder()
                .country(country)
                .previous(null)  // deprecated - comparisons 사용
                .recent(null)    // deprecated - comparisons 사용
                .comparisons(pairs)
                .affectedProduct(affectedProductItems)
                .dates(allDates)  // 전체 날짜 목록 반환 (필터링되지 않음)
                .build();
    }

    /**
     * Page 2: 특정 날짜부터 현재까지의 규제 비교 쌍 리스트 조회
     *
     * 선택한 날짜부터 최신 날짜까지의 모든 연속 쌍을 반환합니다.
     *
     * 예시:
     * - 날짜 목록: [2025-12-10, 2025-12-11, 2025-12-12, 2025-12-13]
     * - 선택한 날짜: 2025-12-11
     * - 반환 쌍:
     *   - 쌍1: previous=2025-12-11, recent=2025-12-12
     *   - 쌍2: previous=2025-12-12, recent=2025-12-13
     *
     * @param country 국가명
     * @param date 조회 시작 날짜
     * @param productCategory 제품 카테고리
     * @return 규제 비교 데이터 (date부터 현재까지의 모든 연속 쌍)
     */
    public RegulationComparisonV2ResponseDTO getComparisonV2WithDate(String country, LocalDate date, String productCategory) {
        log.info("Fetching comparison V2 for country: {}, date: {}, category: {}", country, date, productCategory);

        List<RegulationEntity> allRegulations = regulationRepository.findByCountryNameAndCategoryName(country, productCategory);
        if (allRegulations.isEmpty()) {
            throw new IllegalArgumentException(
                    "No regulation found for country: " + country + ", category: " + productCategory
            );
        }

        // 전체 날짜 목록 추출 (필터링 전) - 드롭다운용
        List<String> allDates = allRegulations.stream()
                .map(r -> r.getLastUpdate().toString())
                .distinct()
                .sorted(Comparator.reverseOrder())  // 최신순 정렬
                .collect(Collectors.toList());

        LocalDate maxDate = allRegulations.stream()
                .map(RegulationEntity::getLastUpdate)
                .max(Comparator.naturalOrder())
                .orElse(date);

        // 선택한 날짜를 recent로 포함하려면 previous용 데이터(date - 1일)도 필요
        // 예: 15일 선택 → 14일부터 가져와야 15일(recent) vs 14일(previous) 쌍 생성 가능
        List<RegulationEntity> dailyLatest = pickDailyLatest(allRegulations, date.minusDays(1), maxDate);
        if (dailyLatest.isEmpty()) {
            throw new IllegalArgumentException(
                    "No regulation found for country: " + country + " from date: " + date
            );
        }

        // 비교 쌍 리스트 생성
        List<RegulationComparisonV2ResponseDTO.ComparisonPair> comparisons = buildComparisonPairs(dailyLatest);

        // 최신 규제 기준으로 영향 받는 제품 조회
        RegulationEntity latestRegulation = dailyLatest.get(0);
        List<AffectedProductEntity> affectedProducts = affectedProductRepository.findByRegulation(latestRegulation);
        List<RegulationComparisonV2ResponseDTO.AffectedProductItem> affectedProductItems = affectedProducts.stream()
                .map(this::toAffectedProductItemV2)
                .collect(Collectors.toList());

        return RegulationComparisonV2ResponseDTO.builder()
                .country(country)
                .previous(null)  // deprecated - comparisons 사용
                .recent(null)    // deprecated - comparisons 사용
                .comparisons(comparisons)
                .affectedProduct(affectedProductItems)
                .dates(allDates)  // 전체 날짜 목록 반환 (필터링되지 않음)
                .build();
    }

    /**
     * RegulationEntity → RegulationSummaryV2 변환
     *
     * @param regulation RegulationEntity
     * @return RegulationSummaryV2
     */

    private List<RegulationEntity> pickDailyLatest(List<RegulationEntity> regulations, LocalDate fromDate, LocalDate toDate) {
        return regulations.stream()
                .filter(r -> fromDate == null || !r.getLastUpdate().isBefore(fromDate))
                .filter(r -> toDate == null || !r.getLastUpdate().isAfter(toDate))
                .sorted(Comparator.comparing(RegulationEntity::getLastUpdate).reversed())
                .collect(Collectors.toMap(
                        RegulationEntity::getLastUpdate,
                        r -> r,
                        (existing, replacement) -> existing,
                        LinkedHashMap::new
                ))
                .values()
                .stream()
                .toList();
    }

    private List<RegulationComparisonV2ResponseDTO.ComparisonPair> buildComparisonPairs(List<RegulationEntity> dailyLatest) {
        List<RegulationComparisonV2ResponseDTO.ComparisonPair> pairs = new java.util.ArrayList<>();
        for (int i = 0; i < dailyLatest.size() - 1; i++) {
            RegulationEntity recent = dailyLatest.get(i);
            RegulationEntity previous = dailyLatest.get(i + 1);
            pairs.add(RegulationComparisonV2ResponseDTO.ComparisonPair.builder()
                    .previous(toRegulationSummaryV2(previous))
                    .recent(toRegulationSummaryV2(recent))
                    .build());
        }
        return pairs;
    }

    private RegulationComparisonV2ResponseDTO.RegulationSummary toRegulationSummaryV2(RegulationEntity regulation) {
        return RegulationComparisonV2ResponseDTO.RegulationSummary.builder()
                .title(regulation.getTitle())
                .date(regulation.getLastUpdate())
                .original(regulation.getOriginal())
                .translation(regulation.getTranslation())
                .build();
    }

    /**
     * AffectedProductEntity → AffectedProductItemV2 변환
     *
     * @param product AffectedProductEntity
     * @return AffectedProductItemV2
     */
    private RegulationComparisonV2ResponseDTO.AffectedProductItem toAffectedProductItemV2(AffectedProductEntity product) {
        String percentage = calculatePercentage(product.getBeforePrice(), product.getAfterPrice());

        return RegulationComparisonV2ResponseDTO.AffectedProductItem.builder()
                .name(product.getName())
                .beforePrice(product.getBeforePrice())
                .afterPrice(product.getAfterPrice())
                .percentage(percentage)
                .build();
    }
}
