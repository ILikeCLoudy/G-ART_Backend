package com.airegtracer.app.service;

import com.airegtracer.app.dto.WhitelistDTO;
import com.airegtracer.app.entity.AllowedCategoryEntity;
import com.airegtracer.app.entity.AllowedCountryEntity;
import com.airegtracer.app.repository.AllowedCategoryRepository;
import com.airegtracer.app.repository.AllowedCountryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @className : WhitelistService
 * @description : 화이트리스트 관리 Service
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
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WhitelistService {

    private final AllowedCountryRepository allowedCountryRepository;
    private final AllowedCategoryRepository allowedCategoryRepository;

    // ==================== Country Whitelist ====================

    /**
     * 허용 국가 추가
     *
     * @param request 국가명
     * @return 생성된 ID
     */
    @Transactional
    public Long addAllowedCountry(WhitelistDTO.AddCountryRequest request) {
        String countryName = request.countryName();

        // 중복 체크
        if (allowedCountryRepository.existsByCountryName(countryName)) {
            log.warn("Country '{}' already exists in whitelist", countryName);
            throw new IllegalArgumentException("Country already exists in whitelist: " + countryName);
        }

        AllowedCountryEntity entity = AllowedCountryEntity.create(countryName);
        AllowedCountryEntity saved = allowedCountryRepository.save(entity);

        log.info("✅ Added country to whitelist: id={}, country={}", saved.getId(), countryName);

        return saved.getId();
    }

    /**
     * 허용 국가 목록 조회
     *
     * @return 국가 목록
     */
    public List<WhitelistDTO.CountryResponse> getAllowedCountries() {
        return allowedCountryRepository.findAll().stream()
                .map(WhitelistDTO.CountryResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 허용 국가 삭제
     *
     * @param id 삭제할 ID
     */
    @Transactional
    public void removeAllowedCountry(Long id) {
        AllowedCountryEntity entity = allowedCountryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Country not found in whitelist: id=" + id));

        allowedCountryRepository.delete(entity);

        log.info("✅ Removed country from whitelist: id={}, country={}", id, entity.getCountryName());
    }

    // ==================== Category Whitelist ====================

    /**
     * 허용 카테고리 추가
     *
     * @param request 카테고리명
     * @return 생성된 ID
     */
    @Transactional
    public Long addAllowedCategory(WhitelistDTO.AddCategoryRequest request) {
        String categoryName = request.categoryName();

        // 중복 체크
        if (allowedCategoryRepository.existsByCategoryName(categoryName)) {
            log.warn("Category '{}' already exists in whitelist", categoryName);
            throw new IllegalArgumentException("Category already exists in whitelist: " + categoryName);
        }

        AllowedCategoryEntity entity = AllowedCategoryEntity.create(categoryName);
        AllowedCategoryEntity saved = allowedCategoryRepository.save(entity);

        log.info("✅ Added category to whitelist: id={}, category={}", saved.getId(), categoryName);

        return saved.getId();
    }

    /**
     * 허용 카테고리 목록 조회
     *
     * @return 카테고리 목록
     */
    public List<WhitelistDTO.CategoryResponse> getAllowedCategories() {
        return allowedCategoryRepository.findAll().stream()
                .map(WhitelistDTO.CategoryResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 허용 카테고리 삭제
     *
     * @param id 삭제할 ID
     */
    @Transactional
    public void removeAllowedCategory(Long id) {
        AllowedCategoryEntity entity = allowedCategoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found in whitelist: id=" + id));

        allowedCategoryRepository.delete(entity);

        log.info("✅ Removed category from whitelist: id={}, category={}", id, entity.getCategoryName());
    }
}
