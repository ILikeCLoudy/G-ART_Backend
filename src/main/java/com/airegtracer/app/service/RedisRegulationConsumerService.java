package com.airegtracer.app.service;

import com.airegtracer.app.entity.AffectedProductEntity;
import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.entity.RegulationEntity;
import com.airegtracer.app.repository.AffectedProductRepository;
import com.airegtracer.app.repository.AllowedCategoryRepository;
import com.airegtracer.app.repository.AllowedCountryRepository;
import com.airegtracer.app.repository.CountryRepository;
import com.airegtracer.app.repository.ProductCategoryRepository;
import com.airegtracer.app.repository.RegulationRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;
import java.util.List;

/**
 * @className : RedisRegulationConsumerService
 * @description : Redis에서 규제 데이터를 소비하여 DB에 저장하는 Service
 *
 *                Redis 데이터 구조:
 *                {
 *                  "country": "Australia",
 *                  "product_category": "tobacco",
 *                  "modified": true,
 *                  "original": "...",
 *                  "translation": "...",
 *                  "title": "...",
 *                  "affected_product": [
 *                    {
 *                      "name": "ESSE prime",
 *                      "before_price": "2000KRW",
 *                      "after_price": "5000KRW"
 *                    }
 *                  ]
 *                }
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
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisRegulationConsumerService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    private final CountryRepository countryRepository;
    private final ProductCategoryRepository categoryRepository;
    private final RegulationRepository regulationRepository;
    private final AffectedProductRepository affectedProductRepository;
    private final AllowedCountryRepository allowedCountryRepository;
    private final AllowedCategoryRepository allowedCategoryRepository;

    /**
     * Redis에서 특정 키의 규제 데이터를 소비하여 DB에 저장
     *
     * modified=1인 데이터만 저장
     * modified=0인 데이터는 Redis에서 삭제만 함
     *
     * @param key Redis 키 (예: "monitoring:Australia:tobacco")
     * @return 처리 성공 여부
     */
    @Transactional
    public boolean consumeAndSave(String key) {
        try {
            // 1. Redis에서 데이터 가져오기
            Object messageObj = redisTemplate.opsForValue().get(key);

            if (messageObj == null) {
                log.debug("No message found for key: {}", key);
                return false;
            }

            log.info("Processing Redis key: {}", key);

            // 2. Redis 값 역직렬화 (String 또는 List 모두 허용)
            List<Map<String, Object>> dataList;
            if (messageObj instanceof String jsonString) {
                dataList = objectMapper.readValue(
                        jsonString,
                        new TypeReference<List<Map<String, Object>>>() {}
                );
            } else if (messageObj instanceof Map) {
                // 단일 Map 형태로 저장된 경우 리스트로 감싸서 처리
                @SuppressWarnings("unchecked")
                Map<String, Object> single = (Map<String, Object>) messageObj;
                dataList = List.of(single);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> casted = (List<Map<String, Object>>) messageObj;
                dataList = casted;
            }

            if (dataList == null || dataList.isEmpty()) {
                log.warn("Empty data list for key: {}", key);
                redisTemplate.delete(key);
                return false;
            }

            log.info("Found {} regulations in key: {}", dataList.size(), key);

            int savedCount = 0;
            int skippedCount = 0;

            // 3. 각 규제 데이터 처리
            for (Map<String, Object> data : dataList) {
                // modified 플래그 확인
                Boolean modified = (Boolean) data.get("modified");

                if (modified == null || !modified) {
                    log.info("Skipping non-modified regulation: country={}", data.get("country"));
                    skippedCount++;
                    continue;
                }

                // 데이터 추출
                String countryName = (String) data.get("country");
                String categoryName = (String) data.get("product_category");
                String title = (String) data.get("title");
                String original = (String) data.get("original");
                String translation = (String) data.get("translation");

                @SuppressWarnings("unchecked")
                List<Map<String, String>> affectedProductsData =
                        (List<Map<String, String>>) data.get("affected_product");

                // ===== STEP 1: 화이트리스트 검증 (Hard Validation) =====
                if (!isAllowedCountry(countryName)) {
                    log.error("❌ VALIDATION FAILED: Country '{}' is NOT in whitelist. Skipping regulation.", countryName);
                    skippedCount++;
                    continue;
                }

                if (!isAllowedCategory(categoryName)) {
                    log.error("❌ VALIDATION FAILED: Category '{}' is NOT in whitelist. Skipping regulation.", categoryName);
                    skippedCount++;
                    continue;
                }

                log.info("✅ Validation passed: country={}, category={}", countryName, categoryName);

                // ===== STEP 2: Country 조회 또는 생성 =====
                CountryEntity country = findOrCreateCountry(countryName);

                // ===== STEP 3: ProductCategory 조회 또는 생성 =====
                ProductCategoryEntity category = findOrCreateCategory(categoryName);

                // Regulation 저장
                RegulationEntity regulation = RegulationEntity.create(
                        country,
                        category,
                        title,
                        original,
                        translation,
                        LocalDate.now()
                );

                RegulationEntity savedRegulation = regulationRepository.save(regulation);
                log.info("Saved regulation: id={}, country={}, category={}",
                        savedRegulation.getId(), countryName, categoryName);

                // AffectedProduct 저장
                if (affectedProductsData != null && !affectedProductsData.isEmpty()) {
                    for (Map<String, String> productData : affectedProductsData) {
                        String name = productData.get("name");
                        String beforePrice = productData.get("before_price");
                        String afterPrice = productData.get("after_price");

                        AffectedProductEntity affectedProduct = AffectedProductEntity.create(
                                savedRegulation,
                                country,
                                name,
                                beforePrice,
                                afterPrice
                        );

                        affectedProductRepository.save(affectedProduct);
                    }

                    log.info("Saved {} affected products for regulation_id={}",
                            affectedProductsData.size(), savedRegulation.getId());
                }

                savedCount++;
            }

            log.info("Processing summary for key {}: saved={}, skipped={}", key, savedCount, skippedCount);

            // Redis에서 삭제 (처리 완료)
            redisTemplate.delete(key);
            log.info("Deleted Redis key after processing: {}", key);

            return savedCount > 0;

        } catch (Exception e) {
            log.error("Failed to consume message from key: {}", key, e);
            return false;
        }
    }

    /**
     * Country 조회 또는 생성
     *
     * @param countryName 국가명
     * @return CountryEntity
     */
    private CountryEntity findOrCreateCountry(String countryName) {
        return countryRepository.findByCountry(countryName)
                .orElseGet(() -> {
                    log.info("Creating new country: {}", countryName);
                    String code = extractCountryCode(countryName);  // 국가 코드 추출 로직
                    CountryEntity newCountry = CountryEntity.create(countryName, code);
                    return countryRepository.save(newCountry);
                });
    }

    /**
     * ProductCategory 조회 또는 생성
     *
     * @param categoryName 카테고리명
     * @return ProductCategoryEntity
     */
    private ProductCategoryEntity findOrCreateCategory(String categoryName) {
        return categoryRepository.findByProductCategory(categoryName)
                .orElseGet(() -> {
                    log.info("Creating new product category: {}", categoryName);
                    ProductCategoryEntity newCategory = ProductCategoryEntity.create(categoryName);
                    return categoryRepository.save(newCategory);
                });
    }

    /**
     * 화이트리스트 검증: 허용된 국가인지 확인
     *
     * AllowedCountry 테이블에 존재하는지 확인
     * Hard Validation - 없으면 Redis 데이터 저장 거부
     *
     * @param countryName 국가명
     * @return 허용 여부
     */
    private boolean isAllowedCountry(String countryName) {
        boolean allowed = allowedCountryRepository.existsByCountryName(countryName);

        if (!allowed) {
            log.warn("⚠️ Country '{}' not found in allowed_country table", countryName);
        }

        return allowed;
    }

    /**
     * 화이트리스트 검증: 허용된 카테고리인지 확인
     *
     * AllowedCategory 테이블에 존재하는지 확인
     * Hard Validation - 없으면 Redis 데이터 저장 거부
     *
     * @param categoryName 카테고리명
     * @return 허용 여부
     */
    private boolean isAllowedCategory(String categoryName) {
        boolean allowed = allowedCategoryRepository.existsByCategoryName(categoryName);

        if (!allowed) {
            log.warn("⚠️ Category '{}' not found in allowed_category table", categoryName);
        }

        return allowed;
    }

    /**
     * 국가명에서 국가 코드 추출
     *
     * 임시 구현 - 향후 국가 코드 매핑 테이블 또는 API 연동 필요
     *
     * @param countryName 국가명
     * @return 국가 코드 (ISO 3166-1 alpha-2)
     */
    private String extractCountryCode(String countryName) {
        return switch (countryName.toLowerCase()) {
            case "australia" -> "AU";
            case "taiwan" -> "TW";
            case "south korea", "korea" -> "KR";
            case "japan" -> "JP";
            case "china" -> "CN";
            case "india" -> "IN";
            case "thailand" -> "TH";
            case "vietnam" -> "VN";
            case "philippines" -> "PH";
            case "malaysia" -> "MY";
            case "singapore" -> "SG";
            case "indonesia" -> "ID";
            case "russia" -> "RU";

            default -> "XX";  // 알 수 없는 국가
        };
    }

    /**
     * Redis의 모든 monitoring:* 키 처리
     *
     * Scheduler에서 호출
     *
     * @return 처리된 키 개수
     */
    @Transactional
    public int consumeAllRegulations() {
        var keys = redisTemplate.keys("monitoring:*:*");

        if (keys == null || keys.isEmpty()) {
            log.debug("No monitoring:* keys found in Redis");
            return 0;
        }

        log.info("Found {} monitoring:* keys in Redis", keys.size());

        int processedCount = 0;
        for (String key : keys) {
            if (consumeAndSave(key)) {
                processedCount++;
            }
        }

        log.info("Processed {} regulation keys from Redis", processedCount);
        return processedCount;
    }
}
