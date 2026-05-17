package com.airegtracer.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 *
 * @className : ReportWithDatesDTO
 * @description : Strategic Report + 사용 가능한 날짜 목록 Wrapper DTO
 *
 * @modification : 2025-12-15(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-15
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-15    wjddu        Initial creation
 *   2025-12-17    wjddu        Builder 패턴 적용
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Strategic Report + available dates")
public class ReportWithDatesDTO {

    @Schema(description = "보고서 본문 데이터")
    private ReportResponseDTO report;

    @Schema(description = "선택 가능한 날짜 목록 (yyyy-MM-dd, 최신순)")
    private List<String> dates;
}
