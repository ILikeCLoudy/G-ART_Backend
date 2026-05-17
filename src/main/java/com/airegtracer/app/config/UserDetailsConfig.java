package com.airegtracer.app.config;

import com.airegtracer.app.entity.UserEntity;
import com.airegtracer.app.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * @author SKAX
 * @version 1.1
 * @className : userdetailservice 분리
 * @description :  Description 명시한다.
 * @modification : 25. 11. 18.(SKAX) 최초생성
 * @Date 25. 11. 18.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * 2025-12-15          wjdduq             Auth Logic에 따른 UserDetailsService 분리
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */

@Configuration
public class UserDetailsConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CommandLineRunner seedAdminUser(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (!userRepository.existsByUsername("admin")) {
                UserEntity admin = new UserEntity();
                admin.setUsername("admin");
                admin.setPassword(passwordEncoder.encode("1234"));
                admin.setRole("ROLE_ADMIN");
                userRepository.save(admin);
            }
        };
    }
}
