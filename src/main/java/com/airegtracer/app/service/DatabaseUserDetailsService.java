package com.airegtracer.app.service;

import com.airegtracer.app.entity.UserEntity;
import com.airegtracer.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 *
 * @className : DatabaseUserDetailsService
 * @description : Spring Security UserDetailsService 구현체 - DB 기반 사용자 인증
 *
 * @modification : 2025-12-15(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-12-15
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-18    wjddu        Initial creation
 *   2025-12-15    wjddu        Auth Logic에 따른 UserDetailsService 분리
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Service
@RequiredArgsConstructor
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserEntity user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        return new User(
                user.getUsername(),
                user.getPassword(),
                List.of(new SimpleGrantedAuthority(user.getRole()))
        );
    }
}
