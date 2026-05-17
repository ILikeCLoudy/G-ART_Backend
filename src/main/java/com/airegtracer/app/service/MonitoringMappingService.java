package com.airegtracer.app.service;

import com.airegtracer.app.dto.CountryCategoryMappingDTO;
import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.MonitoringCountryCategoryEntity;
import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.repository.CountryRepository;
import com.airegtracer.app.repository.MonitoringCountryCategoryRepository;
import com.airegtracer.app.repository.ProductCategoryRepository;
import com.airegtracer.app.config.FastApiClient;
import com.airegtracer.app.dto.FastApiSettingDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @className : MonitoringMappingService
 * @description : 모니터링 매핑 관리 Service
 *
 * @author wjddu
 * @Date 2025-12-12
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-12    wjddu        최초생성
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MonitoringMappingService {

    private final MonitoringCountryCategoryRepository mappingRepository;
    private final CountryRepository countryRepository;
    private final ProductCategoryRepository categoryRepository;
    private final FastApiClient fastApiClient;

    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 모든 모니터링 매핑 조회 (활성/비활성 포함)
     *
     * @return 전체 매핑 목록
     */
    public List<CountryCategoryMappingDTO> getAllMappings() {
        log.info("Fetching all monitoring mappings");

        List<MonitoringCountryCategoryEntity> mappings = mappingRepository.findAllWithCountryAndCategory();

        return mappings.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * 활성 모니터링 매핑만 조회
     *
     * @return 활성 매핑 목록
     */
    public List<CountryCategoryMappingDTO> getActiveMappings() {
        log.info("Fetching active monitoring mappings");

        List<MonitoringCountryCategoryEntity> mappings = mappingRepository.findAllActiveWithCountryAndCategory();

        return mappings.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * 새 모니터링 매핑 생성
     *
     * @param countryName 국가명
     * @param categoryName 카테고리명
     * @return 생성된 매핑 DTO
     */
    @Transactional
    public CountryCategoryMappingDTO createMapping(String countryName, String categoryName) {
        log.info("Creating monitoring mapping: country={}, category={}", countryName, categoryName);

        // 1. Country 조회
        CountryEntity country = countryRepository.findByCountry(countryName)
                .orElseThrow(() -> new IllegalArgumentException("Country not found: " + countryName));

        // 2. Category 조회
        ProductCategoryEntity category = categoryRepository.findByProductCategory(categoryName)
                .orElseThrow(() -> new IllegalArgumentException("Category not found: " + categoryName));

        // 3. 중복 확인
        if (mappingRepository.existsByCountryAndCategory(country, category)) {
            throw new IllegalStateException("Mapping already exists: " + countryName + " × " + categoryName);
        }

        // 4. 매핑 생성
        MonitoringCountryCategoryEntity mapping = MonitoringCountryCategoryEntity.create(country, category);
        MonitoringCountryCategoryEntity saved = mappingRepository.save(mapping);

        log.info("Monitoring mapping created: id={}", saved.getId());

        return toDTO(saved);
    }

    /**
     * 모니터링 매핑 활성화/비활성화 토글
     *
     * @param id 매핑 ID
     * @return 업데이트된 매핑 DTO
     */
    @Transactional
    public CountryCategoryMappingDTO toggleMapping(Long id) {
        log.info("Toggling monitoring mapping: id={}", id);

        MonitoringCountryCategoryEntity mapping = mappingRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Mapping not found: " + id));

        mapping.toggleActive();

        // FastAPI setting is_active ???
        boolean active = Boolean.TRUE.equals(mapping.getIsActive());
        String countryName = mapping.getCountry().getCountry();
        String categoryName = mapping.getCategory().getProductCategory();
        fastApiClient.listSettingsAsDto().stream()
                .filter(s -> countryName.equalsIgnoreCase(s.getCountry()) &&
                             categoryName.equalsIgnoreCase(s.getProduct_category()))
                .forEach(s -> fastApiClient.updateSettingExternal(
                        s.getSetting_id(),
                        countryName,
                        categoryName,
                        active
                ));

        log.info("Monitoring mapping toggled: id={}, newState={}", id, mapping.getIsActive());

        return toDTO(mapping);
    }

    /**
     * 모니터링 매핑 삭제 (국가×카테고리 조합)
     *
     * 삭제 범위:
     * 1. FastAPI MongoDB: 해당 Setting 삭제
     * 2. Spring Boot RDB: MonitoringCountryCategory 삭제 (Cascade로 Source도 삭제)
     *
     * @param countryName 국가명 (예: Taiwan)
     * @param categoryName 카테고리명 (예: tobacco)
     */
    @Transactional
    public void deleteMapping(String countryName, String categoryName) {
        log.info("Deleting monitoring mapping: country={}, category={}", countryName, categoryName);

        // 국가 조회
        CountryEntity country = countryRepository.findByCountry(countryName)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 국가: " + countryName));

        // 카테고리 조회
        ProductCategoryEntity category = categoryRepository.findByProductCategory(categoryName)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 카테고리: " + categoryName));

        // 모니터링 매핑 조회
        MonitoringCountryCategoryEntity mapping = mappingRepository
                .findByCountryAndCategory(country, category)
                .orElseThrow(() -> new IllegalArgumentException(
                    String.format("존재하지 않는 매핑: %s × %s", countryName, categoryName)
                ));

        log.info("Found monitoring mapping: id={}, sources={}",
            mapping.getId(), mapping.getSources().size());

        // 1) FastAPI에서 해당 Setting 삭제
        log.info("Deleting FastAPI setting: {}×{}", countryName, categoryName);
        fastApiClient.deleteSettingByCountryAndCategory(countryName, categoryName);

        // 2) RDB에서 모니터링 매핑 삭제 (Cascade로 Source도 함께 삭제됨)
        mappingRepository.delete(mapping);
        log.info("Deleted monitoring mapping from RDB: {}×{}", countryName, categoryName);
        log.info("Monitoring mapping deletion completed: {}×{}", countryName, categoryName);
    }

    /**
     * Entity → DTO 변환
     *
     * @param entity 매핑 엔티티
     * @return 매핑 DTO
     */
    private CountryCategoryMappingDTO toDTO(MonitoringCountryCategoryEntity entity) {
        return CountryCategoryMappingDTO.builder()
                .id(entity.getId())
                .country(entity.getCountry().getCountry())
                .productCategory(entity.getCategory().getProductCategory())
                .isActive(entity.getIsActive())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().format(DATETIME_FORMATTER) : null)
                .updatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().format(DATETIME_FORMATTER) : null)
                .build();
    }
}
