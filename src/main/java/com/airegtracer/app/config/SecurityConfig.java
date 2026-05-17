package com.airegtracer.app.config;

import com.airegtracer.app.jwt.JwtAuthenticationFilter;
import com.airegtracer.app.jwt.JwtTokenProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 *
 * @className : SecurityConfig
 * @description : Spring Security 설정 클래스 - JWT 인증 및 권한 관리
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
 *   2025-12-02    wjddu        CORS 설정 추가
 *   2025-12-10    wjddu        Admin/Public endpoint 권한 분리
 *   2025-12-15    wjddu        JWT 필터 적용 및 ROLE 기반 권한 체계 정리
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Configuration
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;

    public SecurityConfig(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .formLogin(login -> login.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/**").permitAll()
                        // Authentication endpoints - MUST be before /admin/** and /api/admin/**
                        .requestMatchers("/login", "/admin/login").permitAll()
                        .requestMatchers("/signup", "/admin/signup").permitAll()
                        .requestMatchers("/refresh", "/validate").permitAll()
                        .requestMatchers("/api/login", "/api/admin/login").permitAll()
                        .requestMatchers("/api/signup", "/api/admin/signup").permitAll()
                        .requestMatchers("/api/refresh", "/api/validate").permitAll()
                        .requestMatchers("/", "/css/**", "/js/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/countries/**", "/api/products/**").permitAll()
                        // Admin endpoints - MUST be after login/signup endpoints
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/countries/**", "/api/products/**").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/countries/**", "/api/products/**").hasRole("ADMIN")
                        .anyRequest().permitAll()
                )
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtTokenProvider),
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
