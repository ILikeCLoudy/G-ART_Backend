package com.airegtracer.app.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 *
 * @className : ProductEntity
 * @description : 제품 엔티티 Description 명시한다. 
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
 *
 */
@Entity
@Table(name = "product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "price")
    private String price;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private CountryEntity country;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private ProductCategoryEntity category;
}
