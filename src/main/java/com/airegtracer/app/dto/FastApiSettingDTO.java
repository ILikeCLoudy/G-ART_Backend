package com.airegtracer.app.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;

import java.util.List;

/**
 *
 * @className : FastApiSettingDTO
 * @description : FastAPI 설정 정보 DTO - 모니터링 설정 데이터
 *
 * @modification : 2025-12-14(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-14
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-20    wjddu        Initial creation
 *   2025-12-14    wjddu        JSON 변환 메소드 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Data
public class FastApiSettingDTO {
    private String check_frequency;
    private String country;
    private String created_at;
    private Boolean is_active;
    private String product_category;
    private String setting_id;

    public static List<FastApiSettingDTO> fromJson(String json) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(json, new TypeReference<List<FastApiSettingDTO>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
