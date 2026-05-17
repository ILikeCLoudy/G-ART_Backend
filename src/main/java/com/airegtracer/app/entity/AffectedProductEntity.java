package com.airegtracer.app.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 *
 * @className : AffectedProductEntity
 * @description : 영향 받는 제품 엔티티
 *               규제 변경으로 영향 받는 구체적인 제품 목록
 *               Redis에서 modified=1인 데이터만 저장
 *
 *               데이터 출처: FastAPI → Redis → Spring Boot → MariaDB
 *
 *               Product vs AffectedProduct:
 *               - Product: 제품 마스터 데이터 (정적, 향후 확장 대비)
 *               - AffectedProduct: 규제 영향 데이터 (동적, 실제 사용)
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
@Table(name = "affected_product", indexes = {
    @Index(name = "idx_affected_product_regulation", columnList = "regulation_id"),
    @Index(name = "idx_affected_product_country", columnList = "country_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(of = "id")
public class AffectedProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 관련 규제 (ManyToOne)
     *
     * 1개 Regulation → 여러 AffectedProduct
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regulation_id", nullable = false)
    @JsonIgnore
    private RegulationEntity regulation;

    /**
     * 관련 국가 (ManyToOne)
     *
     * AffectedProduct는 특정 국가의 규제 영향을 나타냄
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id", nullable = false)
    @JsonIgnore
    private CountryEntity country;

    /**
     * 제품명
     *
     * 예시: "ESSE prime", "Marlboro Red", "Heineken Beer"
     */
    @Column(name = "name", nullable = false, length = 50)
    private String name;

    /**
     * 규제 변경 전 가격
     *
     * 형식: "2000KRW", "15USD", "5000JPY"
     * - String 저장 (현재는 Parsing 불필요)
     * - 향후 확장 시 통화 분리 가능 (BigDecimal + Currency)
     */
    @Column(name = "before_price", length = 25)
    private String beforePrice;

    /**
     * 규제 변경 후 가격
     *
     * 형식: "5000KRW", "20USD", "7000JPY"
     */
    @Column(name = "after_price", length = 25)
    private String afterPrice;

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
     * @param regulation 관련 규제
     * @param country 관련 국가
     * @param name 제품명
     * @param beforePrice 변경 전 가격
     * @param afterPrice 변경 후 가격
     * @return AffectedProductEntity
     */
    public static AffectedProductEntity create(
            RegulationEntity regulation,
            CountryEntity country,
            String name,
            String beforePrice,
            String afterPrice) {

        return AffectedProductEntity.builder()
                .regulation(regulation)
                .country(country)
                .name(name.trim())
                .beforePrice(beforePrice)
                .afterPrice(afterPrice)
                .build();
    }

    /**
     * ProductCategory는 regulation.category로 간접 참조
     * - 외래키 연결 없음
     * - regulation을 통해 카테고리 접근
     *
     * 예시:
     * AffectedProduct → Regulation → ProductCategory
     */
}
