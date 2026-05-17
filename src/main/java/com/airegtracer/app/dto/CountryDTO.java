package com.airegtracer.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

/**
 *
 * @className : CountryDTO
 * @description : 국가 정보 DTO - Record 기반 요청/응답 객체
 *
 * @modification : 2025-12-10(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        Initial creation - Record 기반 DTO
 *   2025-12-12    wjddu        Validation 제약조건 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
public class CountryDTO {
    /** 생성 요청: createdAt은 서버가 채움 */
    @Schema(name = "CountryCreate", description = "국가 생성 요청 DTO")
    public record Create(
            @NotBlank @Size(max = 36) String country,
            @NotBlank @Size(min = 2, max = 2) String code,
            List<String> categories,
            Boolean completed
    ) {}

    /** 응답 */
    @Schema(name = "CountryResponse", description = "국가 응답 DTO")
    public record Response(
            Long id,
            String country,
            String code,
            @JsonProperty("created_at")
            LocalDateTime createdAt
    ) {}

}