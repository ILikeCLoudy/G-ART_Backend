package com.airegtracer.app.service;

import com.airegtracer.app.dto.RecentUpdateItemDTO;
import com.airegtracer.app.entity.MonitoringCountryCategoryEntity;
import com.airegtracer.app.entity.RegulationEntity;
import com.airegtracer.app.repository.MonitoringCountryCategoryRepository;
import com.airegtracer.app.repository.RegulationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * @className : DashboardService
 * @description : 대시보드 Service
 *
 * @author wjddu
 * @Date 2025-11-05
 * @version 2.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-05    wjddu        새 Entity 구조 반영 (ProductCategory, AffectedProduct)
 *   2025-12-08    wjddu        DashboardDTO 제거, List<RecentUpdateItemDTO> 직접 반환
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final RegulationRepository regulationRepository;
    private final MonitoringCountryCategoryRepository mappingRepository;

    /**
     * 대시보드 최근 규제 업데이트 목록 조회 (V4 - Whitelist 기반 모니터링)
     *
     * Page 1 Dashboard용
     * MonitoringCountryCategoryEntity에 등록된 활성 조합만 표시 (Whitelist)
     * Regulation 데이터가 없어도 매핑 테이블에 있으면 표시됨
     *
     * 예시:
     * - Australia + tobacco (매핑 활성) → regulation 있으면 날짜 표시, 없으면 null
     * - Taiwan + e-cigarette (매핑 비활성) → 표시 안 함
     * - Germany + tobacco (매핑 없음) → 표시 안 함
     *
     * @return 활성 모니터링 대상 국가 × 카테고리 리스트
     */
    public List<RecentUpdateItemDTO> getRecentUpdates() {
        log.info("Querying active monitoring targets from mapping table");

        // 1. 활성화된 모니터링 매핑 조회 (Country, Category Fetch Join으로 N+1 방지)
        List<MonitoringCountryCategoryEntity> mappings = mappingRepository
                .findAllActiveWithCountryAndCategory();

        LocalDate today = LocalDate.now();
        List<RecentUpdateItemDTO> result = new ArrayList<>();

        // 2. 각 매핑별로 최신 규제 조회
        for (MonitoringCountryCategoryEntity mapping : mappings) {
            String countryName = mapping.getCountry().getCountry();
            String categoryName = mapping.getCategory().getProductCategory();

            // 해당 국가 + 카테고리의 최신 규제 조회
            List<RegulationEntity> regulations = regulationRepository
                    .findByCountryNameAndCategoryName(countryName, categoryName);

            // 최신 규제가 있으면 날짜 표시, 없으면 null
            String lastUpdateStr = null;
            if (!regulations.isEmpty()) {
                LocalDate lastUpdate = regulations.get(0).getLastUpdate();
                lastUpdateStr = lastUpdate.equals(today) ? "today" : lastUpdate.toString();
            }

            result.add(RecentUpdateItemDTO.builder()
                    .lastUpdate(lastUpdateStr)  // regulation 없으면 null
                    .country(countryName)
                    .productCategory(categoryName)
                    .build());
        }

        log.info("Found {} active monitoring targets (country × category combinations)", result.size());

        return result;
    }

    /**
     * 가장 최신 규제의 실제 날짜 조회
     *
     * last_update_requested 필드용
     * 전체 규제 중 가장 마지막에 들어온 규제의 실제 날짜를 yyyy-MM-dd 형식으로 반환
     *
     * @return 가장 최신 날짜 (yyyy-MM-dd), 데이터 없으면 null
     */
    public String getLatestUpdateDate() {
        log.info("Querying latest regulation update date from database");

        LocalDate latestDate = regulationRepository.findLatestUpdateDate();
        return latestDate != null ? latestDate.toString() : null;
    }
}
