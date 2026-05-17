package com.airegtracer.app.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 *
 * @className : ValidDateRange
 * @description : 날짜 범위 검증 어노테이션 - DoS 공격 방어를 위한 날짜 범위 제한
 *
 * @modification : 2025-11-13(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-13
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-13    wjddu        Initial creation
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Documented
@Constraint(validatedBy = DateRangeValidator.class)
@Target({ElementType.PARAMETER, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateRange {

    String message() default "Invalid date range";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
