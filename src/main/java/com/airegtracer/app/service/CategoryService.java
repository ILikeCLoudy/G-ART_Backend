package com.airegtracer.app.service;

import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.repository.ProductCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * @author SKAX
 * @version 1.0
 * @className : CategoryService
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
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final JdbcTemplate jdbcTemplate;
    private final ProductCategoryRepository repo;
    private final RestTemplate restTemplate;

    public ProductCategoryEntity upsertCategory(String name) {

        return repo.findByProductCategory(name)
                .orElseGet(() -> {
                    jdbcTemplate.update(
                            "INSERT INTO product_category (product_category) VALUES (?)",
                            name
                    );
                    Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
                    return repo.findById(id).orElseThrow();
                });
    }
}
