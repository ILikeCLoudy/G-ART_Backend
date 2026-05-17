package com.airegtracer.app.config;

import com.airegtracer.app.dto.FastApiSettingDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * @author SKAX
 * @version 1.0
 * @className : userdetailservice 분리
 * @description :  FastAPI 연동용 HTTP 클라이언트. 
                   Admin/Monitoring 관련 설정 및 문서 업로드, 제품 동기화 요청을 처리한다.
 * @modification : 25. 11. 18.(SKAX) 최초생성
 * @Date 25. 12. 12.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * 2025-12-14          wjdddu              FastAPI Admin 엔드포인트 외부호출 로직 업데이트
 * 2025-12-15          SKAX                FastAPI에 문서 임베딩을 위한 API 호출포인트 추가 
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */

@Slf4j
@Component
public class FastApiClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final String baseUrl;
    private final String settingEndpoint;
    private final String productEndpoint;
    private final String reportEndpoint;
    private final String embeddingEndpoint;
    private final String embeddingStrategyEndpoint;

    public FastApiClient(
            RestTemplate restTemplate,
            @Value("${app.fastapi.base-url}") String baseUrl,
            @Value("${app.fastapi.endpoints.setting}") String settingEndpoint,
            @Value("${app.fastapi.endpoints.product}") String productEndpoint,
            @Value("${app.fastapi.endpoints.embedding}") String embeddingEndpoint,
            @Value("${app.fastapi.endpoints.embedding-strategy}") String embeddingStrategyEndpoint,
            @Value("${app.fastapi.endpoints.report}") String reportEndpoint
    ) {
        this.restTemplate = restTemplate;
        this.baseUrl = trimTrailingSlash(baseUrl);
        this.settingEndpoint = settingEndpoint;
        this.productEndpoint = productEndpoint;
        this.embeddingEndpoint = embeddingEndpoint;
        this.embeddingStrategyEndpoint = embeddingStrategyEndpoint;
        this.reportEndpoint = reportEndpoint;
    }

    private String trimTrailingSlash(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String buildUrl(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return baseUrl;
        }
        if (endpoint.startsWith("/")) {
            return baseUrl + endpoint;
        }
        return baseUrl + "/" + endpoint;
    }

    /**
     * GET /setting 목록을 DTO 리스트로 반환한다.
     */
    public List<FastApiSettingDTO> listSettingsAsDto() {
        try {
            String url = buildUrl(settingEndpoint);
            ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
            String body = res.getBody();
            if (body == null || body.isBlank()) {
                return List.of();
            }
            return objectMapper.readValue(body, new TypeReference<List<FastApiSettingDTO>>() {
            });
        } catch (Exception e) {
            log.warn("FastAPI listSettings 호출 실패: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * POST /setting 생성. (country, product_category)
     */
    public void createSetting(String country, String productCategory) {
        syncSetting(country, productCategory);
    }

    /**
     * POST /setting 생성. createSetting 과 동일 동작.
     */
    public void syncSetting(String country, String productCategory) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("country", country);
            payload.put("product_category", productCategory);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            restTemplate.postForObject(buildUrl(settingEndpoint), entity, String.class);
        } catch (Exception e) {
            log.warn("FastAPI setting 생성 실패: country={}, category={}, err={}", country, productCategory, e.getMessage());
        }
    }

    /**
     * PUT /setting/{id} (기존 시그니처 유지용) - is_active=true로 업데이트.
     */
    public void updateSetting(Long id, String country, String productCategory) {
        updateSettingExternal(String.valueOf(id), country, productCategory, true);
    }

    /**
     * PUT /setting/{setting_id} - 활성/비활성 반영.
     */
    public void updateSettingExternal(String settingId, String country, String productCategory, boolean isActive) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("country", country);
            payload.put("product_category", productCategory);
            payload.put("is_active", isActive);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            restTemplate.exchange(
                    buildUrl(settingEndpoint) + "/" + settingId,
                    HttpMethod.PUT,
                    new HttpEntity<>(payload, headers),
                    String.class
            );
        } catch (Exception e) {
            log.warn("FastAPI setting 업데이트 실패: settingId={}, err={}", settingId, e.getMessage());
        }
    }

    /**
     * DELETE /setting/{id} (기존 시그니처 유지용).
     */
    public void deleteSetting(Long id) {
        deleteSettingByExternalId(String.valueOf(id));
    }

    /**
     * DELETE /setting/{setting_id} (setting_id가 문자열인 FastAPI 규격).
     */
    public void deleteSettingByExternalId(String settingId) {
        try {
            restTemplate.delete(buildUrl(settingEndpoint) + "/" + settingId);
        } catch (Exception e) {
            log.warn("FastAPI setting 삭제 실패: settingId={}, err={}", settingId, e.getMessage());
        }
    }

    /**
     * DELETE /setting/{country}/{product_category}
     * 특정 국가의 특정 카테고리 삭제 (FastAPI REST API 직접 호출)
     */
    public void deleteSettingByCountryAndCategory(String country, String productCategory) {
        try {
            String url = buildUrl(settingEndpoint) + "/" + country + "/" + productCategory;
            restTemplate.delete(url);
            log.info("Deleted FastAPI setting: {}×{}", country, productCategory);
        } catch (Exception e) {
            log.warn("FastAPI setting 삭제 실패: {}×{}, err={}", country, productCategory, e.getMessage());
        }
    }

    /**
     * DELETE /setting/country/{country}
     * 특정 국가의 모든 카테고리 삭제 (FastAPI REST API 직접 호출)
     */
    public void deleteSettingByCountry(String country) {
        try {
            String url = buildUrl(settingEndpoint) + "/country/" + country;
            restTemplate.delete(url);
            log.info("Deleted all FastAPI settings for country: {}", country);
        } catch (Exception e) {
            log.warn("FastAPI 국가 설정 전체 삭제 실패: country={}, err={}", country, e.getMessage());
        }
    }

    /**
     * @deprecated 비효율적 - deleteSettingByCountryAndCategory 사용 권장
     * country, category 일치하는 설정을 모두 삭제.
     */
    @Deprecated
    public void deleteSettingsByCountryAndCategory(String country, String productCategory) {
        listSettingsAsDto().stream()
                .filter(s -> country != null && productCategory != null
                        && country.equalsIgnoreCase(Optional.ofNullable(s.getCountry()).orElse(""))
                        && productCategory.equalsIgnoreCase(Optional.ofNullable(s.getProduct_category()).orElse("")))
                .map(FastApiSettingDTO::getSetting_id)
                .filter(Objects::nonNull)
                .forEach(this::deleteSettingByExternalId);
    }

    /**
     * POST /product - 제품 동기화.
     */
    public void syncProduct(String countryCode,
                            String countryName,
                            String productName,
                            String categoryName,
                            String price,
                            List<Map<String, Object>> attributes) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("country_code", countryCode);
            payload.put("country", countryName);
            payload.put("product_name", productName);
            payload.put("product_category", categoryName);
            payload.put("price", price);
            payload.put("attributes", attributes == null ? Collections.emptyList() : attributes);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            restTemplate.postForObject(
                    buildUrl(productEndpoint),
                    new HttpEntity<>(payload, headers),
                    String.class
            );
        } catch (Exception e) {
            log.warn("FastAPI product 동기화 실패: product={}, err={}", productName, e.getMessage());
        }
    }

    /**
     * GET /product - 제품 목록 조회 (country, product_category 필터)
     */
    public List<Map<String, Object>> listProducts(String country, String productCategory) {
        try {
            String url = buildUrl(productEndpoint);
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url);
            if (country != null && !country.isBlank()) {
                builder.queryParam("country", country);
            }
            if (productCategory != null && !productCategory.isBlank()) {
                builder.queryParam("product_category", productCategory);
            }
            ResponseEntity<String> res = restTemplate.getForEntity(builder.toUriString(), String.class);
            String body = res.getBody();
            if (body == null || body.isBlank()) {
                return List.of();
            }
            List<Map<String, Object>> products = objectMapper.readValue(body, new TypeReference<List<Map<String, Object>>>() {});

            // FastAPI 응답 데이터에 product_category가 없으면 필터링 (Pydantic validation error 방지)
            return products.stream()
                    .filter(p -> p.containsKey("product_category") && p.get("product_category") != null)
                    .toList();
        } catch (Exception e) {
            log.warn("FastAPI product 목록 조회 실패: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * DELETE /product?country=...&product_name=...
     */
    public void deleteProduct(String country, String productName) {
        try {
            var uri = UriComponentsBuilder.fromHttpUrl(buildUrl(productEndpoint))
                    .queryParam("country", country)
                    .queryParam("product_name", productName)
                    .encode() // 공백 등 특수문자 인코딩
                    .build()
                    .toUri();
            restTemplate.delete(uri);
        } catch (Exception e) {
            log.warn("FastAPI product 삭제 실패: country={}, productName={}, err={}", country, productName, e.getMessage());
        }
    }

    /**
     * POST /embedding/regulation - 규제/모니터링 문서 임베딩.
     */
    public void embedDocument(MultipartFile file,
                              String country,
                              String productCategory,
                              String sourceName) throws IOException {
        sendEmbedding(file, country, productCategory, sourceName, "regulation");
    }

    /**
     * POST /embedding/strategy - 전략 문서 임베딩.
     */
    /**
     * POST /api/v1/embedding/strategy - 전략 문서 임베딩.
     * StrategyReference 컬렉션에 임베딩된다.
     *
     * @param file PDF 파일 (필수)
     * @param title 문서 제목 (필수)
     * @throws IOException 파일 읽기 오류 또는 API 호출 실패
     */
    public void embedStrategyDocument(MultipartFile file, String title) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("파일이 비어 있습니다.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목이 비어 있습니다.");
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new MultipartFileResource(file));
        body.add("title", title);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        //설정 기반 endpoint 사용
        String url = buildUrl(embeddingStrategyEndpoint);

        log.info("전략 문서 임베딩 API 호출: url={}, title={}, fileSize={} bytes",
                url, title, file.getSize());

        ResponseEntity<String> response = restTemplate.postForEntity(
                url,
                new HttpEntity<>(body, headers),
                String.class
        );

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new IOException("전략 문서 임베딩 실패: HTTP " + response.getStatusCode());
        }
    }


    private void sendEmbedding(MultipartFile file,
                               String country,
                               String productCategory,
                               String name,
                               String subPath) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("파일이 비어 있습니다.");
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new MultipartFileResource(file));
        if (country != null && !country.isBlank()) {
            body.add("country", country);
        }
        if (productCategory != null && !productCategory.isBlank()) {
            body.add("product_category", productCategory);
        }
        if (name != null && !name.isBlank()) {
            // FastAPI에서 title/source_name 모두 수용 가능하도록 키 이름 통일
            body.add("title", name);
            body.add("source_name", name);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        String url = buildUrl(embeddingEndpoint) + "/" + subPath;
        restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
    }

    /**
     * 단순 챗(필요 시 확장). 현재는 reportEndpoint로 전달.
     */
    public String chat(Map<String, Object> payload) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<String> res = restTemplate.postForEntity(
                    buildUrl(reportEndpoint),
                    new HttpEntity<>(payload, headers),
                    String.class
            );
            return res.getBody();
        } catch (Exception e) {
            log.warn("FastAPI chat 호출 실패: {}", e.getMessage());
            return null;
        }
    }

    public String getEmbeddingStrategyEndpoint() {
        return embeddingStrategyEndpoint;
    }

    /**
     * MultipartFile을 RestTemplate 전송용 Resource로 감싸기 위한 헬퍼.
     */
    private static class MultipartFileResource extends org.springframework.core.io.ByteArrayResource {
        private final String filename;

        MultipartFileResource(MultipartFile file) throws IOException {
            super(file.getBytes());
            this.filename = file.getOriginalFilename();
        }

        @Override
        public String getFilename() {
            return filename == null ? "file" : filename;
        }

        @Override
        public long contentLength() {
            return getByteArray().length;
        }
    }
}
