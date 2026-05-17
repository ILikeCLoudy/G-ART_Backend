package com.airegtracer.app.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 *
 * @className : DateRangeConfig
 * @description : 날짜 범위 검증을 위한 설정 클래스 (Secure Coding)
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
@Configuration
@ConfigurationProperties(prefix = "app.query.date-range")
public class DateRangeConfig {

    /**
     * 기본 조회 기간 (일)
     */
    private int defaultDays = 30;

    /**
     * 최대 조회 기간 (일) - DoS 방어
     */
    private int maxDays = 365;

    /**
     * 최근 변경사항 조회 시간 (시간)
     */
    private int recentChangesHours = 24;

    /**
     * 과거 조회 제한 (년)
     */
    private int maxPastYears = 5;

    // Getters and Setters
    public int getDefaultDays() {
        return defaultDays;
    }

    public void setDefaultDays(int defaultDays) {
        this.defaultDays = defaultDays;
    }

    public int getMaxDays() {
        return maxDays;
    }

    public void setMaxDays(int maxDays) {
        this.maxDays = maxDays;
    }

    public int getRecentChangesHours() {
        return recentChangesHours;
    }

    public void setRecentChangesHours(int recentChangesHours) {
        this.recentChangesHours = recentChangesHours;
    }

    public int getMaxPastYears() {
        return maxPastYears;
    }

    public void setMaxPastYears(int maxPastYears) {
        this.maxPastYears = maxPastYears;
    }
}
