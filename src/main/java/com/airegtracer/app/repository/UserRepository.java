package com.airegtracer.app.repository;

import com.airegtracer.app.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 *
 * @className : UserRepository
 * @description : 사용자 정보 Repository - JWT 인증용 사용자 조회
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
 *
 * Copyright (C) by GRIT All right reserved.
 */
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByUsername(String username);
    boolean existsByUsername(String username);
}
