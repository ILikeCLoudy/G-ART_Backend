package com.airegtracer.app.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * @className : RedisStreamConsumerService
 * @description : Redis Stream을 통해 규제 데이터를 실시간으로 소비하는 Service
 *
 *                FastAPI → Redis Stream (XADD monitoring_result_stream)
 *                         ↓
 *                Spring Boot Consumer Group (실시간 처리)
 *                         ↓
 *                RedisRegulationConsumerService (기존 로직 재사용)
 *
 * @author wjddu
 * @Date 2025-12-10
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-10    wjddu        최초생성 - Redis Stream 기반 실시간 처리
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisStreamConsumerService implements StreamListener<String, MapRecord<String, String, String>> {

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisRegulationConsumerService regulationConsumerService;
    private final ObjectMapper objectMapper;

    @Value("${app.redis.stream.consumer-group}")
    private String consumerGroup;

    /**
     * Redis Stream 메시지 수신 핸들러
     *
     * FastAPI가 XADD로 발행한 메시지를 실시간으로 수신
     *
     * 메시지 구조 (옵션 A - Key 참조 방식):
     * {
     *   "key": "monitoring:Australia:tobacco",
     *   "country": "Australia",
     *   "category": "tobacco"
     * }
     *
     * 또는 (옵션 B - 데이터 직접 포함):
     * {
     *   "country": "Australia",
     *   "category": "tobacco",
     *   "data": "[{...규제 데이터...}]"
     * }
     *
     * @param message Stream 메시지 (MapRecord)
     */
    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        RecordId recordId = message.getId();
        Map<String, String> messageBody = message.getValue();

        log.info("Received Redis Stream message: ID={}, Body={}", recordId, messageBody);

        try {
            // 옵션 A: Key 참조 방식 (FastAPI가 기존 SET도 유지하는 경우)
            if (messageBody.containsKey("key")) {
                String redisKey = messageBody.get("key");
                log.info("Processing Redis key from Stream: {}", redisKey);

                // 기존 RedisRegulationConsumerService 재사용
                boolean success = regulationConsumerService.consumeAndSave(redisKey);

                if (success) {
                    log.info("Successfully processed message from Stream: ID={}, key={}", recordId, redisKey);
                } else {
                    log.warn("Failed to process message from Stream: ID={}, key={}", recordId, redisKey);
                }
            }
            // 옵션 B: 데이터 직접 포함 방식 (FastAPI 실제 형식)
            else if (messageBody.containsKey("data")) {
                String jsonData = messageBody.get("data");

                log.info("Processing inline data from Stream (FastAPI format)");

                // JSON 파싱하여 country, category 추출
                Map<String, Object> dataMap = objectMapper.readValue(jsonData, new TypeReference<Map<String, Object>>() {});
                String country = (String) dataMap.get("country");
                String category = (String) dataMap.get("product_category");

                log.info("Parsed data: country={}, category={}", country, category);

                // List<Map>으로 감싸서 기존 형식에 맞춤
                List<Map<String, Object>> dataList = List.of(dataMap);
                String listJson = objectMapper.writeValueAsString(dataList);

                // 임시 Redis 키 생성하여 기존 로직 재사용
                String tempKey = "monitoring:" + country + ":" + category;
                redisTemplate.opsForValue().set(tempKey, listJson);

                log.info("Created temp Redis key: {}", tempKey);

                boolean success = regulationConsumerService.consumeAndSave(tempKey);

                if (success) {
                    log.info("Successfully processed inline data from Stream: ID={}, country={}, category={}",
                            recordId, country, category);
                } else {
                    log.warn("Failed to process inline data from Stream: ID={}, country={}, category={}",
                            recordId, country, category);
                }
            } else {
                log.error("Invalid Stream message format: {}", messageBody);
            }

            // ACK 처리는 StreamMessageListenerContainer가 자동 처리

        } catch (Exception e) {
            log.error("Error processing Stream message: ID={}, error={}", recordId, e.getMessage(), e);
            // 예외 발생 시 ACK 안 됨 → Pending Entries List에 남음 → 재처리 가능
        }
    }

    /**
     * Stream Consumer 상태 확인
     *
     * @return Consumer Group 정보
     */
    public String getConsumerInfo() {
        return String.format("Consumer Group: %s, Status: Active", consumerGroup);
    }
}
