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
 * @className : CountryEntity
 * @description : 국가 정보를 저장하는 엔티티 클래스
 *
 * @modification : 2025-11-06(wjddu) 최초생성
 *                2025-12-05(wjddu) 간소화 - 불필요한 필드 제거
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        - age 필드 제거
 *                              - country, code만 유지
 *                              - AffectedProduct 연관관계 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "country", indexes = {
    @Index(name = "idx_country_code", columnList = "code")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(of = "id")
public class CountryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 국가명 (UNIQUE)
     *
     * 예시: "Australia", "Taiwan", "South Korea"
     */
    @Column(name = "country", unique = true, nullable = false, length = 56)
    private String country;

    /**
     * 국가 코드 (ISO 3166-1 alpha-2)
     *
     * 예시: "AU", "TW", "KR"
     */
    @Column(name = "code", nullable = false, length = 2)
    private String code;

    /**
     * 이 국가에 속하는 규제들 (OneToMany)
     */
    @OneToMany(mappedBy = "country", fetch = FetchType.LAZY)
    @Builder.Default
    @JsonIgnore
    private List<RegulationEntity> regulations = new ArrayList<>();

    /**
     * 이 국가의 영향 받는 제품들 (OneToMany)
     */
    @OneToMany(mappedBy = "country", fetch = FetchType.LAZY)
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
     * 정적 팩토리 메서드
     *
     * @param country 국가명
     * @param code 국가 코드
     * @return CountryEntity
     */
    public static CountryEntity create(String country, String code) {
        return CountryEntity.builder()
                .country(country.trim())
                .code(code.toUpperCase().trim())
                .build();
    }

    /**
     * 나라별 제품별 판매되는 제품들
     */
    @OneToMany(mappedBy = "country", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductEntity> products = new ArrayList<>();

    /**
     * 국가명 수정 메서드
     *
     * @param country 새 국가명
     */
    public void updateCountry(String country) {
        this.country = country.trim();
    }

    /**
     * 국가 코드 수정 메서드
     *
     * @param code 새 국가 코드
     */
    public void updateCode(String code) {
        this.code = code.toUpperCase().trim();
    }
}
