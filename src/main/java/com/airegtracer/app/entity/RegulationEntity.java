package com.airegtracer.app.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @className : RegulationEntity
 * @description : 규제 정보를 저장하는 엔티티 클래스
 *
 * @modification : 2025-11-11(wjddu) 최초생성
 *                2025-12-05(wjddu) 프로젝트 재설계 - 필드 변경
 *
 * @author wjddu
 * @Date 2025-11-11
 * @version 2.1
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        - ProductCategory 연결 추가
 *                              - title, original, translation 필드 추가
 *                              - summary 필드 제거 (title로 대체)
 *                              - lastUpdate 필드 추가 (LocalDate 타입)
 *                              - ManyToMany products 제거
 *                              - AffectedProduct OneToMany 연결 추가
 *   2025-12-08    wjddu        - 사용하지 않는 컬럼 7개 삭제
 *                              - tax, tariff, impact_level, strategy, url,
 *                                published_at, effective_at 제거
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "regulation", indexes = {
    @Index(name = "idx_regulation_country_date", columnList = "country_id,last_update"),
    @Index(name = "idx_regulation_date", columnList = "last_update"),
    @Index(name = "idx_regulation_category", columnList = "category_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(of = "id")
public class RegulationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 관련 국가 (ManyToOne)
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    @JsonIgnore
    private CountryEntity country;

    /**
     * 관련 제품 카테고리 (ManyToOne)
     *
     * 범용 규제 모니터링 플랫폼으로 확장
     * - 담배: 연초, 궐련형, 전자담배
     * - 주류: 소주, 위스키, 맥주
     * - 제과: 초콜릿, 캔디, 스낵
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    @JsonIgnore
    private ProductCategoryEntity category;

    /**
     * AI 생성 요약 제목
     *
     * 예시: "호주 담배 세금 인상 법안 발의"
     * FastAPI에서 전달된 AI 생성 결과
     */
    @Column(name = "title", columnDefinition = "TEXT", nullable = false)
    private String title;

    /**
     * 규제 원문
     *
     * FastAPI에서 전달된 원문 그대로 저장
     * TEXT 타입으로 길이 제한 없음
     */
    @Column(name = "original", columnDefinition = "TEXT", nullable = false)
    private String original;

    /**
     * 국문 번역본
     *
     * FastAPI에서 전달된 번역문
     * TEXT 타입으로 길이 제한 없음
     */
    @Column(name = "translation", columnDefinition = "TEXT", nullable = false)
    private String translation;

    /**
     * 마지막 업데이트 날짜 (yyyy-MM-dd)
     *
     * Redis modified=1인 경우만 저장
     * LocalDate 타입 (시분초 제거)
     */
    @Column(name = "last_update", nullable = false)
    private LocalDate lastUpdate;

    /**
     * 영향 받는 제품들 (OneToMany)
     *
     * Regulation 1개 → 여러 AffectedProduct
     * Cascade: 규제 삭제 시 영향 받는 제품도 삭제
     */
    @OneToMany(mappedBy = "regulation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    @JsonIgnore
    private List<AffectedProductEntity> affectedProducts = new ArrayList<>();

    /**
     * 행 생성 일자 (DB 저장 시점)
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    @JsonIgnore
    private LocalDateTime createdAt;

    /**
     * 연관관계 편의 메서드 - AffectedProduct 추가
     *
     * @param product 영향 받는 제품
     */
    public void addAffectedProduct(AffectedProductEntity product) {
        this.affectedProducts.add(product);
    }

    /**
     * 정적 팩토리 메서드 - Redis 데이터로부터 생성
     *
     * @param country 국가
     * @param category 카테고리
     * @param title AI 생성 제목
     * @param original 원문
     * @param translation 번역문
     * @param lastUpdate 업데이트 날짜
     * @return RegulationEntity
     */
    public static RegulationEntity create(
            CountryEntity country,
            ProductCategoryEntity category,
            String title,
            String original,
            String translation,
            LocalDate lastUpdate) {

        return RegulationEntity.builder()
                .country(country)
                .category(category)
                .title(title)
                .original(original)
                .translation(translation)
                .lastUpdate(lastUpdate)
                .build();
    }
}
