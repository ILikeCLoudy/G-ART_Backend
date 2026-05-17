package com.airegtracer.app.exception;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 *
 * @className : ErrorResponse
 * @description : API 에러 응답 DTO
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
@Getter
@Builder
public class ErrorResponse {

    //HTTP 상태 코드
    private int status;

    //에러 메시지
    private String message;

    //에러 발생 시각
    private LocalDateTime timestamp;

    //요청 경로 (선택사항)
    private String path;
}
