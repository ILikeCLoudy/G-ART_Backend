package com.airegtracer.app.dto;
import com.airegtracer.app.entity.MonitoringSourceType;

import java.util.List;
/**
 * @author SKAX
 * @version 1.0
 * @className : MonitoringDTO
 * @description :  Description 명시한다.
 * @modification : 25. 12. 9.(SKAX) 최초생성
 * @Date 25. 12. 9.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
public class MonitoringDTO {

    /** 소스 1개 생성 요청 DTO */
    public record SourceCreate(
            Long countryId,          // 어떤 국가인지
            Long categoryId,         // 어떤 ProductCategory인지
            MonitoringSourceType type,
            String name,
            String value
    ) {}

    /** 소스 1개 응답 DTO */
    public record SourceResponse(
            Long id,
            MonitoringSourceType type,
            String name,
            String value
    ) {}

    /** 국가×카테고리 조합 + 소스 목록 응답 DTO */
    public record CategoryResponse(
            Long monitoringCcId,
            Long categoryId,
            String categoryName,
            Boolean isActive,
            List<SourceResponse> sources
    ) {}

    /** 국가 단위 응답 DTO */
    public record CountryResponse(
            Long countryId,
            String countryName,
            String countryCode,
            List<CategoryResponse> categories
    ) {}
}