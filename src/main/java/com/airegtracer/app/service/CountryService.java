package com.airegtracer.app.service;

import com.airegtracer.app.config.FastApiClient;
import com.airegtracer.app.dto.CountryDTO;
import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.MonitoringCountryCategoryEntity;
import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.entity.AllowedCountryEntity;
import com.airegtracer.app.entity.AllowedCategoryEntity;
import com.airegtracer.app.repository.CountryRepository;
import com.airegtracer.app.repository.MonitoringCountryCategoryRepository;
import com.airegtracer.app.repository.ProductCategoryRepository;
import com.airegtracer.app.repository.AllowedCountryRepository;
import com.airegtracer.app.repository.AllowedCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @className : CountryService
 * @description : 국가 Service
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        CountryEntity 필드 변경 반영 (name → country, age 제거)
 *   2025-12-10    wjddu        FastAPI 연동 추가 (MongoDB 동기화)
 *   2025-12-12    wjddu        create() 메서드에서 MonitoringCountryCategoryEntity 자동 생성 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CountryService {

    // RDB 저장용 Repository
    private final CountryRepository countryRepo;
    private final ProductCategoryRepository categoryRepo;
    private final MonitoringCountryCategoryRepository monitoringCCRepo;
    private final AllowedCountryRepository allowedCountryRepo;
    private final AllowedCategoryRepository allowedCategoryRepo;

    // FastAPI 통신용 클라이언트 (MongoDB 동기화)
    private final FastApiClient fastApiClient;

    /**
     * 온보딩 Step에서 사용하는 국가 + 카테고리 저장/업데이트 메서드
     *
     * 동작 흐름:
     * 1. 프론트에서 받은 국가 목록을 순회
     * 2. completed가 true인 항목만 처리
     * 3. CountryEntity: (country + code) 기준 upsert (있으면 재사용, 없으면 생성)
     * 4. ProductCategoryEntity: 이름 기준 upsert
     * 5. MonitoringCountryCategoryEntity: (country_id, category_id) 조합 없으면 생성
     * 6. FastAPI로 데이터 전송하여 MongoDB에도 동기화
     *
     * @param list 온보딩에서 받은 국가 데이터 목록
     */
    @Transactional
    public void onboardingUpsert(List<CountryDTO.Create> list) {

        for (CountryDTO.Create dto : list) {

            // completed가 false면 처리하지 않음
            if (Boolean.FALSE.equals(dto.completed())) {
                continue;
            }

            // 국가 저장 또는 기존 데이터 재사용 (Upsert)
            CountryEntity country = countryRepo
                    .findByCountryAndCode(dto.country(), dto.code())
                    .orElseGet(() ->
                            countryRepo.save(
                                    CountryEntity.create(dto.country(), dto.code())
                            )
                    );
            // allowlist 자동 반영
            if (!allowedCountryRepo.existsByCountryName(country.getCountry())) {
                allowedCountryRepo.save(AllowedCountryEntity.create(country.getCountry()));
            }

            // 카테고리가 없으면 다음 국가로
            if (dto.categories() == null) {
                continue;
            }

            // 각 카테고리 처리
            for (String rawCat : dto.categories()) {
                if (rawCat == null) continue;
                String catName = rawCat.trim();
                if (catName.isEmpty()) continue;

                // 제품 카테고리 저장 또는 재사용 (Upsert)
                ProductCategoryEntity category = categoryRepo
                        .findByProductCategory(catName)
                        .orElseGet(() ->
                                categoryRepo.save(
                                        ProductCategoryEntity.create(catName)
                                )
                        );
                if (!allowedCategoryRepo.existsByCategoryName(category.getProductCategory())) {
                    allowedCategoryRepo.save(AllowedCategoryEntity.create(category.getProductCategory()));
                }

                // 국가-카테고리 매핑 저장 (중간 테이블)
                monitoringCCRepo
                        .findByCountry_IdAndCategory_Id(country.getId(), category.getId())
                        .orElseGet(() ->
                                monitoringCCRepo.save(
                                        MonitoringCountryCategoryEntity.builder()
                                                .country(country)
                                                .category(category)
                                                .build()
                                )
                        );

                // FastAPI로 전송하여 MongoDB에 동일 데이터 저장
                // RDB 저장 성공 후 MongoDB 동기화
                fastApiClient.syncSetting(country.getCountry(), catName);
            }
        }
    }

    /**
     * 국가 단건 생성 (프론트에서 Create 하나만 보내는 경우)
     *
     * 동작:
     * 1. 중복 체크 (국가명, 국가 코드)
     * 2. RDB에 국가 저장
     * 3. 카테고리 저장
     * 4. FastAPI로 MongoDB 동기화
     *
     * @param dto 생성할 국가 정보
     * @return 생성된 국가 정보
     * @throws IllegalArgumentException 중복된 국가명/코드 존재 시
     */
    @Transactional
    public CountryDTO.Response create(CountryDTO.Create dto) {

        // 중복 체크
        if (countryRepo.existsByCountry(dto.country())) {
            throw new IllegalArgumentException("이미 존재하는 국가명입니다: " + dto.country());
        }

        if (countryRepo.existsByCode(dto.code())) {
            throw new IllegalArgumentException("이미 존재하는 국가 코드입니다: " + dto.code());
        }

        // RDB에 국가 저장
        CountryEntity saved = countryRepo.save(
                CountryEntity.create(dto.country(), dto.code())
        );
        if (!allowedCountryRepo.existsByCountryName(saved.getCountry())) {
            allowedCountryRepo.save(AllowedCountryEntity.create(saved.getCountry()));
        }

        // 카테고리 저장 + 모니터링 매핑 생성 + FastAPI 동기화
        if (dto.categories() != null) {
            dto.categories().forEach(cat -> {
                // 카테고리 Upsert
                ProductCategoryEntity category = categoryRepo
                        .findByProductCategory(cat)
                        .orElseGet(() ->
                                categoryRepo.save(ProductCategoryEntity.create(cat))
                        );
                if (!allowedCategoryRepo.existsByCategoryName(category.getProductCategory())) {
                    allowedCategoryRepo.save(AllowedCategoryEntity.create(category.getProductCategory()));
                }

                // 국가-카테고리 매핑 생성 (Dashboard Whitelist 추가)
                monitoringCCRepo
                        .findByCountry_IdAndCategory_Id(saved.getId(), category.getId())
                        .orElseGet(() ->
                                monitoringCCRepo.save(
                                        MonitoringCountryCategoryEntity.builder()
                                                .country(saved)
                                                .category(category)
                                                .build()
                                )
                        );

                // FastAPI로 MongoDB 동기화
                fastApiClient.syncSetting(saved.getCountry(), cat);
            });
        }

        return toDto(saved);
    }

    /**
     * 여러 국가 + 카테고리 일괄 등록
     * (프론트에서 국가 목록 전체를 한 번에 보내는 Step UI 용)
     *
     * @param list 등록할 국가 목록
     */
    @Transactional
    public void bulkCreate(List<CountryDTO.Create> list) {
        // onboardingUpsert 재사용
        onboardingUpsert(list);
    }

    /**
     * 전체 국가 조회
     *
     * @return 모든 국가 정보 목록
     */
    @Transactional(readOnly = true)
    public List<CountryDTO.Response> list() {
        return countryRepo.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * 국가명으로 단건 조회
     *
     * @param country 조회할 국가명
     * @return 국가 정보
     * @throws IllegalArgumentException 국가를 찾을 수 없는 경우
     */
    @Transactional(readOnly = true)
    public CountryDTO.Response findByCountry(String country) {
        CountryEntity entity = countryRepo.findByCountry(country)
                .orElseThrow(() -> new IllegalArgumentException("국가를 찾을 수 없습니다: " + country));
        return toDto(entity);
    }

    /**
     * 국가 정보 업데이트
     *
     * 주의: 국가명이 변경되는 경우 MongoDB 재동기화 필요할 수 있음
     *
     * @param id 업데이트할 국가 ID
     * @param newCountry 새로운 국가명
     * @param newCode 새로운 국가 코드
     * @return 업데이트된 국가 정보
     * @throws IllegalArgumentException 국가 ID를 찾을 수 없는 경우
     */
    @Transactional
    public CountryDTO.Response update(Long id, String newCountry, String newCode) {
        CountryEntity entity = countryRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("국가 ID를 찾을 수 없습니다: " + id));

        // 기존 국가명 저장 (향후 FastAPI 업데이트용)
        String oldCountry = entity.getCountry();

        // 국가 정보 업데이트
        entity.updateCountry(newCountry);
        entity.updateCode(newCode);

        // TODO: 국가명이 변경된 경우 MongoDB 재동기화 로직 추가 고려
        // 현재는 RDB만 업데이트, 필요시 FastAPI에 업데이트 요청 추가

        return toDto(entity);
    }

    /**
     * 국가 삭제
     *
     * 삭제 전 검증:
     * 1. 연관된 제품이 있으면 삭제 불가
     * 2. 연관된 규제가 있으면 삭제 불가
     *
     * 삭제 시:
     * 1. FastAPI에서 관련 데이터 삭제 (MongoDB)
     * 2. RDB에서 국가 삭제
     *
     * @param id 삭제할 국가 ID
     * @throws IllegalArgumentException 국가 ID를 찾을 수 없는 경우
     * @throws IllegalStateException 연관된 데이터가 있어 삭제 불가능한 경우
     */
    @Transactional
    public void delete(Long id) {
        CountryEntity entity = countryRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("국가 ID를 찾을 수 없습니다: " + id));

        // 연관된 제품이 있으면 삭제 불가
        if (!entity.getAffectedProducts().isEmpty()) {
            throw new IllegalStateException("연관된 제품이 있어 삭제 불가");
        }

        // 연관된 규제가 있으면 삭제 불가
        if (!entity.getRegulations().isEmpty()) {
            throw new IllegalStateException("연관된 규제가 있어 삭제 불가");
        }

        // FastAPI(MongoDB)에서도 관련 데이터 삭제
        List<MonitoringCountryCategoryEntity> ccList =
                monitoringCCRepo.findByCountry_Id(id);

        ccList.forEach(cc -> {
            // 각 모니터링 소스에 대해 FastAPI 삭제 요청
            cc.getSources().forEach(source ->
                    fastApiClient.deleteSetting(source.getId())
            );
        });

        // RDB에서 국가 삭제
        countryRepo.delete(entity);
    }

    /**
     * Entity를 DTO로 변환
     *
     * @param e CountryEntity
     * @return CountryDTO.Response
     */
    private CountryDTO.Response toDto(CountryEntity e) {
        return new CountryDTO.Response(
                e.getId(),
                e.getCountry(),
                e.getCode(),
                e.getCreatedAt()
        );
    }

    /**
     * ID로 국가 조회
     *
     * @param id 조회할 국가 ID
     * @return 국가 정보
     * @throws IllegalArgumentException 국가 ID를 찾을 수 없는 경우
     */
    @Transactional(readOnly = true)
    public CountryDTO.Response findById(Long id) {
        CountryEntity entity = countryRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("국가 ID를 찾을 수 없습니다: " + id));

        return toDto(entity);
    }
}
