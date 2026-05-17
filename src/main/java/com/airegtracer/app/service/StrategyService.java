package com.airegtracer.app.service;

import com.airegtracer.app.config.FastApiClient;
import com.airegtracer.app.dto.StrategyUploadResponse;
import com.airegtracer.app.entity.StrategyDocument;
import com.airegtracer.app.repository.StrategyDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * @author SKAX
 * @version 1.0
 * @className : StrategyService
 * @description : 대응전략 저장 로직 Description 명시한다.
 * @modification : 25. 12. 15.(SKAX) 최초생성
 * @Date 25. 12. 15.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class StrategyService {

    private final StrategyDocumentRepository repository;
    private final FastApiClient fastApiClient;

    /**
     * 전략 문서 업로드 (RDB 메타데이터 저장 + FastAPI 임베딩 전송)
     */
    public StrategyUploadResponse uploadStrategy(MultipartFile file, String title) {
        // 1. 파일 검증
        validateFile(file);

        // 2. DB에 메타데이터만 저장
        StrategyDocument document = new StrategyDocument();
        document.setTitle(title);
        document.setEmbeddingStatus("PENDING");
        document = repository.save(document);

        // 3. FastAPI로 임베딩 요청 (비동기)
        Long documentId = document.getId();
        CompletableFuture.runAsync(() -> sendToEmbeddingApi(documentId, file, title));

        // 4. 응답 반환
        return StrategyUploadResponse.from(document);
    }

    /**
     * 파일 검증
     */
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("파일이 비어있습니다.");
        }

        if (!"application/pdf".equals(file.getContentType())) {
            throw new IllegalArgumentException("PDF 파일만 업로드 가능합니다.");
        }

        // 최대 50MB 제한
        if (file.getSize() > 50 * 1024 * 1024) {
            throw new IllegalArgumentException("파일 크기는 50MB를 초과할 수 없습니다.");
        }
    }

    /**
     * FastAPI 임베딩 API 호출 (비동기)
     */
    private void sendToEmbeddingApi(Long documentId, MultipartFile file, String title) {
        try {
            log.info("임베딩 API 호출 시작: documentId={}, title={}", documentId, title);

            // FastApiClient를 통해 임베딩 요청
            fastApiClient.embedStrategyDocument(file, title);

            // 성공 상태 업데이트
            updateEmbeddingStatus(documentId, "SUCCESS", "임베딩 완료");
            log.info("임베딩 API 호출 성공: documentId={}", documentId);

        } catch (IOException e) {
            log.error("임베딩 API 호출 실패 (파일 읽기 오류): documentId={}", documentId, e);
            updateEmbeddingStatus(documentId, "FAILED", "파일 읽기 오류: " + e.getMessage());
        } catch (Exception e) {
            log.error("임베딩 API 호출 실패: documentId={}", documentId, e);
            updateEmbeddingStatus(documentId, "FAILED", "API 호출 오류: " + e.getMessage());
        }
    }

    /**
     * 임베딩 상태 업데이트 (새로운 트랜잭션)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateEmbeddingStatus(Long documentId, String status, String message) {
        repository.findById(documentId).ifPresent(doc -> {
            doc.setEmbeddingStatus(status);
            doc.setEmbeddingMessage(message);
            repository.save(doc);
        });
    }

    /**
     * 전략 문서 목록 조회
     */
    @Transactional(readOnly = true)
    public List<StrategyUploadResponse> getAllStrategies() {
        return repository.findAllByOrderByUploadedAtDesc().stream()
                .map(StrategyUploadResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 전략 문서 삭제
     */
    public void deleteStrategy(Long id) {
        StrategyDocument document = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("문서를 찾을 수 없습니다."));

        // DB에서 삭제 (파일은 FastAPI의 벡터DB에만 존재)
        repository.delete(document);

        log.info("전략 문서 삭제 완료: id={}, title={}", id, document.getTitle());
        // TODO: 필요시 FastAPI에 벡터DB 삭제 요청 추가
    }
}