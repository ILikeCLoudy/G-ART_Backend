package com.airegtracer.app.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 *
 * @className : CorsConfig
 * @description : Cors를 관리하는 Config클래스
 *
 * @modification : 2025-11-04(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-04
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 *   2025-11-14        이정엽              CORS 대상 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(
                        // Local development
                        "http://localhost:3000", "http://127.0.0.1:3000",    // React/Next.js/Grafana (추후 추가)
                        "http://localhost:5173", "http://127.0.0.1:5173",    // Vite (Frontend)
                        "http://localhost:8085", "http://127.0.0.1:8085",
                        // Production
                        "https://grit.skala25a.project.skala-ai.com",
                        "http://grit.skala25a.project.skala-ai.com"
                        // "https://grafana.skala25a.project.skala-ai.com"   // Grafana Production (추후 추가)
                )
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .exposedHeaders("Authorization","Location","Content-Disposition")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
