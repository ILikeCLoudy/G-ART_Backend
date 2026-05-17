package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * @className : AllowedCountryEntity
 * @description : 모니터링 허용 국가 화이트리스트 Entity
 *
 *                Redis 수신 데이터 검증용 화이트리스트
 *                이 테이블에 없는 국가는 Redis 데이터 수신 시 거부됨
 *
 * @author wjddu
 * @Date 2025-12-11
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-11    wjddu        최초생성 - Hard Validation 전략
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "allowed_country",
       indexes = @Index(name = "idx_allowed_country_name", columnList = "country_name"))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AllowedCountryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 허용된 국가명
     * Country 테이블의 country 컬럼과 매칭
     */
    @Column(name = "country_name", unique = true, nullable = false, length = 56)
    private String countryName;

    /**
     * 화이트리스트 추가 시점
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 생성 팩토리 메서드
     *
     * @param countryName 국가명
     * @return AllowedCountryEntity
     */
    public static AllowedCountryEntity create(String countryName) {
        return AllowedCountryEntity.builder()
                .countryName(countryName.trim())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
