package com.airegtracer.app.dto;

import com.airegtracer.app.entity.StrategyDocument;
import lombok.Getter;
import lombok.Setter;

/**
 * @author SKAX
 * @version 1.0
 * @className : StrategyUploadResponse
 * @description : 대응전략 dto Description 명시한다.
 * @modification : 25. 12. 15.(SKAX) 최초생성
 * @Date 25. 12. 15.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Getter
@Setter
public class StrategyUploadResponse {
    private Long id;
    private String title;
    private String uploadedAt;
    private String embeddingStatus;

    public static StrategyUploadResponse from(StrategyDocument document) {
        StrategyUploadResponse response = new StrategyUploadResponse();
        response.setId(document.getId());
        response.setTitle(document.getTitle());
        response.setUploadedAt(document.getUploadedAt().toString());
        response.setEmbeddingStatus(document.getEmbeddingStatus());
        return response;
    }
}