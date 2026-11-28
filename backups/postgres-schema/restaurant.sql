SELECT current_database() AS database_name;

SELECT 'restaurants' AS table_name, COUNT(*) AS rows
FROM public.restaurants
UNION ALL
SELECT 'menu_items', COUNT(*)
FROM public.menu_items;

SELECT
    COUNT(*) FILTER (WHERE name IS NULL) AS null_names,
    COUNT(*) FILTER (WHERE cuisine IS NULL) AS null_cuisine,
    COUNT(*) FILTER (WHERE active IS NULL) AS null_active,
    COUNT(*) FILTER (WHERE length(name) > 120) AS names_over_java_limit,
    COUNT(*) FILTER (WHERE length(cuisine) > 80) AS cuisine_over_java_limit,
    COUNT(*) FILTER (WHERE rating < 0 OR rating > 5) AS rating_out_of_range,
    COUNT(*) FILTER (WHERE rating <> round(rating::numeric, 1)::double precision)
        AS ratings_with_more_than_one_decimal
FROM public.restaurants;

SELECT id, name, cuisine, location, delivery_time, rating, active
FROM public.restaurants
ORDER BY id
LIMIT 100;

SELECT delivery_time, COUNT(*) AS rows
FROM public.restaurants
GROUP BY delivery_time
ORDER BY delivery_time;

SELECT
    COUNT(*) FILTER (WHERE category IS NULL) AS null_categories,
    COUNT(*) FILTER (WHERE available IS NULL) AS null_available,
    COUNT(*) FILTER (WHERE name IS NULL) AS null_names,
    COUNT(*) FILTER (WHERE price <> round(price::numeric, 2)::double precision)
        AS prices_with_more_than_two_decimal_places,
    COUNT(*) FILTER (WHERE length(name) > 120) AS names_over_java_limit,
    COUNT(*) FILTER (WHERE length(description) > 400) AS descriptions_over_java_limit
FROM public.menu_items;

SELECT category, COUNT(*) AS rows
FROM public.menu_items
GROUP BY category
ORDER BY category;

SELECT id, restaurant_id, name, category, price, available, image_url
FROM public.menu_items
ORDER BY id
LIMIT 100;

SELECT COUNT(*) AS menu_items_without_restaurant
FROM public.menu_items mi
LEFT JOIN public.restaurants r ON r.id = mi.restaurant_id
WHERE r.id IS NULL;

SELECT MAX(id) AS max_restaurant_id FROM public.restaurants;
SELECT pg_get_serial_sequence('public.restaurants', 'id') AS id_sequence;
SELECT last_value, is_called FROM public.restaurants_id_seq;

SELECT MAX(id) AS max_menu_item_id FROM public.menu_items;
SELECT pg_get_serial_sequence('public.menu_items', 'id') AS id_sequence;
SELECT last_value, is_called FROM public.menu_items_id_seq;