package com.airegtracer.app.util;

import com.airegtracer.app.config.DateRangeConfig;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 *
 * @className : ValidationUtil
 * @description : 입력값 검증 유틸리티 클래스 (Secure Coding)
 *
 * @modification : 2025-11-06(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 *   ----------▨▨▨▨--------▨▨▨▨▨▨----------
 *
 * Copyright (C) by GRIT All right reserved.
 */
public class ValidationUtil {

    /**
     * 날짜 범위 검증
     *
     * @param dtStartDate 시작일
     * @param dtEndDate 종료일
     * @param dateRangeConfig 날짜 범위 설정
     * @throws IllegalArgumentException 검증 실패 시
     */

    public static void validateDateRange(
        LocalDateTime dtStartDate,
        LocalDateTime dtEndDate,
        DateRangeConfig dateRangeConfig
    ) {
        // 1. Null 체크
        if (dtStartDate == null) {
            throw new IllegalArgumentException("시작일은 필수입니다");
        }
        if (dtEndDate == null) {
            throw new IllegalArgumentException("종료일은 필수입니다");
        }

        // 2. 시작일이 종료일보다 늦은지 체크
        if (dtStartDate.isAfter(dtEndDate)) {
            throw new IllegalArgumentException("시작일은 종료일보다 이전이어야 합니다");
        }

        // 3. 미래 날짜 방지
        LocalDateTime dtNow = LocalDateTime.now();
        if (dtEndDate.isAfter(dtNow)) {
            throw new IllegalArgumentException("미래 날짜는 조회할 수 없습니다");
        }

        // 4. 최대 조회 기간 제한 (DoS 방어)
        long nDaysBetween = ChronoUnit.DAYS.between(dtStartDate, dtEndDate);
        if (nDaysBetween > dateRangeConfig.getMaxDays()) {
            throw new IllegalArgumentException(
                String.format("조회 기간은 최대 %d일까지 가능합니다",
                    dateRangeConfig.getMaxDays())
            );
        }

        // 5. 과거 날짜 제한
        LocalDateTime dtMinAllowedDate = dtNow.minusYears(dateRangeConfig.getMaxPastYears());
        if (dtStartDate.isBefore(dtMinAllowedDate)) {
            throw new IllegalArgumentException(
                String.format("%d년 이전 데이터는 조회할 수 없습니다",
                    dateRangeConfig.getMaxPastYears())
            );
        }
    }

    /**
     * 문자열 입력값 정제 (XSS 방지)
     *
     * @param strInput 입력 문자열
     * @return 정제된 문자열
     */
    public static String sanitizeInput(String strInput) {
        if (strInput == null || strInput.isBlank()) {
            return null;
        }

        return strInput
            .trim()                             // 앞뒤 공백 제거
            .replaceAll("[<>\"'%;()&+]", "")   // 특수문자 제거 (XSS 방지)
            .replaceAll("\\s+", " ");           // 연속 공백 제거
    }

    /**
     * 문자열 길이 검증
     *
     * @param strInput 입력 문자열
     * @param nMaxLength 최대 길이
     * @param strFieldName 필드명 (에러 메시지용)
     * @throws IllegalArgumentException 검증 실패 시
     */
    public static void validateStringLength(String strInput, int nMaxLength, String strFieldName) {
        if (strInput == null) {
            return;
        }

        if (strInput.length() > nMaxLength) {
            throw new IllegalArgumentException(
                String.format("%s는 최대 %d자까지 입력 가능합니다", strFieldName, nMaxLength)
            );
        }
    }

    /**
     * 숫자 범위 검증
     *
     * @param nValue 검증할 값
     * @param nMin 최소값
     * @param nMax 최대값
     * @param strFieldName 필드명 (에러 메시지용)
     * @throws IllegalArgumentException 검증 실패 시
     */
    public static void validateNumberRange(int nValue, int nMin, int nMax, String strFieldName) {
        if (nValue < nMin || nValue > nMax) {
            throw new IllegalArgumentException(
                String.format("%s는 %d ~ %d 범위 내의 값이어야 합니다", strFieldName, nMin, nMax)
            );
        }
    }

    /**
     * 리스트 크기 검증 (IN 절 DoS 방어)
     *
     * @param nSize 리스트 크기
     * @param nMaxSize 최대 크기
     * @param strFieldName 필드명 (에러 메시지용)
     * @throws IllegalArgumentException 검증 실패 시
     */
    public static void validateListSize(int nSize, int nMaxSize, String strFieldName) {
        if (nSize > nMaxSize) {
            throw new IllegalArgumentException(
                String.format("%s는 최대 %d개까지 허용됩니다", strFieldName, nMaxSize)
            );
        }

        if (nSize == 0) {
            throw new IllegalArgumentException(
                String.format("%s는 비어있을 수 없습니다", strFieldName)
            );
        }
    }
}
