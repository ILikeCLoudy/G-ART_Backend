package com.airegtracer.app.service;

import com.airegtracer.app.config.FastApiClient;
import com.airegtracer.app.dto.ProductDTO;
import com.airegtracer.app.entity.AttributeEntity;
import com.airegtracer.app.entity.CountryEntity;
import com.airegtracer.app.entity.ProductCategoryEntity;
import com.airegtracer.app.repository.AttributeRepository;
import com.airegtracer.app.repository.CountryRepository;
import com.airegtracer.app.repository.ProductCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @className : ProductService
 * @description : Product 동적 테이블 관리 서비스
 *                - 제품 속성을 동적으로 컬럼으로 추가/관리
 *                - JdbcTemplate을 사용한 동적 SQL 생성
 *                - FastAPI와 MongoDB 동기화
 *
 * @author SKAX
 * @Date 2025-12-08
 * @version 1.0
 * @see
 *  == 개정이력(Modification Information) ==
 *
 *   수정일        수정자        수정내용
 *   ----------    --------     ----------
 *   2025-12-08    SKAX         최초생성 (동적 컬럼 INSERT)
 *   2025-12-10    wjddu        FastAPI 동기화 추가, CRUD 완성
 *
 * Copyright (C) by GRIT All right reserved.
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    // JPA를 사용하지 않고 동적 SQL을 위해 JdbcTemplate 사용
    private final JdbcTemplate jdbcTemplate;

    // 참조 데이터 조회용 Repository
    private final CountryRepository countryRepo;
    private final ProductCategoryRepository categoryRepo;
    private final AttributeRepository attributeRepo;

    // FastAPI 통신용 클라이언트 (MongoDB 동기화)
    private final FastApiClient fastApiClient;

    /**
     * 제품 생성 (동적 속성 지원)
     *
     * 동작 흐름:
     * 1. 국가명 + 국가코드로 국가 조회 (FK 설정)
     * 2. 카테고리명으로 카테고리 조회 (FK 설정)
     * 3. 동적 속성(attributes) Map 가져오기
     * 4. 필수 속성(product_name, price) 존재 확인
     * 5. 속성명 검증 (SQL 인젝션 방지)
     * 6. 동적 INSERT SQL 생성
     * 7. JdbcTemplate로 INSERT 실행
     * 8. 생성된 ID 조회
     * 9. FastAPI로 MongoDB 동기화
     *
     * 동적 컬럼 예시:
     * - product_name, price (필수)
     * - weight, color, size, material 등 (선택적 - 제품마다 다를 수 있음)
     *
     * SQL 예시:
     * INSERT INTO product (color, price, product_name, size, country_id, category_id)
     * VALUES (?, ?, ?, ?, ?, ?)
     *
     * @param req 제품 생성 요청 DTO (countryName, countryCode, categoryName, values)
     * @return 생성된 제품 ID
     * @throws IllegalArgumentException 국가/카테고리 미존재, 필수 속성 누락, 잘못된 속성명
     */
    @Transactional
    public Long create(ProductDTO.Create req) {

        // 1) ?? ??: countryName + countryCode? country ????? ??
        CountryEntity country = countryRepo.findByCountryAndCode(
                        req.countryName(),
                        req.countryCode()
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "???? ?? ??: " + req.countryName() +
                                        " (" + req.countryCode() + ")"
                        )
                );

        // 2) ???? ??: ??????? category ????? ??
        ProductCategoryEntity category = categoryRepo.findByProductCategory(req.categoryName())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "???? ?? ????: " + req.categoryName()
                        )
                );

        // 3) DTO?? ?? ?? Map?? ????
        Map<String, String> values = new LinkedHashMap<>(req.values());

        // 4) ?? ?? ?? (product_name, price ??? ??)
        if (!values.containsKey("product_name") || !values.containsKey("price")) {
            throw new IllegalArgumentException("?? ??(product_name, price)? ???????.");
        }

        // 5) ??? ?? + ?? ?? ??
        for (String key : values.keySet()) {
            if (!key.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
                throw new IllegalArgumentException("??? ???(???): " + key);
            }
        }
        Set<String> baseCols = Set.of("product_name", "price");

        // 1회 조회 후 Map.containsKey()로 중복 체크 (existsByName 개별 호출 제거)
        Map<String, AttributeEntity> nameToEntity = attributeRepo.findAll().stream()
                .collect(Collectors.toMap(AttributeEntity::getName, e -> e));
        values.keySet().forEach(key -> {
            if (!baseCols.contains(key) && !nameToEntity.containsKey(key)) {
                AttributeEntity saved = attributeRepo.save(
                        AttributeEntity.builder().name(key).label(key).build()
                );
                nameToEntity.put(saved.getName(), saved);
            }
        });

        // 6) ?? ?? INSERT (?? ??? ?? ???? ??)
        String sql = "INSERT INTO product (product_name, price, country_id, category_id) VALUES (?, ?, ?, ?)";
        jdbcTemplate.update(sql,
                values.get("product_name"),
                values.get("price"),
                country.getId(),
                category.getId());

        // 7) ?? INSERT? ?? ID ??
        Long productId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        // 8) ?? ?? ?? (product_attribute) - attribute_meta_id FK 기반
        Map<AttributeEntity, String> attrEntityMap = values.entrySet().stream()
                .filter(e -> !baseCols.contains(e.getKey()))
                .collect(Collectors.toMap(
                        e -> nameToEntity.get(e.getKey()),
                        Map.Entry::getValue,
                        (a, b) -> b,
                        LinkedHashMap::new
                ));
        saveAttributes(productId, attrEntityMap);

        // 9) FastAPI? MongoDB ???
        List<Map<String, Object>> attributes = new ArrayList<>();
        values.forEach((k, v) -> {
            if (!baseCols.contains(k)) {
                attributes.add(Map.of(k, v));
            }
        });

        fastApiClient.syncProduct(
                req.countryCode(),
                req.countryName(),
                values.get("product_name"),
                req.categoryName(),
                values.get("price"),
                attributes
        );

        return productId;
    }

    /**
     * 제품 단건 조회
     *
     * 동작:
     * 1. attribute_meta 테이블에서 모든 속성명 조회
     * 2. 동적 SELECT SQL 생성 (모든 속성 컬럼 포함)
     * 3. JdbcTemplate로 조회 실행
     * 4. 결과를 DTO로 변환
     *
     * 반환 구조:
     * {
     *   id: 1,
     *   productName: "iPhone 15",
     *   country: "United States",
     *   category: "Electronics",
     *   attributes: {
     *     "price": "999",
     *     "color": "black",
     *     "weight": "171g"
     *   }
     * }
     *
     * @param id 조회할 제품 ID
     * @return 제품 정보 DTO
     * @throws IllegalArgumentException 제품 ID가 존재하지 않는 경우
     */
    @Transactional(readOnly = true)
    public ProductDTO.Response findById(Long id) {

        // 1) ?? ?? ??
        String sql = """
            SELECT 
                p.id,
                p.product_name,
                p.price,
                c.country AS country,
                pc.product_category AS category
            FROM product p
            JOIN country c ON p.country_id = c.id
            JOIN product_category pc ON p.category_id = pc.id
            WHERE p.id = ?
        """;

        List<ProductDTO.Response> results = jdbcTemplate.query(sql, new Object[]{id}, (rs, rowNum) -> {
            Map<String, String> attrs = loadAttributesMap(id);
            // ?? ??? attributes ?? ??(?? ??? ??)
            attrs.put("product_name", rs.getString("product_name"));
            attrs.put("price", rs.getString("price"));

            return new ProductDTO.Response(
                    rs.getLong("id"),
                    rs.getString("product_name"),
                    rs.getString("country"),
                    rs.getString("category"),
                    attrs
            );
        });

        if (results.isEmpty()) {
            throw new IllegalArgumentException("???? ?? ?? ID: " + id);
        }

        return results.get(0);
    }

    /**
     * ?? ?? 제품 수정 (동적 속성 지원)
     *
     * 동작 흐름:
     * 1. 제품 존재 여부 확인
     * 2. 수정할 속성 검증 (SQL 인젝션 방지)
     * 3. 동적 UPDATE SQL 생성
     * 4. JdbcTemplate로 UPDATE 실행
     * 5. FastAPI로 MongoDB 재동기화
     *
     * 수정 가능한 속성:
     * - 모든 동적 컬럼 (product_name, price, color, size 등)
     * - country_id, category_id는 수정 불가 (비즈니스 로직)
     *
     * SQL 예시:
     * UPDATE product SET price = ?, color = ? WHERE id = ?
     *
     * @param id 수정할 제품 ID
     * @param req 수정 요청 DTO (values, countryCode, countryName, categoryName)
     * @throws IllegalArgumentException 제품 미존재, 수정 속성 없음, 잘못된 속성명
     */
    @Transactional
    public void update(Long id, ProductDTO.Update req) {

        // 1) ?? ?? ?? + ?? ?? ? ??
        ProductDTO.Response existing = findById(id);

        // 2) ?? ?? ?? ????
        Map<String, String> values = new LinkedHashMap<>(req.values());
        if (values.isEmpty()) {
            throw new IllegalArgumentException("??? ??? ????.");
        }

        // 3) ??? ??
        for (String key : values.keySet()) {
            if (!key.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
                throw new IllegalArgumentException("??? ??? " + key);
            }
        }
        Set<String> baseCols = Set.of("product_name", "price");

        // 1회 조회 후 Map.containsKey()로 중복 체크
        Map<String, AttributeEntity> nameToEntity = attributeRepo.findAll().stream()
                .collect(Collectors.toMap(AttributeEntity::getName, e -> e));
        values.keySet().forEach(key -> {
            if (!baseCols.contains(key) && !nameToEntity.containsKey(key)) {
                AttributeEntity saved = attributeRepo.save(
                        AttributeEntity.builder().name(key).label(key).build()
                );
                nameToEntity.put(saved.getName(), saved);
            }
        });

        // 4) ?? ?? ????
        Map<String, String> baseUpdates = values.entrySet().stream()
                .filter(e -> baseCols.contains(e.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        if (!baseUpdates.isEmpty()) {
            List<String> setClauses = new ArrayList<>();
            List<Object> params = new ArrayList<>();
            baseUpdates.forEach((k, v) -> {
                setClauses.add(k + " = ?");
                params.add(v);
            });
            params.add(id);
            String sql = "UPDATE product SET " + String.join(", ", setClauses) + " WHERE id = ?";
            jdbcTemplate.update(sql, params.toArray());
        }

        // 5) ?? ?? ??(?? ?? + ?? ??) ? ???
        Map<String, String> mergedAttrs = loadAttributesMap(id);
        mergedAttrs.keySet().removeAll(baseCols);
        values.forEach((k, v) -> {
            if (!baseCols.contains(k)) {
                mergedAttrs.put(k, v);
            }
        });

        // ?? ??? ??(?? ? ???)
        jdbcTemplate.update("DELETE FROM product_attribute WHERE product_id = ?", id);
        Map<AttributeEntity, String> attrEntityMap = mergedAttrs.entrySet().stream()
                .filter(e -> nameToEntity.containsKey(e.getKey()))
                .collect(Collectors.toMap(
                        e -> nameToEntity.get(e.getKey()),
                        Map.Entry::getValue,
                        (a, b) -> b,
                        LinkedHashMap::new
                ));
        saveAttributes(id, attrEntityMap);

        // 6) FastAPI ??? (?? ??/???? ?? null?? ?? ? ??)
        String productName = values.getOrDefault("product_name", existing.productName());
        String price = values.getOrDefault("price", existing.attributes().getOrDefault("price", ""));

        List<Map<String, Object>> attributes = new ArrayList<>();
        mergedAttrs.forEach((k, v) -> attributes.add(Map.of(k, v)));

        if (req.countryCode() != null && req.countryName() != null && req.categoryName() != null) {
            fastApiClient.syncProduct(
                    req.countryCode(),
                    req.countryName(),
                    productName,
                    req.categoryName(),
                    price,
                    attributes
            );
        }
    }

    /**
     * ?? ?? 제품 삭제
     *
     * 동작:
     * 1. RDB에서 제품 삭제
     * 2. FastAPI로 MongoDB에서도 삭제
     *
     * 주의:
     * - 연관된 규제가 있을 경우 삭제 불가 로직은 별도 구현 필요
     * - 현재는 단순 삭제만 수행
     *
     * @param id 삭제할 제품 ID
     * @throws IllegalArgumentException 제품 ID가 존재하지 않는 경우
     */
    @Transactional
    public void delete(Long id) {
        // FastAPI 연동을 위해 제품 기본 정보 조회
        ProductBasic basic = loadBasicForDelete(id);

        // 1) 속성 삭제
        jdbcTemplate.update("DELETE FROM product_attribute WHERE product_id = ?", id);
        // 2) 제품 삭제
        int deleted = jdbcTemplate.update("DELETE FROM product WHERE id = ?", id);
        if (deleted == 0) {
            throw new IllegalArgumentException("존재하지 않는 제품 ID: " + id);
        }

        // 3) FastAPI 제품 삭제 (쿼리 파라미터 country, product_name)
        if (basic != null) {
            fastApiClient.deleteProduct(basic.country(), basic.productName());
        }
    }

    /**
     * country + product_name으로 제품 삭제 (FastAPI 쿼리 파라미터 방식)
     */
    @Transactional
    public void deleteByCountryAndName(String country, String productName) {
        if (country == null || productName == null) {
            throw new IllegalArgumentException("country, product_name은 필수입니다.");
        }
        // DB에서 해당 제품 검색 (가장 최근 1건)
        Long id = jdbcTemplate.query("""
                SELECT p.id
                FROM product p
                JOIN country c ON p.country_id = c.id
                WHERE c.country = ? AND p.product_name = ?
                ORDER BY p.id DESC
                LIMIT 1
                """, new Object[]{country, productName}, rs -> rs.next() ? rs.getLong("id") : null);

        // RDB 삭제
        if (id != null) {
            delete(id);
        }
        // FastAPI 삭제 (id 없어도 요청)
        fastApiClient.deleteProduct(country, productName);
    }

    /**
     * ?? 전체 제품 목록 조회
     *
     * 동작:
     * 1. attribute_meta 테이블에서 모든 속성명 조회
     * 2. 동적 SELECT SQL 생성 (모든 속성 포함)
     * 3. JdbcTemplate로 전체 조회
     * 4. 결과를 DTO 리스트로 변환
     *
     * 정렬:
     * - 최신 제품이 먼저 나오도록 ID 내림차순 정렬
     *
     * 용도:
     * - 제품 관리 페이지
     * - 제품 목록 API
     *
     * @return 전체 제품 목록 (최신순)
     */
    @Transactional(readOnly = true)
    public List<ProductDTO.Response> findAll() {
        // 1) ?? ?? ??
        String sql = """
        SELECT 
            p.id,
            p.product_name,
            p.price,
            c.country AS country,
            pc.product_category AS category
        FROM product p
        JOIN country c ON p.country_id = c.id
        JOIN product_category pc ON p.category_id = pc.id
        ORDER BY p.id DESC
    """;

        List<Map<String, Object>> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", rs.getLong("id"));
            m.put("product_name", rs.getString("product_name"));
            m.put("price", rs.getString("price"));
            m.put("country", rs.getString("country"));
            m.put("category", rs.getString("category"));
            return m;
        });

        if (rows.isEmpty()) return List.of();

        // 2) ?? product_id? ?? ?? ??? ??
        List<Long> ids = rows.stream().map(r -> (Long) r.get("id")).toList();
        Map<Long, Map<String, String>> attrsByProduct = loadAttributesFor(ids);

        // 3) DTO? ?? (?? ?? + ?? ?)
        return rows.stream().map(r -> {
            Long pid = (Long) r.get("id");
            Map<String, String> attrs = attrsByProduct.getOrDefault(pid, new LinkedHashMap<>());
            attrs.put("product_name", (String) r.get("product_name"));
            attrs.put("price", (String) r.get("price"));

            return new ProductDTO.Response(
                    pid,
                    (String) r.get("product_name"),
                    (String) r.get("country"),
                    (String) r.get("category"),
                    attrs
            );
        }).toList();
    }

    /**
     * FastAPI(/api/v1/product) 목록을 받아 프론트용 DTO로 매핑
     */
    @Transactional(readOnly = true)
    public List<ProductDTO.Response> findAllFromFastApi(String country, String productCategory) {
        // 현재는 DB를 단일 소스로 사용하므로 빈 리스트 반환 (필요 시 동기화용으로 활용)
        return List.of();
    }

    /**
     * FastAPI에서 제품 목록을 가져와 RDB에 동기화 (upsert)
     * 매칭 키: country + product_name (+ category)
     *
     * @return 동기화 처리 건수
     */
    @Transactional
    public int syncFromFastApi() {
        List<Map<String, Object>> raw = fastApiClient.listProducts(null, null);
        if (raw == null || raw.isEmpty()) {
            return 0;
        }

        // attribute_meta를 루프 밖에서 1회 로드 — 루프 안에서 새 entity를 put()으로 누적
        Set<String> baseCols = Set.of("product_name", "price");
        Map<String, AttributeEntity> nameToEntity = attributeRepo.findAll().stream()
                .collect(Collectors.toMap(AttributeEntity::getName, e -> e));

        int count = 0;
        for (Map<String, Object> item : raw) {
            String countryName = optString(item.get("country"));
            String countryCode = optString(item.get("country_code"));
            String productName = optString(item.get("product_name"));
            String productCategory = optString(item.get("product_category"));
            String price = optString(item.get("price"));

            if (countryName.isBlank() || productName.isBlank()) {
                continue;
            }

            CountryEntity country = upsertCountry(countryName, countryCode);
            ProductCategoryEntity category = upsertCategory(productCategory);

            Long existingId = findProductId(countryName, productName, productCategory);

            Map<String, String> values = new LinkedHashMap<>();
            values.put("product_name", productName);
            values.put("price", price);

            // attributes 배열 처리
            Object attrObj = item.get("attribute");
            if (attrObj instanceof List<?> attrList) {
                for (Object a : attrList) {
                    if (a instanceof Map<?, ?> m) {
                        m.forEach((k, v) -> {
                            if (k != null) {
                                values.put(String.valueOf(k), v == null ? "" : String.valueOf(v));
                            }
                        });
                    }
                }
            }

            // attribute_meta 자동 등록 — nameToEntity에 없는 경우만 save 후 누적
            values.keySet().forEach(key -> {
                if (!baseCols.contains(key) && !nameToEntity.containsKey(key)) {
                    AttributeEntity saved = attributeRepo.save(
                            AttributeEntity.builder().name(key).label(key).build()
                    );
                    nameToEntity.put(saved.getName(), saved);
                }
            });

            Map<AttributeEntity, String> attrEntityMap = values.entrySet().stream()
                    .filter(e -> !baseCols.contains(e.getKey()))
                    .collect(Collectors.toMap(
                            e -> nameToEntity.get(e.getKey()),
                            Map.Entry::getValue,
                            (a, b) -> b,
                            LinkedHashMap::new
                    ));

            if (existingId == null) {
                String insertSql = "INSERT INTO product (product_name, price, country_id, category_id) VALUES (?, ?, ?, ?)";
                jdbcTemplate.update(insertSql, productName, price, country.getId(), category.getId());
                Long productId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
                jdbcTemplate.update("DELETE FROM product_attribute WHERE product_id = ?", productId);
                saveAttributes(productId, attrEntityMap);
            } else {
                String updateSql = "UPDATE product SET price = ?, country_id = ?, category_id = ? WHERE id = ?";
                jdbcTemplate.update(updateSql, price, country.getId(), category.getId(), existingId);
                jdbcTemplate.update("DELETE FROM product_attribute WHERE product_id = ?", existingId);
                saveAttributes(existingId, attrEntityMap);
            }
            count++;
        }
        return count;
    }

    /**
     * 국가/카테고리별 공개용 제품 목록 조회 (AdminPage2 사용)
     */
    @Transactional(readOnly = true)
    public List<ProductDTO.PublicResponse> findPublic(String country, String productCategory) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT
                    p.id,
                    p.product_name,
                    p.price,
                    c.country AS country,
                    c.code AS country_code,
                    pc.product_category AS category
                FROM product p
                JOIN country c ON p.country_id = c.id
                JOIN product_category pc ON p.category_id = pc.id
                """
        );

        List<String> conditions = new ArrayList<>();
        List<Object> params = new ArrayList<>();
        if (country != null && !country.isBlank()) {
            conditions.add("c.country = ?");
            params.add(country);
        }
        if (productCategory != null && !productCategory.isBlank()) {
            conditions.add("pc.product_category = ?");
            params.add(productCategory);
        }
        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" ORDER BY p.id DESC");

        List<Map<String, Object>> rows = jdbcTemplate.query(
                sql.toString(),
                params.toArray(),
                (rs, rowNum) -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("product_name", rs.getString("product_name"));
                    m.put("price", rs.getString("price"));
                    m.put("country", rs.getString("country"));
                    m.put("country_code", rs.getString("country_code"));
                    m.put("category", rs.getString("category"));
                    return m;
                });

        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> ids = rows.stream().map(r -> (Long) r.get("id")).toList();
        Map<Long, Map<String, String>> attrsByProduct = loadAttributesFor(ids);

        return rows.stream().map(r -> {
            Long pid = (Long) r.get("id");
            Map<String, String> attrMap = attrsByProduct.getOrDefault(pid, new LinkedHashMap<>());
            List<Map<String, String>> attrList = attrMap.entrySet().stream()
                    .map(e -> Map.of(e.getKey(), e.getValue()))
                    .toList();

            return new ProductDTO.PublicResponse(
                    (String) r.get("country_code"),
                    (String) r.get("country"),
                    (String) r.get("product_name"),
                    (String) r.get("category"),
                    (String) r.get("price"),
                    attrList
            );
        }).toList();
    }

    // === helper: 동적 속성 저장 (attribute_meta_id FK 기반) ===
    private void saveAttributes(Long productId, Map<AttributeEntity, String> attrs) {
        List<Map.Entry<AttributeEntity, String>> attrList = new ArrayList<>(attrs.entrySet());
        if (attrList.isEmpty()) return;

        String sql = "INSERT INTO product_attribute (product_id, attribute_meta_id, value) VALUES (?, ?, ?)";
        jdbcTemplate.batchUpdate(sql, attrList, attrList.size(),
                (ps, entry) -> {
                    ps.setLong(1, productId);
                    ps.setLong(2, entry.getKey().getId());
                    ps.setString(3, entry.getValue());
                });
    }

    // === helper: 단건 속성 로드 (attribute_meta JOIN으로 name 조회) ===
    private Map<String, String> loadAttributesMap(Long productId) {
        String sql = """
            SELECT am.name, pa.value
            FROM product_attribute pa
            JOIN attribute_meta am ON pa.attribute_meta_id = am.id
            WHERE pa.product_id = ?
            """;
        Map<String, String> map = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new Object[]{productId}, (rs) -> {
            map.put(rs.getString("name"), rs.getString("value"));
        });
        return map;
    }

    // === helper: 여러 제품 속성 로드 (attribute_meta JOIN으로 name 조회) ===
    private Map<Long, Map<String, String>> loadAttributesFor(List<Long> productIds) {
        if (productIds.isEmpty()) return Map.of();
        String placeholders = String.join(",", Collections.nCopies(productIds.size(), "?"));
        String sql = "SELECT pa.product_id, am.name, pa.value " +
                     "FROM product_attribute pa " +
                     "JOIN attribute_meta am ON pa.attribute_meta_id = am.id " +
                     "WHERE pa.product_id IN (" + placeholders + ")";

        Map<Long, Map<String, String>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, productIds.toArray(), rs -> {
            Long pid = rs.getLong("product_id");
            result.computeIfAbsent(pid, k -> new LinkedHashMap<>())
                  .put(rs.getString("name"), rs.getString("value"));
        });
        return result;
    }

    private String optString(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private ProductBasic loadBasicForDelete(Long id) {
        String sql = """
                SELECT p.product_name, c.country
                FROM product p
                JOIN country c ON p.country_id = c.id
                WHERE p.id = ?
                """;
        List<ProductBasic> list = jdbcTemplate.query(sql, new Object[]{id}, (rs, rowNum) ->
                new ProductBasic(
                        rs.getString("product_name"),
                        rs.getString("country")
                )
        );
        return list.isEmpty() ? null : list.get(0);
    }

    private record ProductBasic(String productName, String country) {}

    private CountryEntity upsertCountry(String countryName, String countryCode) {
        return countryRepo.findByCountry(countryName)
                .orElseGet(() -> countryRepo.save(CountryEntity.create(countryName, countryCode)));
    }

    private ProductCategoryEntity upsertCategory(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            // 카테고리가 없으면 기본 카테고리 생성 방지 -> 빈 카테고리명은 스킵 처리
            return categoryRepo.findByProductCategory("default")
                    .orElseGet(() -> categoryRepo.save(ProductCategoryEntity.create("default")));
        }
        return categoryRepo.findByProductCategory(categoryName)
                .orElseGet(() -> categoryRepo.save(ProductCategoryEntity.create(categoryName)));
    }

    private Long findProductId(String country, String productName, String category) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.id
                FROM product p
                JOIN country c ON p.country_id = c.id
                JOIN product_category pc ON p.category_id = pc.id
                WHERE c.country = ? AND p.product_name = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(country);
        params.add(productName);
        if (category != null && !category.isBlank()) {
            sql.append(" AND pc.product_category = ?");
            params.add(category);
        }
        sql.append(" ORDER BY p.id DESC LIMIT 1");

        List<Long> ids = jdbcTemplate.query(sql.toString(), params.toArray(), (rs, rowNum) -> rs.getLong("id"));
            return ids.isEmpty() ? null : ids.get(0);
    }

}
