package com.airegtracer.app.config;

import com.airegtracer.app.service.RedisStreamConsumerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.Subscription;

import java.time.Duration;

/**
 *
 * @className : RedisConfig
 * @description : Redis 연결 및 직렬화 설정 클래스
 *                + Redis Stream Consumer 설정
 *
 * @modification : 2025-11-07(wjddu) 최초생성
 * @modification : 2025-12-10(wjddu) Redis Stream Consumer 설정 추가
 *
 * @author wjddu
 * @Date 2025-11-07
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------  --------  ----------
 *   2025-12-10   wjddu     Redis Stream Consumer 설정 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */

@Slf4j
@Configuration
public class RedisConfig {

    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private int redisPort;

    @Value("${spring.data.redis.password}")
    private String redisPassword;

    @Value("${spring.data.redis.database:5}")
    private int redisDatabase;

    @Value("${app.redis.stream.name}")
    private String streamName;

    @Value("${app.redis.stream.consumer-group}")
    private String consumerGroup;

    @Value("${app.redis.stream.consumer-name}")
    private String consumerName;

    @Value("${app.redis.stream.batch-size:10}")
    private int batchSize;

    @Value("${app.redis.stream.poll-timeout-ms:5000}")
    private long pollTimeoutMs;

    /**
     * Redis 연결 팩토리 설정
     */
    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(redisHost);
        config.setPort(redisPort);
        config.setDatabase(redisDatabase);

        // 비밀번호가 있는 경우에만 설정
        if (redisPassword != null && !redisPassword.isEmpty()) {
            config.setPassword(redisPassword);
        }

        return new JedisConnectionFactory(config);
    }

    /**
     * RedisTemplate 설정 (JSON 직렬화)
     * - Key: String 직렬화
     * - Value: JSON 직렬화 (Jackson)
     * - 용도: DTO 객체 저장 (Dashboard 캐시 등)
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // ObjectMapper 설정 (LocalDateTime 지원)
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // JSON 직렬화 설정
        Jackson2JsonRedisSerializer<Object> serializer = new Jackson2JsonRedisSerializer<>(objectMapper, Object.class);

        // Key: String, Value: JSON
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(serializer);
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(serializer);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * StringRedisTemplate는 Spring Boot RedisAutoConfiguration이 자동 생성
     * - RedisAutoConfiguration에서 기본 제공하는 StringRedisTemplate 사용
     * - 별도로 Bean을 생성하지 않아도 됨
     * - 용도: monitoring:{country}:{category} 패턴 처리
     *   (예: monitoring:Australia:tobacco, monitoring:Taiwan:tobacco)
     */

    /**
     * Redis Stream Consumer Container 설정
     *
     * FastAPI가 발행한 Stream 메시지를 실시간으로 수신하는 컨테이너
     *
     * @param connectionFactory Redis 연결 팩토리
     * @param streamConsumerService Stream 메시지 핸들러
     * @return StreamMessageListenerContainer
     */
    @Bean
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>> streamMessageListenerContainer(
            RedisConnectionFactory connectionFactory,
            @Autowired RedisStreamConsumerService streamConsumerService) {

        log.info("Initializing Redis Stream Consumer Container...");
        log.info("Stream Name: {}, Consumer Group: {}, Consumer Name: {}", streamName, consumerGroup, consumerName);

        // Consumer Group 생성 (이미 존재하면 무시)
        try {
            redisTemplate(connectionFactory).opsForStream()
                    .createGroup(streamName, consumerGroup);
            log.info("Created Redis Stream Consumer Group: stream={}, group={}", streamName, consumerGroup);
        } catch (Exception e) {
            log.info("Consumer Group already exists or failed to create: {}", e.getMessage());
        }

        // StreamMessageListenerContainer 옵션 설정
        StreamMessageListenerContainer.StreamMessageListenerContainerOptions<String, MapRecord<String, String, String>> options =
                StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                        .builder()
                        .batchSize(batchSize)  // 한 번에 읽을 메시지 수
                        .pollTimeout(Duration.ofMillis(pollTimeoutMs))  // 폴링 타임아웃
                        .build();

        // Container 생성
        StreamMessageListenerContainer<String, MapRecord<String, String, String>> container =
                StreamMessageListenerContainer.create(connectionFactory, options);

        // Consumer 등록
        Subscription subscription = container.receive(
                Consumer.from(consumerGroup, consumerName),  // Consumer Group + Consumer Name
                StreamOffset.create(streamName, ReadOffset.lastConsumed()),  // 마지막 소비 위치부터 읽기
                streamConsumerService  // 메시지 핸들러
        );

        log.info("Registered Redis Stream Consumer: stream={}, group={}, consumer={}, subscription={}",
                streamName, consumerGroup, consumerName, subscription);

        // Container 시작
        container.start();
        log.info("Started Redis Stream Message Listener Container");

        return container;
    }
}
