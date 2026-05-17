package com.airegtracer.app.entity;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @className : MonitoringCountryCategoryEntity
 * @description : 국가 × 제품 카테고리 모니터링 매핑 테이블
 *
 *                Dashboard에 표시할 국가 × 카테고리 조합을 관리하는 Whitelist 테이블
 *                이 테이블에 등록된 조합만 모니터링 대상으로 간주
 *
 * @author SKAX
 * @Date 2025-12-09
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-09    SKAX         최초생성
 *   2025-12-12    wjddu        is_active, Auditing 추가 (Dashboard Whitelist용)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(
        name = "monitoring_country_category",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_monitoring_cc_country_category",
                        columnNames = {"country_id", "category_id"}
                )
        },
        indexes = {
                @Index(name = "idx_monitoring_cc_active", columnList = "is_active"),
                @Index(name = "idx_monitoring_cc_country", columnList = "country_id"),
                @Index(name = "idx_monitoring_cc_category", columnList = "category_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(of = "id")
public class MonitoringCountryCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 모니터링할 국가 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", foreignKey = @ForeignKey(name = "fk_monitoring_cc_country"))
    private CountryEntity country;

    /** 모니터링할 제품 카테고리 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", foreignKey = @ForeignKey(name = "fk_monitoring_cc_category"))
    private ProductCategoryEntity category;

    /**
     * 모니터링 활성화 여부
     *
     * - true: 활성 (Dashboard 표시)
     * - false: 비활성 (Dashboard 미표시, 삭제 대신 비활성화)
     */
    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    /**
     * 행 생성 일자
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 행 수정 일자
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** 이 국가×카테고리에 연결된 모니터링 소스들 */
    @OneToMany(
            mappedBy = "monitoringCountryCategory",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Builder.Default
    private List<MonitoringSourceEntity> sources = new ArrayList<>();

    /**
     * 정적 팩토리 메서드 - 활성 매핑 생성
     *
     * @param country 국가 엔티티
     * @param category 카테고리 엔티티
     * @return MonitoringCountryCategoryEntity
     */
    public static MonitoringCountryCategoryEntity create(CountryEntity country, ProductCategoryEntity category) {
        return MonitoringCountryCategoryEntity.builder()
                .country(country)
                .category(category)
                .isActive(true)
                .build();
    }

    /**
     * 모니터링 활성화
     */
    public void activate() {
        this.isActive = true;
    }

    /**
     * 모니터링 비활성화
     */
    public void deactivate() {
        this.isActive = false;
    }

    /**
     * 활성화 상태 토글
     */
    public void toggleActive() {
        this.isActive = !this.isActive;
    }

    // 편의 메서드 (양방향 연관관계 관리용)
    public void addSource(MonitoringSourceEntity source) {
        sources.add(source);
        source.setMonitoringCountryCategory(this);
    }

    public void removeSource(MonitoringSourceEntity source) {
        sources.remove(source);
        source.setMonitoringCountryCategory(null);
    }
}