SELECT current_database() AS database_name;

SELECT 'orders' AS table_name, COUNT(*) AS rows
FROM public.orders
UNION ALL
SELECT 'order_items', COUNT(*)
FROM public.order_items;

SELECT status, COUNT(*) AS rows
FROM public.orders
GROUP BY status
ORDER BY status;

SELECT payment_method, COUNT(*) AS rows
FROM public.orders
GROUP BY payment_method
ORDER BY payment_method;

SELECT
    COUNT(*) FILTER (WHERE delivery_address IS NULL) AS null_delivery_address,
    COUNT(*) FILTER (WHERE status IS NULL) AS null_status,
    COUNT(*) FILTER (WHERE created_at IS NULL) AS null_created_at,
    COUNT(*) FILTER (WHERE length(delivery_address) > 300) AS addresses_over_java_limit,
    COUNT(*) FILTER (WHERE restaurant_name IS NOT NULL AND length(restaurant_name) > 120)
        AS restaurant_names_over_java_limit,
    COUNT(*) FILTER (WHERE total_amount <> round(total_amount::numeric, 2)::double precision)
        AS totals_with_more_than_two_decimal_places
FROM public.orders;

SELECT id, customer_id, restaurant_id, status, payment_method, total_amount, created_at
FROM public.orders
ORDER BY id
LIMIT 100;

SELECT
    COUNT(*) FILTER (WHERE item_name IS NULL) AS null_item_names,
    COUNT(*) FILTER (WHERE quantity IS NULL) AS null_quantities,
    COUNT(*) FILTER (WHERE order_id IS NULL) AS null_order_ids,
    COUNT(*) FILTER (WHERE price IS NULL) AS null_prices,
    COUNT(*) FILTER (WHERE price <> round(price::numeric, 2)::double precision)
        AS prices_with_more_than_two_decimal_places,
    COUNT(*) FILTER (WHERE length(item_name) > 120) AS item_names_over_java_limit
FROM public.order_items;

SELECT COUNT(*) AS order_items_without_order
FROM public.order_items oi
LEFT JOIN public.orders o ON o.id = oi.order_id
WHERE o.id IS NULL;

SELECT id,
       'ORD-' || CASE WHEN 10000 + id < 100000
                      THEN lpad((10000 + id)::text, 5, '0')
                      ELSE (10000 + id)::text
                 END AS candidate_order_code
FROM public.orders
ORDER BY id
LIMIT 100;

SELECT MAX(id) AS max_order_id FROM public.orders;
SELECT pg_get_serial_sequence('public.orders', 'id') AS id_sequence;
SELECT last_value, is_called FROM public.orders_id_seq;

SELECT MAX(id) AS max_order_item_id FROM public.order_items;
SELECT pg_get_serial_sequence('public.order_items', 'id') AS id_sequence;
SELECT last_value, is_called FROM public.order_items_id_seq;