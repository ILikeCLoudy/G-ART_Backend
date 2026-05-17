package com.airegtracer.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 *
 * @className : GritApplication
 * @description : Grit 애플리케이션 메인 클래스 - Global Regulation Monitoring and Response Automation System
 *
 * @modification : 2025-11-04(wjddu) 최초생성
 *
 * @author wjddu
 * @Date 2025-11-04
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-11-04    wjddu        Initial creation
 *   2025-11-05    wjddu        EnableScheduling 추가 (Redis 소비 스케줄러)
 *   2025-11-14    wjddu        EnableJpaAuditing 추가
 *
 * Copyright (C) by GRIT All right reserved.
 */
@EnableJpaAuditing
@EnableScheduling
@SpringBootApplication
public class GritApplication {

	public static void main(String[] args) {
		SpringApplication.run(GritApplication.class, args);
	}

}
