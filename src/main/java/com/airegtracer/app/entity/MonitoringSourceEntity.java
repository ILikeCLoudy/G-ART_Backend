package com.airegtracer.app.entity;
import jakarta.persistence.*;
import lombok.*;
/**
 * @author SKAX
 * @version 1.0
 * @className : MonitoringSourceEntity
 * @description :  Description 명시한다.
 * @modification : 25. 12. 9.(SKAX) 최초생성
 * @Date 25. 12. 9.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Entity
@Table(name = "monitoring_source")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonitoringSourceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 어떤 국가×카테고리 조합에 속한 소스인지 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "monitoring_cc_id")
    private MonitoringCountryCategoryEntity monitoringCountryCategory;

    /** 소스 타입: URL / PDF */
    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private MonitoringSourceType type;

    /** 화면에 표시할 이름 (예: '법제처 가열형', '후생노동성') */
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /** 실제 값: URL 또는 PDF 파일명 */
    @Column(name = "value", nullable = false, length = 500)
    private String value;
}