package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * @author SKAX
 * @version 1.0
 * @className : StrategyDocument
 * @description : 대응전략 pdf Description 명시한다.
 * @modification : 25. 12. 15.(SKAX) 최초생성
 * @Date 25. 12. 15.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Entity
@Table(name = "strategy_documents")
@Getter
@Setter
@NoArgsConstructor
public class StrategyDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    @Column(nullable = false)
    private String embeddingStatus; // PENDING, SUCCESS, FAILED

    @Column
    private String embeddingMessage;

    @PrePersist
    protected void onCreate() {
        uploadedAt = LocalDateTime.now();
        embeddingStatus = "PENDING";
    }
}