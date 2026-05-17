package com.airegtracer.app.validation;

import com.airegtracer.app.config.DateRangeConfig;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 *
 * @className : DateRangeValidator
 * @description : 날짜 범위 검증 Validator - DoS 공격 방어 (과도한 과거 날짜 조회 차단, 미래 날짜 차단)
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
@Slf4j
@Component
@RequiredArgsConstructor
public class DateRangeValidator implements ConstraintValidator<ValidDateRange, LocalDate> {

    private final DateRangeConfig dateRangeConfig;

    @Override
    public boolean isValid(LocalDate date, ConstraintValidatorContext context) {
        // null은 허용 (optional 파라미터)
        if (date == null) {
            return true;
        }

        LocalDate today = LocalDate.now();

        // 1. 미래 날짜 차단
        if (date.isAfter(today)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                "Future dates are not allowed. Maximum date is today."
            ).addConstraintViolation();
            log.warn("Future date rejected: {}", date);
            return false;
        }

        // 2. 과거 제한 (DoS 방어)
        LocalDate maxPastDate = today.minusYears(dateRangeConfig.getMaxPastYears());
        if (date.isBefore(maxPastDate)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                String.format("Date is too far in the past. Maximum is %d years ago.",
                    dateRangeConfig.getMaxPastYears())
            ).addConstraintViolation();
            log.warn("Date too far in the past rejected: {} (limit: {})", date, maxPastDate);
            return false;
        }

        return true;
    }
}
