package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 *
 * @className : UserEntity
 * @description : 사용자 정보 엔티티 (users 테이블) - JWT 인증용
 *
 * @modification : 2025-11-18(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-18
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-18    wjddu        Initial creation
 *   2025-12-01    wjddu        PrePersist 로직 추가 (createdAt, role 기본값)
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "username"))
@Getter
@Setter
@NoArgsConstructor
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 50)
    private String role = "ROLE_ADMIN";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (role == null || role.isBlank()) {
            role = "ROLE_ADMIN";
        }
    }
}
