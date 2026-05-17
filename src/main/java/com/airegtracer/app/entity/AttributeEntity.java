package com.airegtracer.app.entity;

/**
 * @author SKAX
 * @version 1.0
 * @className : AttributeEntity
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

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "attribute_meta")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class AttributeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 실제 product 테이블에 추가될 컬럼명
    @Column(nullable = false, unique = true)
    private String name;

    // 프론트에서 표시할 라벨명
    @Column(nullable = false)
    private String label;
}
