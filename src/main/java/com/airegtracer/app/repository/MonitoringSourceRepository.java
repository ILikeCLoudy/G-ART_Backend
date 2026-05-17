package com.airegtracer.app.repository;
import com.airegtracer.app.entity.MonitoringSourceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
/**
 * @author SKAX
 * @version 1.0
 * @className : MonitoringSourceRepository
 * @description :  Description 명시한다.
 * @modification : 25. 12. 9.(SKAX) 최초생성
 * @Date 25. 12. 9.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Repository
public interface MonitoringSourceRepository
        extends JpaRepository<MonitoringSourceEntity, Long> {

    /** 특정 국가×카테고리 조합에 속한 소스 전체 */
    List<MonitoringSourceEntity> findByMonitoringCountryCategory_Id(Long monitoringCcId);
}
