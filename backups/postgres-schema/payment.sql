SELECT current_database() AS database_name;

SELECT COUNT(*) AS payments_total
FROM public.payments;

SELECT status, COUNT(*) AS rows
FROM public.payments
GROUP BY status
ORDER BY status;

SELECT payment_method, COUNT(*) AS rows
FROM public.payments
GROUP BY payment_method
ORDER BY payment_method;

SELECT
    COUNT(*) FILTER (WHERE order_id IS NULL) AS null_order_ids,
    COUNT(*) FILTER (WHERE amount IS NULL) AS null_amounts,
    COUNT(*) FILTER (WHERE status IS NULL) AS null_statuses,
    COUNT(*) FILTER (WHERE created_at IS NULL) AS null_created_at,
    COUNT(*) FILTER (WHERE amount <> round(amount::numeric, 2)::double precision)
        AS amounts_with_more_than_two_decimal_places,
    MAX(length(payment_method)) AS max_payment_method_length,
    MAX(length(transaction_id)) AS max_transaction_id_length
FROM public.payments;

SELECT order_id, COUNT(*) AS payment_attempts
FROM public.payments
GROUP BY order_id
ORDER BY order_id;

SELECT id, order_id, status, payment_method, amount, created_at
FROM public.payments
ORDER BY id
LIMIT 100;

SELECT id,
       'PAY-' || CASE WHEN 10000 + id < 100000
                      THEN lpad((10000 + id)::text, 5, '0')
                      ELSE (10000 + id)::text
                 END AS candidate_payment_id
FROM public.payments
ORDER BY id
LIMIT 100;

SELECT MAX(id) AS max_payment_id
FROM public.payments;

SELECT pg_get_serial_sequence('public.payments', 'id') AS id_sequence;

SELECT last_value, is_called
FROM public.payments_id_seq;