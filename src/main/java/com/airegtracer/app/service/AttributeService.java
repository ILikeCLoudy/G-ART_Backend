package com.airegtracer.app.service;

import com.airegtracer.app.dto.AttributeDTO;
import com.airegtracer.app.entity.AttributeEntity;
import com.airegtracer.app.repository.AttributeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @author SKAX
 * @version 1.0
 * @className : AttributeService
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
@Service
@RequiredArgsConstructor
public class AttributeService {

    private final AttributeRepository attributeRepo;

    /** 여러 속성 추가 (프론트에서 배열로 보내는 경우) */
    @Transactional
    public void addAttributes(List<AttributeDTO.Create> attributes) {

        for (AttributeDTO.Create attr : attributes) {

            // 1) 컬럼명 유효성 검사
            String column = attr.name();
            if (!column.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
                throw new IllegalArgumentException("잘못된 속성명: " + column);
            }

            // 2) 이미 DB에 등록된 속성인지 확인
            if (attributeRepo.existsByName(column)) {
                continue; // 이미 추가된 속성이면 skip
            }

            // 3) 메타데이터 저장
            attributeRepo.save(
                    AttributeEntity.builder()
                            .name(column)
                            .label(attr.label())
                            .build()
            );
        }
    }

    /** 속성 목록 전체 조회 */
    public List<AttributeDTO.Response> list() {
        return attributeRepo.findAll().stream()
                .map(AttributeDTO.Response::from)
                .toList();
    }
}


