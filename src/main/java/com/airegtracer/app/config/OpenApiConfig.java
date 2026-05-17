package com.airegtracer.app.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 *
 * @className : OpenApiConfig
 * @description : OpenAPI를 관리하는 클래스
 *
 * @modification : 2025-11-06(wjddu) 최초생성
 *                 2025-12-16(wjddu) JWT Bearer Authentication 추가
 *
 * @author wjddu
 * @Date 2025-11-06
 * @version 1.1
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 *   ----------▨▨▨▨--------▨▨▨▨▨▨----------
 *   2025-12-16  wjddu     JWT Bearer Authentication 추가 (Swagger UI 테스트용)
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        // Production Server
        Server prodServer = new Server();
        prodServer.setUrl("https://grit.skala25a.project.skala-ai.com");
        prodServer.setDescription("Production Server");

        // Local Development Server
        Server localServer = new Server();
        localServer.setUrl("http://localhost:8085");
        localServer.setDescription("Local Development Server");

        Contact contact = new Contact();
        contact.setName("Grit Team");
        contact.setEmail("grit@skala.com");

        Info info = new Info()
            .title("Grit API")
            .version("1.0.0")
            .description("Global Regulation Monitoring and Response Automation AI System for Tobacco Regulations")
            .contact(contact);

        // JWT Bearer Authentication Scheme
        String securitySchemeName = "bearerAuth";
        SecurityScheme securityScheme = new SecurityScheme()
            .name(securitySchemeName)
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description("JWT 토큰을 입력하세요. 로그인 API(/api/admin/login)로 토큰을 받을 수 있습니다.");

        SecurityRequirement securityRequirement = new SecurityRequirement()
            .addList(securitySchemeName);

        return new OpenAPI()
            .info(info)
            .servers(List.of(prodServer, localServer))
            .components(new Components().addSecuritySchemes(securitySchemeName, securityScheme))
            .addSecurityItem(securityRequirement);
    }
}
