SELECT current_database() AS database_name;

SELECT COUNT(*) AS users_total
FROM public.users;

SELECT role, COUNT(*) AS rows
FROM public.users
GROUP BY role
ORDER BY role;

SELECT
    COUNT(*) FILTER (WHERE name IS NULL) AS null_names,
    COUNT(*) FILTER (WHERE email IS NULL) AS null_emails,
    COUNT(*) FILTER (WHERE role IS NULL) AS null_roles,
    COUNT(*) FILTER (WHERE created_at IS NULL) AS null_created_at,
    COUNT(*) FILTER (WHERE length(name) > 60) AS names_over_java_limit,
    COUNT(*) FILTER (WHERE length(email) > 120) AS emails_over_java_limit,
    COUNT(*) FILTER (WHERE length(password) > 100) AS hashes_over_java_limit
FROM public.users;

SELECT id, role, created_at
FROM public.users
ORDER BY id
LIMIT 50;

SELECT MAX(id) AS max_user_id
FROM public.users;

SELECT pg_get_serial_sequence('public.users', 'id') AS id_sequence;

SELECT last_value, is_called
FROM public.users_id_seq;