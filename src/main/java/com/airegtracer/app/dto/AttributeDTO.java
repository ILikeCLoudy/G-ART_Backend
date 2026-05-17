package com.airegtracer.app.dto;

/**
 * @author SKAX
 * @version 1.0
 * @className : AttributeDTO
 * @description :  Description 명시한다.
 * @modification : 25. 12. 8.(SKAX) 최초생성
 * @Date 25. 12. 8.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
import java.util.List;

public class AttributeDTO {

    /** 속성 생성용 DTO */
    public record Create(
            String name,
            String label
    ) {}

    /** 응답 DTO */
    public record Response(
            Long id,
            String name,
            String label
    ) {
        public static Response from(com.airegtracer.app.entity.AttributeEntity e) {
            return new Response(e.getId(), e.getName(), e.getLabel());
        }
    }
}
