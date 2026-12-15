-- Run against zero_waste after the application has started and created its tables.
-- Test center: Warsaw, 52.2297 latitude / 21.0122 longitude.
-- The final two products exercise the map-bounds vs. 3 km nearby distinction.

START TRANSACTION;

INSERT INTO users (email, password, first_name, last_name, is_deleted)
VALUES (
    'location-demo@zero-waste.local',
    'not-for-login',
    'Lokalny',
    'Sprzedawca',
    false
)
ON DUPLICATE KEY UPDATE
    id = LAST_INSERT_ID(id),
    is_deleted = false;

INSERT INTO products (
    title,
    price,
    description,
    is_deleted,
    quantity,
    seller_id,
    latitude,
    longtitude
)
SELECT
    demo.title,
    demo.price,
    demo.description,
    false,
    demo.quantity,
    seller.id,
    demo.latitude,
    demo.longitude
FROM (
    SELECT
        'Demo lokalizacji: zestaw wielorazowy' AS title,
        24.90 AS price,
        'Produkt testowy w samym centrum wyszukiwania.' AS description,
        8 AS quantity,
        52.2297 AS latitude,
        21.0122 AS longitude
    UNION ALL SELECT
        'Demo lokalizacji: torba bawełniana',
        18.50,
        'Około 330 m na północ od centrum testowego.',
        5,
        52.2327,
        21.0122
    UNION ALL SELECT
        'Demo lokalizacji: butelka stalowa',
        39.00,
        'Około 820 m na wschód od centrum testowego.',
        3,
        52.2297,
        21.0242
    UNION ALL SELECT
        'Demo lokalizacji: mydło rzemieślnicze',
        12.00,
        'Około 1,3 km na południe od centrum testowego.',
        12,
        52.2177,
        21.0122
    UNION ALL SELECT
        'Demo lokalizacji: kubek termiczny',
        32.75,
        'Około 1,7 km na zachód od centrum testowego.',
        4,
        52.2297,
        20.9872
    UNION ALL SELECT
        'Demo lokalizacji: lunchbox',
        27.00,
        'Około 2,5 km od centrum testowego; powinien być widoczny w obu wyszukiwaniach.',
        6,
        52.2477,
        21.0342
    UNION ALL SELECT
        'Demo lokalizacji: kompostownik',
        89.00,
        'Poza promieniem 3 km, ale wewnątrz prostokątnych granic mapy o półszerokości 3 km.',
        2,
        52.2547,
        21.0422
    UNION ALL SELECT
        'Demo lokalizacji: zestaw naprawczy',
        15.90,
        'Poza promieniem 3 km i poza granicami mapy o półszerokości 3 km.',
        7,
        52.2697,
        21.0122
) AS demo
CROSS JOIN (
    SELECT id
    FROM users
    WHERE email = 'location-demo@zero-waste.local'
      AND is_deleted = false
    LIMIT 1
) AS seller
WHERE NOT EXISTS (
    SELECT 1
    FROM products existing
    WHERE existing.title = demo.title
      AND existing.seller_id = seller.id
);

COMMIT;

-- Nearby (default 3 km): GET /api/products/nearby?lat=52.2297&lon=21.0122
-- Map bounds (roughly 3 km around the center):
-- GET /api/products/map?minLat=52.2027&maxLat=52.2567&minLon=20.966&maxLon=21.0584
