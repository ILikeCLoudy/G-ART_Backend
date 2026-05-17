package com.airegtracer.app.repository;

/**
 *
 * @className : AttributeRepository
 * @description :  Description 명시한다. 
 *
 * @modification : 25. 12. 8.(SKAX) 최초생성
 *
 * @author SKAX
 * @Date 25. 12. 8.
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *  
 *   수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 *   ----------▨▨▨▨--------▨▨▨▨▨▨----------
 *  
 * Copyright (C) by 시스템명 All right reserved.
 */

import com.airegtracer.app.entity.AttributeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AttributeRepository extends JpaRepository<AttributeEntity, Long> {

    boolean existsByName(String name);
}

