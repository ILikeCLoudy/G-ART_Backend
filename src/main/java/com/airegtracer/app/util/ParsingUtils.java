package com.airegtracer.app.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * @className : ParsingUtils
 * @description : 데이터 파싱 유틸리티 클래스 (중복 코드 제거)
 * @modification : 2025-11-13(Claude) 최초생성
 * @author Claude
 * @Date 2025-11-13
 * @version 1.0
 */
@Slf4j
@Component
public class ParsingUtils {

    /**
     * 세금 파싱: "10%" → 0.10, "null" → null
     *
     * @param tax 세금 문자열
     * @return 파싱된 BigDecimal 값
     */
    public BigDecimal parseTax(String tax) {
        if (tax == null || tax.equals("null") || tax.trim().isEmpty()) {
            return null;
        }
        try {
            // "10%" → 0.10
            String cleaned = tax.replace("%", "").trim();
            return new BigDecimal(cleaned).divide(new BigDecimal(100), 10, RoundingMode.HALF_UP);
        } catch (Exception e) {
            log.warn("Failed to parse tax: {}", tax, e);
            return null;
        }
    }

    /**
     * 관세 파싱: "$1.49832/stick" → 1.49832, "27%" → 0.27, "null" → null
     *
     * @param tariff 관세 문자열
     * @return 파싱된 BigDecimal 값
     */
    public BigDecimal parseTariff(String tariff) {
        if (tariff == null || tariff.equals("null") || tariff.trim().isEmpty()) {
            return null;
        }
        try {
            // "$1.49832/stick" → "1.49832"
            // "27%" → "27" → 0.27
            // "$2,397.31/kg" → "2397.31"
            String cleaned = tariff.replaceAll("[^0-9.]", "").trim();

            if (cleaned.isEmpty()) {
                return null;
            }

            BigDecimal value = new BigDecimal(cleaned);

            // %가 포함되어 있으면 100으로 나누기
            if (tariff.contains("%")) {
                value = value.divide(new BigDecimal(100), 10, RoundingMode.HALF_UP);
            }

            return value;
        } catch (Exception e) {
            log.warn("Failed to parse tariff: {}", tariff, e);
            return null;
        }
    }

    /**
     * 날짜 파싱: "2025-09-01" → LocalDateTime
     *
     * @param date 날짜 문자열
     * @return 파싱된 LocalDateTime 값
     */
    public LocalDateTime parseDate(String date) {
        if (date == null || date.equals("null") || date.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(date).atStartOfDay();
        } catch (Exception e) {
            log.warn("Failed to parse date: {}", date, e);
            return null;
        }
    }

    /**
     * URL 파싱: "null" → null
     *
     * @param url URL 문자열
     * @return 파싱된 URL 값
     */
    public String parseUrl(String url) {
        if (url == null || url.equals("null") || url.trim().isEmpty()) {
            return null;
        }
        return url;
    }
}
