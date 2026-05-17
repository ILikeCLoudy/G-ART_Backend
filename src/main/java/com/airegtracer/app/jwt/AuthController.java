package com.airegtracer.app.jwt;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import com.airegtracer.app.entity.UserEntity;
import com.airegtracer.app.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/**
 *
 * @className : AuthController
 * @description : 인증 컨트롤러 - JWT 토큰 발급 및 검증 API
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
 *   2025-12-05    wjddu        회원가입 API 추가
 *   2025-12-08    wjddu        토큰 검증 API 추가
 *   2025-12-16    wjddu        OpenAPI 문서화 보강
 *
 * Copyright (C) by GRIT All right reserved.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "인증 API - JWT 토큰 발급 및 검증")
public class AuthController {

    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    /**
     * 로그인 API - JWT 발급
     */
    @Operation(
        summary = "로그인",
        description = "사용자 인증을 수행하고 JWT 토큰을 발급합니다.\n\n" +
                      "**요청 정보:**\n" +
                      "- username: 사용자 아이디\n" +
                      "- password: 비밀번호\n\n" +
                      "**응답 정보:**\n" +
                      "- token: JWT 액세스 토큰\n" +
                      "- type: 토큰 타입 (Bearer)\n" +
                      "- username: 인증된 사용자 아이디"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "로그인 성공 - JWT 토큰 발급",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = LoginResponse.class),
                examples = @ExampleObject(
                    value = """
                    {
                      "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                      "type": "Bearer",
                      "username": "admin"
                    }
                    """
                )
            )
        ),
        @ApiResponse(
            responseCode = "401",
            description = "인증 실패 - 잘못된 사용자명 또는 비밀번호",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                    {
                      "token": null,
                      "type": null,
                      "username": "Invalid credentials"
                    }
                    """
                )
            )
        )
    })
    @PostMapping({"/login", "/admin/login"})
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {

        try {
            log.info("Login attempt: username={}", request.getUsername());
            UserDetails userDetails = userDetailsService.loadUserByUsername(request.getUsername());

            if (!passwordEncoder.matches(request.getPassword(), userDetails.getPassword())) {
                log.warn("Login failed (invalid password) for username={}", request.getUsername());
                throw new BadCredentialsException("Invalid password");
            }

            String username = userDetails.getUsername();
            String role = userDetails.getAuthorities().iterator().next().getAuthority();

            String token = jwtTokenProvider.createToken(username, role);

            log.info("Login success: username={}, role={}", username, role);
            return ResponseEntity.ok(new LoginResponse(token, "Bearer", username));

        } catch (Exception e) {
            log.warn("Login failed for username={}, reason={}", request.getUsername(), e.getMessage());
            return ResponseEntity.status(401)
                    .body(new LoginResponse(null, null, "Invalid credentials"));
        }
    }

    /**
     * 회원가입 - 중복 username 시 409 반환, 성공 시 가입 완료 응답
     */
    @PostMapping({"/signup", "/admin/signup"})
    public ResponseEntity<SignupResponse> signup(@RequestBody LoginRequest request) {
        log.info("Signup attempt: username={}", request.getUsername());
        if (request.getUsername() == null || request.getUsername().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            log.warn("Signup failed: missing username or password");
            return ResponseEntity.badRequest().body(new SignupResponse("username and password are required", null));
        }

        if (userRepository.existsByUsername(request.getUsername())) {
            log.warn("Signup failed: username already exists. username={}", request.getUsername());
            return ResponseEntity.status(409)
                    .body(new SignupResponse("username already exists", request.getUsername()));
        }

        UserEntity newUser = new UserEntity();
        newUser.setUsername(request.getUsername());
        newUser.setPassword(passwordEncoder.encode(request.getPassword()));
        newUser.setRole("ROLE_ADMIN");
        userRepository.save(newUser);

        log.info("Signup success: username={}", request.getUsername());
        return ResponseEntity.ok(new SignupResponse("signup success", request.getUsername()));
    }

    /**
     * 토큰 갱신
     */
    @Operation(
        summary = "토큰 갱신",
        description = "기존 JWT 토큰을 사용하여 새로운 토큰을 발급받습니다.\n\n" +
                      "**요청 헤더:**\n" +
                      "- Authorization: Bearer {token}\n\n" +
                      "**응답 정보:**\n" +
                      "- token: 갱신된 JWT 액세스 토큰\n" +
                      "- type: 토큰 타입 (Bearer)\n" +
                      "- username: 사용자 아이디"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "토큰 갱신 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = LoginResponse.class),
                examples = @ExampleObject(
                    value = """
                    {
                      "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                      "type": "Bearer",
                      "username": "admin"
                    }
                    """
                )
            )
        ),
        @ApiResponse(
            responseCode = "401",
            description = "유효하지 않은 토큰",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                    {
                      "token": null,
                      "type": null,
                      "username": "Invalid token"
                    }
                    """
                )
            )
        )
    })
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshToken(
        @Parameter(description = "Bearer 토큰", required = true, example = "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
        @RequestHeader("Authorization") String bearerToken
    ) {

        String token = jwtTokenProvider.resolveToken(bearerToken);

        if (token == null || !jwtTokenProvider.validateToken(token)) {
            return ResponseEntity.status(401)
                    .body(new LoginResponse(null, null, "Invalid token"));
        }

        String username = jwtTokenProvider.getUsername(token);
        String newToken = jwtTokenProvider.createToken(username, "ROLE_ADMIN");

        return ResponseEntity.ok(new LoginResponse(newToken, "Bearer", username));
    }

    /**
     * 토큰 검증
     */
    @Operation(
        summary = "토큰 검증",
        description = "JWT 토큰의 유효성을 검증합니다.\n\n" +
                      "**요청 헤더:**\n" +
                      "- Authorization: Bearer {token}\n\n" +
                      "**응답 정보:**\n" +
                      "- valid: 토큰 유효성 여부 (true/false)\n" +
                      "- username: 사용자 아이디 (유효한 경우)\n" +
                      "- role: 사용자 권한 (유효한 경우)"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "유효한 토큰",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ValidateResponse.class),
                examples = @ExampleObject(
                    value = """
                    {
                      "valid": true,
                      "username": "admin",
                      "role": "ROLE_ADMIN"
                    }
                    """
                )
            )
        ),
        @ApiResponse(
            responseCode = "401",
            description = "유효하지 않은 토큰",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                    {
                      "valid": false,
                      "username": null,
                      "role": null
                    }
                    """
                )
            )
        )
    })
    @GetMapping("/validate")
    public ResponseEntity<ValidateResponse> validateToken(
        @Parameter(description = "Bearer 토큰", required = true, example = "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
        @RequestHeader("Authorization") String bearerToken
    ) {
        String token = jwtTokenProvider.resolveToken(bearerToken);

        if (token != null && jwtTokenProvider.validateToken(token)) {
            String username = jwtTokenProvider.getUsername(token);
            return ResponseEntity.ok(new ValidateResponse(true, username, "ROLE_ADMIN"));
        }

        return ResponseEntity.status(401)
                .body(new ValidateResponse(false, null, null));
    }

    // ============================================
    // DTO 내부 static class
    // ============================================

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "로그인 요청 DTO")
    public static class LoginRequest {
        @Schema(description = "사용자 아이디", example = "admin", required = true)
        private String username;

        @Schema(description = "비밀번호", example = "password123", required = true)
        private String password;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "회원가입 응답 DTO")
    public static class SignupResponse {
        @Schema(description = "처리 결과 메시지", example = "signup success")
        private String message;

        @Schema(description = "생성된 사용자 이름", example = "admin01")
        private String username;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "로그인 응답 DTO")
    public static class LoginResponse {
        @Schema(description = "JWT 액세스 토큰", example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
        private String token;

        @Schema(description = "토큰 타입", example = "Bearer")
        private String type;

        @Schema(description = "사용자 아이디", example = "admin")
        private String username;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "토큰 검증 응답 DTO")
    public static class ValidateResponse {
        @Schema(description = "토큰 유효성 여부", example = "true")
        private boolean valid;

        @Schema(description = "사용자 아이디", example = "admin")
        private String username;

        @Schema(description = "사용자 권한", example = "ROLE_ADMIN")
        private String role;
    }
}
