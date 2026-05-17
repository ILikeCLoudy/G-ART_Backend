package com.airegtracer.app.dto;

/**
 * @author SKAX
 * @version 1.0
 * @className : 카테고리 dto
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
public class CategoryDTO {

    public record Response(
            Long id,
            String name
    ) {}
}
