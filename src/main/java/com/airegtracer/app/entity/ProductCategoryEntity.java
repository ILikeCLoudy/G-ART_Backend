package com.airegtracer.app.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @className : ProductCategoryEntity
 * @description : 제품 카테고리 엔티티
 *               회사 내 상품군 분류 (동적 생성)
 *               관리자 페이지에서 CRUD 관리
 *
 *               예시:
 *               - 담배 회사: 연초, 궐련형, 전자담배
 *               - 주류 회사: 소주, 위스키, 맥주
 *               - 제과 회사: 초콜릿, 캔디, 스낵
 *
 * @modification : 2025-12-05(wjddu) 최초생성 - 프로젝트 방향성 재설계
 *
 * @author wjddu
 * @Date 2025-12-05
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        범용 규제 모니터링 플랫폼으로 확장
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "product_category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(of = "id")
public class ProductCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 카테고리명 (UNIQUE)
     *
     * 예시: "연초", "궐련형", "전자담배", "소주", "위스키"
     */
    @Column(name = "product_category", unique = true, nullable = false, length = 100)
    private String productCategory;
    /**
     * 이 카테고리에 속하는 제품들
     */
    @OneToMany(mappedBy = "category", cascade = CascadeType.ALL)
    private List<ProductEntity> products = new ArrayList<>();

    /**
     * 이 카테고리에 속하는 규제들 (OneToMany)
     */
    @OneToMany(mappedBy = "category", fetch = FetchType.LAZY)
    @Builder.Default
    @JsonIgnore
    private List<RegulationEntity> regulations = new ArrayList<>();

    /**
     * 행 생성 일자 (DB 저장 시점)
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    @JsonIgnore
    private LocalDateTime createdAt;

    /**
     * 정적 팩토리 메서드
     *
     * @param productCategory 카테고리명
     * @return ProductCategoryEntity
     */
    public static ProductCategoryEntity create(String productCategory) {
        return ProductCategoryEntity.builder()
                .productCategory(productCategory.trim())
                .build();
    }

    /**
     * 카테고리명 수정 메서드
     *
     * @param productCategory 새 카테고리명
     */
    public void updateProductCategory(String productCategory) {
        this.productCategory = productCategory.trim();
    }

}
