package com.airegtracer.app.controller;

import com.airegtracer.app.dto.StrategyUploadResponse;
import com.airegtracer.app.service.StrategyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * @author SKAX
 * @version 1.0
 * @className : StrategyController
 * @description : 대응 전략 문서 관리 컨트롤러
 * @modification : 25. 12. 15.(SKAX) 최초생성
 * @Date 25. 12. 15.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@RestController
@RequestMapping("/api/admin/strategies")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Strategy Management", description = "대응 전략 문서 관리 API")
public class StrategyController {

    private final StrategyService strategyService;

    /**
     * 전략 문서 업로드 (RDB 메타데이터 저장 + FastAPI 임베딩 전송)
     * POST /api/admin/strategies/upload
     *
     * 동작 흐름:
     * 1. PDF 파일 검증 (PDF 형식, 50MB 이하)
     * 2. RDB에 메타데이터 저장 (title, uploadedAt, embeddingStatus)
     * 3. FastAPI POST /api/v1/embedding/strategy 비동기 호출
     * 4. FastAPI에서 임베딩 처리 후 MongoDB StrategyReference 컬렉션에 저장
     * 5. 실제 파일은 로컬 저장 없이 FastAPI로만 전송
     *
     * @param file PDF 파일 (필수, 최대 50MB)
     * @param title 문서 제목 (필수)
     * @return StrategyUploadResponse (id, title, uploadedAt, embeddingStatus)
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "전략 문서 업로드",
            description = "전략 PDF 파일을 업로드하여 FastAPI로 전송하고 임베딩 처리합니다.\n\n" +
                    "**동작 흐름:**\n" +
                    "1. PDF 파일 검증 (형식, 크기)\n" +
                    "2. RDB에 메타데이터 저장 (title, uploadedAt, embeddingStatus='PENDING')\n" +
                    "3. FastAPI POST /api/v1/embedding/strategy 비동기 호출\n" +
                    "4. FastAPI에서 임베딩 처리 후 MongoDB에 저장\n" +
                    "5. 임베딩 완료 시 embeddingStatus='SUCCESS'로 업데이트\n\n" +
                    "**제약사항:**\n" +
                    "- 파일 형식: PDF만 허용\n" +
                    "- 파일 크기: 최대 50MB\n" +
                    "- 실제 파일은 로컬에 저장되지 않음 (FastAPI에만 전송)\n\n" +
                    "**참고:**\n" +
                    "- 임베딩은 비동기로 처리되므로 즉시 완료되지 않을 수 있습니다.\n" +
                    "- embeddingStatus를 확인하여 처리 상태를 모니터링할 수 있습니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "업로드 성공 - 메타데이터 저장 완료 및 임베딩 처리 시작",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = StrategyUploadResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "잘못된 요청\n" +
                            "- 파일이 비어있음\n" +
                            "- PDF 파일이 아님\n" +
                            "- 파일 크기가 50MB 초과\n" +
                            "- 제목이 비어있음",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류\n" +
                            "- DB 저장 실패\n" +
                            "- FastAPI 통신 오류 (비동기 처리 중 발생 가능)",
                    content = @Content(mediaType = "application/json")
            )
    })
    public ResponseEntity<?> uploadStrategy(
            @Parameter(
                    description = "업로드할 PDF 파일 (최대 50MB)",
                    required = true,
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE)
            )
            @RequestParam("file") MultipartFile file,

            @Parameter(
                    description = "문서 제목 (예: 2025 FDA 규제 대응 전략)",
                    required = true,
                    example = "2025 FDA 규제 대응 전략"
            )
            @RequestParam("title") String title) {
        try {
            if (title == null || title.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "제목을 입력해주세요."));
            }

            StrategyUploadResponse response = strategyService.uploadStrategy(file, title);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            log.warn("전략 문서 업로드 실패 - 잘못된 요청: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            log.error("전략 문서 업로드 실패 - 서버 오류", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "업로드 중 오류가 발생했습니다."));
        }
    }

    /**
     * 전략 문서 목록 조회
     * GET /api/admin/strategies
     *
     * 동작:
     * - RDB에서 전략 문서 메타데이터 목록 조회
     * - 업로드 날짜 기준 내림차순 정렬
     * - embeddingStatus를 통해 임베딩 처리 상태 확인 가능
     *
     * @return List<StrategyUploadResponse> 전략 문서 목록
     */
    @GetMapping
    @Operation(
            summary = "전략 문서 목록 조회",
            description = "업로드된 전략 문서 메타데이터 목록을 조회합니다.\n\n" +
                    "**동작:**\n" +
                    "- RDB에서 전략 문서 메타데이터 조회\n" +
                    "- 업로드 날짜 기준 내림차순 정렬 (최신순)\n\n" +
                    "**응답 필드:**\n" +
                    "- id: 문서 ID\n" +
                    "- title: 문서 제목\n" +
                    "- uploadedAt: 업로드 일시\n" +
                    "- embeddingStatus: 임베딩 처리 상태 (PENDING, SUCCESS, FAILED)"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "조회 성공",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = StrategyUploadResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류 - DB 조회 실패",
                    content = @Content(mediaType = "application/json")
            )
    })
    public ResponseEntity<List<StrategyUploadResponse>> getAllStrategies() {
        try {
            List<StrategyUploadResponse> strategies = strategyService.getAllStrategies();
            return ResponseEntity.ok(strategies);
        } catch (Exception e) {
            log.error("전략 문서 목록 조회 실패", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 전략 문서 삭제
     * DELETE /api/admin/strategies/{id}
     *
     * 동작:
     * 1. RDB에서 해당 ID의 메타데이터 조회
     * 2. 메타데이터 삭제
     * 3. FastAPI/MongoDB의 벡터 데이터는 별도로 삭제 필요 (TODO)
     *
     * @param id 삭제할 문서 ID
     * @return 성공 메시지
     */
    @DeleteMapping("/{id}")
    @Operation(
            summary = "전략 문서 삭제",
            description = "전략 문서 메타데이터를 삭제합니다.\n\n" +
                    "**동작:**\n" +
                    "1. RDB에서 해당 ID의 메타데이터 조회\n" +
                    "2. 메타데이터 삭제\n\n" +
                    "**주의:**\n" +
                    "- 현재는 RDB 메타데이터만 삭제됨\n" +
                    "- FastAPI/MongoDB의 벡터 데이터는 별도로 삭제 필요 (향후 구현 예정)\n\n" +
                    "**TODO:**\n" +
                    "- FastAPI DELETE /api/v1/embedding/strategy/{id} 호출 추가"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "삭제 성공",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = "{\"message\": \"삭제되었습니다.\"}")
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "잘못된 요청 - 존재하지 않는 문서 ID",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류 - DB 삭제 실패",
                    content = @Content(mediaType = "application/json")
            )
    })
    public ResponseEntity<?> deleteStrategy(
            @Parameter(
                    description = "삭제할 문서 ID",
                    required = true,
                    example = "1"
            )
            @PathVariable Long id) {
        try {
            strategyService.deleteStrategy(id);
            return ResponseEntity.ok(Map.of("message", "삭제되었습니다."));
        } catch (IllegalArgumentException e) {
            log.warn("전략 문서 삭제 실패 - 잘못된 요청: id={}, message={}", id, e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            log.error("전략 문서 삭제 실패 - 서버 오류: id={}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "삭제 중 오류가 발생했습니다."));
        }
    }
}