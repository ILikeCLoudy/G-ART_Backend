package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 *
 * @className : ProductAttributeEntity
 * @description : 동적 제품 속성 저장용 엔티티 (product_attribute 테이블)
 *
 * @modification : 2025-12-13(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-13
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-13    wjddu        Initial creation
 *   2025-12-14    wjddu        인덱스 추가 (product_id, name)
 *   2026-05-21    refactor     name 컬럼 → attribute_meta_id FK로 교체
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "product_attribute",
        indexes = {
                @Index(name = "idx_product_attribute_product", columnList = "product_id"),
                @Index(name = "idx_product_attribute_meta", columnList = "attribute_meta_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ProductAttributeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attribute_meta_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_product_attribute_meta"))
    private AttributeEntity attributeMeta;

    @Column(name = "value", columnDefinition = "TEXT")
    private String value;
}
