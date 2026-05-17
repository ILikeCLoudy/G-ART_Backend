-- ============================================
-- Diff Table Sample Data Insertion
-- ============================================
-- Purpose: Insert previous/new regulation comparison data
-- Used in: Country Detail Page - Middle Column (Previous Regulation)
-- ============================================

-- Prerequisites: Regulation 데이터가 먼저 존재해야 함
-- Country별 Regulation ID를 확인하여 사용

-- ============================================
-- Taiwan Diff Data
-- ============================================
INSERT INTO diff (regulation_id, change_type, old_value, new_value, detected_at)
SELECT
    r.id,
    'tax_increase',
    'Previous regulation: Tobacco excise tax was set at 10% of retail price.',
    'New regulation: Tobacco excise tax increased to 15% effective January 1, 2026. Submission deadline: 30 days.',
    '2025-11-01 00:00:00'
FROM regulation r
JOIN country c ON r.country_id = c.id
WHERE c.name = 'Taiwan'
ORDER BY r.published_at DESC
LIMIT 1;

-- ============================================
-- Japan Diff Data
-- ============================================
INSERT INTO diff (regulation_id, change_type, old_value, new_value, detected_at)
SELECT
    r.id,
    'regulation_change',
    'Previous regulation: Minimal oversight on heated tobacco products.',
    'New regulation: All heated tobacco products must obtain safety certification. Product registration mandatory before sale.',
    '2025-10-01 00:00:00'
FROM regulation r
JOIN country c ON r.country_id = c.id
WHERE c.name = 'Japan'
ORDER BY r.published_at DESC
LIMIT 1;

-- ============================================
-- Australia Diff Data
-- ============================================
INSERT INTO diff (regulation_id, change_type, old_value, new_value, detected_at)
SELECT
    r.id,
    'safety_standard',
    'Previous regulation allowed sale of electronic cigarettes with minimal restrictions. Age limit was 18 years.',
    'New regulation requires safety certification for all vape products. Age limit increased to 21 years. Child-resistant packaging is now mandatory.',
    '2023-09-01 00:00:00'
FROM regulation r
JOIN country c ON r.country_id = c.id
WHERE c.name = 'Australia'
ORDER BY r.published_at DESC
LIMIT 1;

-- ============================================
-- USA Diff Data
-- ============================================
INSERT INTO diff (regulation_id, change_type, old_value, new_value, detected_at)
SELECT
    r.id,
    'pmta_requirement',
    'Previous regulation: Grace period for PMTA submissions.',
    'New regulation: All vaping products must complete PMTA process by January 2026. Non-compliant products will be removed from market.',
    '2025-09-01 00:00:00'
FROM regulation r
JOIN country c ON r.country_id = c.id
WHERE c.name = 'USA'
ORDER BY r.published_at DESC
LIMIT 1;

-- ============================================
-- UK Diff Data
-- ============================================
INSERT INTO diff (regulation_id, change_type, old_value, new_value, detected_at)
SELECT
    r.id,
    'packaging_change',
    'Previous regulation: Branded packaging allowed with health warnings.',
    'New regulation: All tobacco products must use plain olive-green packaging with standardized fonts. Brand names limited to specified size and location.',
    '2025-08-01 00:00:00'
FROM regulation r
JOIN country c ON r.country_id = c.id
WHERE c.name = 'UK'
ORDER BY r.published_at DESC
LIMIT 1;

-- ============================================
-- Verification Query
-- ============================================
-- Run this to verify the data was inserted correctly
-- SELECT
--     d.id,
--     c.name AS country,
--     d.change_type,
--     d.old_value,
--     d.new_value,
--     d.detected_at
-- FROM diff d
-- JOIN regulation r ON d.regulation_id = r.id
-- JOIN country c ON r.country_id = c.id
-- ORDER BY d.detected_at DESC;
