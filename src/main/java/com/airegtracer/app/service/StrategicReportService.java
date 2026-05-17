package com.airegtracer.app.service;

import com.airegtracer.app.dto.ReportResponseDTO;
import com.airegtracer.app.dto.StrategicReportResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;

/**
 * @className : StrategicReportService
 * @description : Strategic Response Report Service - FastAPI 호출 전담
 *
 * @author wjddu
 * @Date 2025-12-09
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-09  wjddu     Initial creation (RegulationService에서 분리)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StrategicReportService {

    private final RestTemplate restTemplate;

    @Value("${app.fastapi.base-url}")
    private String fastapiBaseUrl;

    @Value("${app.fastapi.endpoints.report}")
    private String reportEndpoint;

    /**
     * Page 3: Strategic Response Report 조회 (FastAPI 호출)
     *
     * FastAPI의 /api/v1/report 엔드포인트를 호출하여 AI 생성 전략 보고서를 가져옵니다.
     * DB에 저장하지 않고 바로 Frontend에 전달합니다.
     *
     * @param country 국가명 (String)
     * @param productCategory 제품 카테고리 (String: tobacco, alcohol 등)
     * @param dateTime 보고서 생성 기준 날짜 (String: yyyy-MM-dd)
     * @return StrategicReportResponseDTO - FastAPI 응답 데이터
     * @throws org.springframework.web.client.RestClientException FastAPI 호출 실패 시
     */
    public StrategicReportResponseDTO getStrategicReport(
            String country,
            String productCategory,
            String dateTime) {

        log.info("Calling FastAPI for Strategic Report: country={}, category={}, dateTime={}",
                country, productCategory, dateTime);

        // FastAPI URL 생성 (GET + Query Parameter, 모든 파라미터 String)
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(fastapiBaseUrl + reportEndpoint)
                .queryParam("country", country)
                .queryParam("product_category", productCategory);

        // dateTime이 null이 아닐 때만 추가
        if (dateTime != null) {
            builder.queryParam("date_time", dateTime);
        }

        String url = builder.toUriString();

        log.debug("FastAPI Request URL: {}", url);

        try {
            // FastAPI 호출 (GET 방식)
            StrategicReportResponseDTO response = restTemplate.getForObject(
                    url,
                    StrategicReportResponseDTO.class
            );

            if (response == null) {
                log.error("FastAPI returned null response for country={}, category={}", country, productCategory);
                throw new RuntimeException("FastAPI returned null response");
            }

            log.info("Successfully fetched Strategic Report from FastAPI: reportId={}",
                    response.getReportId());

            return response;

        } catch (Exception e) {
            log.error("Failed to fetch Strategic Report from FastAPI: country={}, category={}, error={}",
                    country, productCategory, e.getMessage(), e);
            throw new RuntimeException("Failed to fetch Strategic Report from FastAPI: " + e.getMessage(), e);
        }
    }

    /**
     * Page 3 V2: Strategic Report 조회 (최신) - 새로운 API 스펙
     *
     * FastAPI의 /api/v1/report 엔드포인트를 호출하여 최신 전략 보고서를 가져옵니다.
     *
     * @param country 국가명
     * @param productCategory 제품 카테고리
     * @return ReportResponseDTO - 새로운 Frontend 스펙에 맞는 응답
     */
    public ReportResponseDTO getReportV2(String country, String productCategory) {
        log.info("Calling FastAPI for Report V2: country={}, category={} (latest)", country, productCategory);

        // FastAPI URL 생성 - Query Parameter 방식
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(fastapiBaseUrl + reportEndpoint)
                .queryParam("country", country)
                .queryParam("product_category", productCategory);

        String url = builder.build(false).toUriString();  // encode=false to prevent double encoding
        log.info("FastAPI Request URL: {}", url);

        try {
            // FastAPI 호출 - 새로운 DTO 사용
            ReportResponseDTO response = restTemplate.getForObject(url, ReportResponseDTO.class);

            if (response == null) {
                log.error("FastAPI returned null response for country={}, category={}", country, productCategory);
                throw new RuntimeException("FastAPI returned null response");
            }

            log.info("Successfully fetched Report V2 from FastAPI: country={}, category={}, reportId={}",
                    country, productCategory, response.getReportId());

            return response;

        } catch (Exception e) {
            log.error("Failed to fetch Report V2 from FastAPI: country={}, category={}, error={}",
                    country, productCategory, e.getMessage(), e);
            throw new RuntimeException("Failed to fetch Report V2 from FastAPI: " + e.getMessage(), e);
        }
    }

    /**
     * Page 3 V2: Strategic Report 조회 (특정 날짜) - 새로운 API 스펙
     *
     * FastAPI의 /api/v1/report 엔드포인트를 호출하여 특정 날짜의 전략 보고서를 가져옵니다.
     *
     * @param country 국가명
     * @param date 보고서 날짜
     * @param productCategory 제품 카테고리
     * @return ReportResponseDTO - 새로운 Frontend 스펙에 맞는 응답
     */
    public ReportResponseDTO getReportV2WithDate(String country, LocalDate date, String productCategory) {
        log.info("Calling FastAPI for Report V2: country={}, date={}, category={}", country, date, productCategory);

        // FastAPI URL 생성 - Query Parameter 방식
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(fastapiBaseUrl + reportEndpoint)
                .queryParam("country", country)
                .queryParam("product_category", productCategory)
                .queryParam("date_time", date.toString());

        String url = builder.build(false).toUriString();  // encode=false to prevent double encoding
        log.info("FastAPI Request URL: {}", url);

        try {
            // FastAPI 호출 - 새로운 DTO 사용
            ReportResponseDTO response = restTemplate.getForObject(url, ReportResponseDTO.class);

            if (response == null) {
                log.error("FastAPI returned null response for country={}, date={}, category={}",
                        country, date, productCategory);
                throw new RuntimeException("FastAPI returned null response");
            }

            log.info("Successfully fetched Report V2 from FastAPI: country={}, category={}, reportId={}",
                    country, productCategory, response.getReportId());

            return response;

        } catch (Exception e) {
            log.error("Failed to fetch Report V2 from FastAPI: country={}, date={}, category={}, error={}",
                    country, date, productCategory, e.getMessage(), e);
            throw new RuntimeException("Failed to fetch Report V2 from FastAPI: " + e.getMessage(), e);
        }
    }
}
