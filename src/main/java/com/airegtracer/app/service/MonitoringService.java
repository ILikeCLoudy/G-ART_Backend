package com.airegtracer.app.service;

import com.airegtracer.app.config.FastApiClient;
import com.airegtracer.app.dto.MonitoringDTO;
import com.airegtracer.app.entity.*;
import com.airegtracer.app.repository.CountryRepository;
import com.airegtracer.app.repository.MonitoringCountryCategoryRepository;
import com.airegtracer.app.repository.MonitoringSourceRepository;
import com.airegtracer.app.repository.ProductCategoryRepository;
import com.airegtracer.app.repository.RegulationRepository;
import com.airegtracer.app.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * @className : MonitoringService
 * @description : 모니터링 설정 관리 서비스 - 국가별, 카테고리별 모니터링 소스 관리
 *
 * @author SKAX
 * @Date 2025-12-09
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-09    SKAX         최초생성
 *   2025-12-10    wjddu        FastAPI 동기화 로직 추가 (MongoDB 연동)
 *   2025-12-11    wjddu        PDF 파일 업로드 기능 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitoringService {

    private final CountryRepository countryRepository;
    private final ProductCategoryRepository productCategoryRepository;
    private final MonitoringCountryCategoryRepository monitoringCcRepository;
    private final MonitoringSourceRepository monitoringSourceRepository;
    private final RegulationRepository regulationRepository;
    private final ProductRepository productRepository;

    // FastAPI 통신용 클라이언트 (MongoDB 동기화)
    private final FastApiClient fastApiClient;

    // 파일 저장 경로 (application.yml에서 설정 가능하도록 수정 권장)
    private static final String UPLOAD_DIR = "uploads/monitoring/pdf";

    /**
     * 모니터링 소스 추가
     *
     * 동작 흐름:
     * 1. 국가 ID 검증
     * 2. 카테고리 ID 검증
     * 3. 국가-카테고리 매핑 조회 또는 생성 (MonitoringCountryCategoryEntity)
     * 4. 모니터링 소스 생성 및 RDB 저장
     * 5. FastAPI로 MongoDB 동기화
     *
     * 소스 타입:
     * - URL: 웹사이트 주소
     * - RSS: RSS 피드
     * - API: 외부 API 엔드포인트
     *
     * @param req 소스 생성 요청 DTO (countryId, categoryId, type, name, value)
     * @return 생성된 소스 ID
     * @throws IllegalArgumentException 국가 또는 카테고리 ID가 존재하지 않는 경우
     */
    @Transactional
    public Long addSource(MonitoringDTO.SourceCreate req) {

        // 1) 국가 존재 여부 확인
        CountryEntity country = countryRepository.findById(req.countryId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 국가 ID: " + req.countryId()));

        // 2) 카테고리 존재 여부 확인
        ProductCategoryEntity category = productCategoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 카테고리 ID: " + req.categoryId()));

        // 3) 국가×카테고리 조합 조회 or 생성
        MonitoringCountryCategoryEntity cc = monitoringCcRepository
                .findByCountry_IdAndCategory_Id(req.countryId(), req.categoryId())
                .orElseGet(() -> {
                    MonitoringCountryCategoryEntity created = MonitoringCountryCategoryEntity.builder()
                            .country(country)
                            .category(category)
                            .build();
                    return monitoringCcRepository.save(created);
                });

        // 4) 모니터링 소스 생성 및 저장
        MonitoringSourceEntity source = MonitoringSourceEntity.builder()
                .monitoringCountryCategory(cc)
                .type(req.type())        // URL, RSS, API 등
                .name(req.name())        // 소스 이름 (예: "FDA Website")
                .value(req.value())      // 실제 주소 또는 값
                .build();

        monitoringSourceRepository.save(source);

        // 5) FastAPI로 MongoDB 동기화
        // 국가명과 카테고리명을 전달하여 MongoDB에 같은 설정 저장
        fastApiClient.createSetting(country.getCountry(), category.getProductCategory());

        return source.getId();
    }

    /**
     * PDF 파일 업로드 및 모니터링 소스 추가
     *
     * 동작 흐름:
     * 1. 국가 ID 검증
     * 2. 카테고리 ID 검증
     * 3. PDF 파일 검증
     * 4. 파일 저장 (로컬 또는 클라우드 스토리지)
     * 5. 국가-카테고리 매핑 조회 또는 생성
     * 6. 모니터링 소스 생성 및 RDB 저장 (type=PDF, value=파일경로)
     * 7. FastAPI로 PDF 파일 전송 및 임베딩 처리
     *
     * @param file PDF 파일
     * @param countryId 국가 ID
     * @param categoryId 카테고리 ID
     * @param type 소스 타입 (PDF)
     * @param name 소스 이름
     * @param value 파일명 (프론트에서 전송)
     * @return 생성된 소스 ID
     * @throws IllegalArgumentException 국가, 카테고리 ID가 존재하지 않거나 파일이 PDF가 아닌 경우
     * @throws RuntimeException 파일 저장 실패 시
     */
    @Transactional
    public Long addPdfSource(MultipartFile file, Long countryId, Long categoryId,
                             String type, String name, String value) {

        // 1) 파일 검증
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("파일이 비어있습니다.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.equals("application/pdf")) {
            throw new IllegalArgumentException("PDF 파일만 업로드 가능합니다.");
        }

        // 2) 국가 존재 여부 확인
        CountryEntity country = countryRepository.findById(countryId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 국가 ID: " + countryId));

        // 3) 카테고리 존재 여부 확인
        ProductCategoryEntity category = productCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 카테고리 ID: " + categoryId));

        // 4) 파일 저장
        String savedFilePath = saveFile(file, country.getCode(), category.getProductCategory());

        // 5) 국가×카테고리 조합 조회 or 생성
        MonitoringCountryCategoryEntity cc = monitoringCcRepository
                .findByCountry_IdAndCategory_Id(countryId, categoryId)
                .orElseGet(() -> {
                    MonitoringCountryCategoryEntity created = MonitoringCountryCategoryEntity.builder()
                            .country(country)
                            .category(category)
                            .build();
                    return monitoringCcRepository.save(created);
                });

        // 6) 모니터링 소스 생성 및 저장
        MonitoringSourceEntity source = MonitoringSourceEntity.builder()
                .monitoringCountryCategory(cc)
                .type(MonitoringSourceType.PDF)
                .name(name)
                .value(savedFilePath)  // 저장된 파일 경로
                .build();

        monitoringSourceRepository.save(source);

        // 7) FastAPI로 PDF 전송 및 임베딩 처리
        try {
            fastApiClient.embedDocument(
                    file,
                    country.getCountry(),
                    category.getProductCategory(),
                    name
            );
            log.info("PDF 파일 FastAPI 전송 성공: {}", name);
        } catch (Exception e) {
            log.error("PDF 파일 FastAPI 전송 실패: {}, error={}", name, e.getMessage());
            // FastAPI 실패해도 RDB 저장은 유지
        }

        return source.getId();
    }

    /**
     * 파일 저장 (로컬 스토리지)
     *
     * 파일명 형식: {국가코드}_{카테고리}_{UUID}_{원본파일명}.pdf
     * 예: US_MedicalDevice_a1b2c3d4_regulation.pdf
     *
     * @param file 업로드된 파일
     * @param countryCode 국가 코드
     * @param categoryName 카테고리명
     * @return 저장된 파일 경로
     * @throws RuntimeException 파일 저장 실패 시
     */
    private String saveFile(MultipartFile file, String countryCode, String categoryName) {
        try {
            // 업로드 디렉토리 생성
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // 고유 파일명 생성
            String originalFilename = file.getOriginalFilename();
            String uniqueFilename = String.format("%s_%s_%s_%s",
                    countryCode,
                    categoryName.replaceAll("\\s+", ""),
                    UUID.randomUUID().toString().substring(0, 8),
                    originalFilename
            );

            // 파일 저장
            Path filePath = uploadPath.resolve(uniqueFilename);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            log.info("파일 저장 성공: {}", filePath);
            return filePath.toString();

        } catch (IOException e) {
            log.error("파일 저장 실패: {}", e.getMessage());
            throw new RuntimeException("파일 저장에 실패했습니다: " + e.getMessage());
        }
    }

    /**
     * 모니터링 소스 삭제
     *
     * 동작:
     * 1. RDB에서 소스 삭제
     * 2. FastAPI에 삭제 요청하여 MongoDB에서도 삭제
     *
     * 주의:
     * - 소스 ID가 존재하지 않아도 예외 발생하지 않음 (deleteById는 존재 여부 무관)
     * - FastAPI 삭제 실패 시 로그만 남기고 RDB 삭제는 진행됨
     *
     * @param sourceId 삭제할 소스 ID
     */
    @Transactional
    public void deleteSource(Long sourceId) {
        // RDB에서 소스 삭제
        monitoringSourceRepository.deleteById(sourceId);

        // FastAPI(MongoDB)에서도 동일 소스 삭제
        fastApiClient.deleteSetting(sourceId);
    }

    /**
     * 특정 국가×카테고리 조합 삭제
     *
     * 삭제 범위:
     * 1. FastAPI MongoDB: 해당 Setting 삭제 (Product는 유지)
     * 2. Spring Boot RDB:
     *    - MonitoringCountryCategory (해당 조합) 삭제
     *    - MonitoringSource (해당 조합의 소스) 전체 삭제 (Cascade)
     *
     * @param countryName 국가명 (예: Taiwan)
     * @param categoryName 카테고리명 (예: tobacco)
     */
    @Transactional
    public void deleteCountryCategoryConfig(String countryName, String categoryName) {
        log.info("Starting country×category deletion: country={}, category={}", countryName, categoryName);

        // 국가 조회
        CountryEntity country = countryRepository.findByCountry(countryName)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 국가: " + countryName));

        // 카테고리 조회
        ProductCategoryEntity category = productCategoryRepository.findByProductCategory(categoryName)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 카테고리: " + categoryName));

        // 모니터링 매핑 조회
        MonitoringCountryCategoryEntity mapping = monitoringCcRepository
                .findByCountryAndCategory(country, category)
                .orElseThrow(() -> new IllegalArgumentException(
                    String.format("존재하지 않는 조합: %s × %s", countryName, categoryName)
                ));

        log.info("Found monitoring mapping: id={}, sources={}",
            mapping.getId(), mapping.getSources().size());

        // 1) FastAPI에서 해당 Setting 삭제
        log.info("Deleting FastAPI setting: {}×{}", countryName, categoryName);
        fastApiClient.deleteSettingByCountryAndCategory(countryName, categoryName);

        // 2) RDB에서 모니터링 매핑 삭제 (Cascade로 Source도 함께 삭제됨)
        monitoringCcRepository.delete(mapping);
        log.info("Deleted monitoring mapping from RDB: {}×{}", countryName, categoryName);
        log.info("Country×category deletion completed: {}×{}", countryName, categoryName);
    }

    /**
     * 국가별 모니터링 설정 전체 삭제
     *
     * 동작:
     * 1. 해당 국가의 모든 국가-카테고리 조합 조회
     * 2. FastAPI에 국가 전체 Setting 삭제 요청 (1회 호출)
     * 3. RDB에서 국가-카테고리 조합 전체 삭제 (cascade로 소스도 함께 삭제)
     * 4. 규제, 제품, 국가 데이터 삭제
     *
     * 사용 시나리오:
     * - 특정 국가에 대한 모니터링을 완전히 중단할 때
     * - 국가 설정을 초기화할 때
     *
     * @param countryName 국가명 (예: Taiwan)
     */
    @Transactional
    public void deleteCountryConfig(String countryName) {
        log.info("Starting country deletion process: country={}", countryName);

        CountryEntity country = countryRepository.findByCountry(countryName)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 국가: " + countryName));

        log.info("Country found: name={}, code={}, id={}",
            country.getCountry(), country.getCode(), country.getId());

        // 1) 모니터링 매핑 + 소스 제거 (FastAPI 동기화 포함)
        List<MonitoringCountryCategoryEntity> list = monitoringCcRepository.findByCountry_Id(country.getId());
        log.info("Found {} monitoring mappings (country×category) to delete", list.size());

        // FastAPI에서 국가의 모든 Setting 삭제 (한 번의 API 호출)
        log.info("Deleting all FastAPI settings for country: {}", countryName);
        fastApiClient.deleteSettingByCountry(countryName);

        // RDB에서 모니터링 매핑 삭제
        monitoringCcRepository.deleteAll(list);
        log.info("Deleted {} monitoring mappings from RDB", list.size());

        // 2) 규제 + 연관된 영향 제품(AffectedProduct) 제거
        List<RegulationEntity> regulations = regulationRepository.findByCountry(country);
        log.info("Found {} regulations to delete", regulations.size());
        regulationRepository.deleteAll(regulations);
        log.info("Deleted {} regulations from RDB", regulations.size());

        // 3) 전략/상품 탭에서 생성된 제품 제거 (RDB만 삭제, MongoDB는 유지)
        List<ProductEntity> products = productRepository.findByCountry(country);
        log.info("Found {} products to delete from RDB", products.size());
        productRepository.deleteAll(products);
        log.info("Deleted {} products from RDB (MongoDB products preserved)", products.size());

        // 4) 국가 삭제
        countryRepository.delete(country);
        log.info("Country deletion completed: name={}, code={}, id={}",
            country.getCountry(), country.getCode(), country.getId());
        log.info("Deletion summary: {} monitoring mappings, {} regulations, {} products (RDB only)",
            list.size(), regulations.size(), products.size());
    }

    /**
     * 전체 모니터링 설정 조회 (계층 구조)
     *
     * 반환 구조:
     * Country (국가)
     *   └─ Category (제품 카테고리)
     *        └─ Source (모니터링 소스: URL, RSS, API 등)
     *
     * 예시:
     * {
     *   country: "United States",
     *   categories: [
     *     {
     *       category: "Medical Device",
     *       sources: [
     *         { type: "URL", name: "FDA", value: "https://fda.gov" },
     *         { type: "RSS", name: "FDA RSS", value: "https://fda.gov/rss" }
     *       ]
     *     }
     *   ]
     * }
     *
     * 용도:
     * - 관리자 대시보드에서 모든 모니터링 설정 확인
     * - 설정 현황 파악
     *
     * @return 전체 모니터링 설정 계층 구조 리스트
     */
    @Transactional(readOnly = true)
    public List<MonitoringDTO.CountryResponse> listAll() {
        // 모든 국가 조회
        List<CountryEntity> countries = countryRepository.findAll();

        return countries.stream()
                .map(country -> {
                    // 해당 국가의 모든 국가-카테고리 조합 조회
                    List<MonitoringCountryCategoryEntity> ccList =
                            monitoringCcRepository.findByCountry_Id(country.getId());

                    // 각 카테고리별 소스 리스트 구성
                    List<MonitoringDTO.CategoryResponse> categoryResponses = ccList.stream()
                            .map(cc -> {
                                // 해당 카테고리의 모든 소스 조회
                                List<MonitoringSourceEntity> sources =
                                        monitoringSourceRepository.findByMonitoringCountryCategory_Id(cc.getId());

                                // 소스를 DTO로 변환
                                List<MonitoringDTO.SourceResponse> sourceResponses = sources.stream()
                                        .map(s -> new MonitoringDTO.SourceResponse(
                                                s.getId(),
                                                s.getType(),      // URL, RSS, API, PDF
                                                s.getName(),      // 소스 이름
                                                s.getValue()      // 실제 주소/값
                                        ))
                                        .toList();

                                // 카테고리 정보와 소스 리스트 반환
                                return new MonitoringDTO.CategoryResponse(
                                        cc.getId(),
                                        cc.getCategory().getId(),
                                        cc.getCategory().getProductCategory(),
                                        cc.getIsActive(),
                                        sourceResponses
                                );
                            })
                            .toList();

                    return new MonitoringDTO.CountryResponse(
                            country.getId(),
                            country.getCountry(),
                            country.getCode(),
                            categoryResponses
                    );
                })
                .toList();
    }
}
