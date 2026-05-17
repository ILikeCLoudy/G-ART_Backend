package com.airegtracer.app.repository;

import com.airegtracer.app.entity.ProductEntity;
import com.airegtracer.app.entity.CountryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @author SKAX
 * @version 1.0
 * @className : ProductRepository
 * @description :  Description 명시한다.
 * @modification : 25. 12. 8.(SKAX) 최초생성
 * @Date 25. 12. 8.
 * @see == 개정이력(Modification Information) ==
 * <p>
 * 수정일▨▨▨▨▨▨▨▨수정자▨▨▨▨▨▨▨▨수정내용
 * ----------▨▨▨▨--------▨▨▨▨▨▨----------
 * <p>
 * Copyright (C) by 시스템명 All right reserved.
 */
@Repository
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    List<ProductEntity> findByCountry(CountryEntity country);
}
