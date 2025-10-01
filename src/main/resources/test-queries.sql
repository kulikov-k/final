-- test-queries.sql
-- Файл с тестовыми SQL запросами для CRUD операций

-- =============================================
-- SELECT операции (Read) - 5 запросов
-- =============================================

-- 1. Список всех заказов за последние 7 дней с именем покупателя и описанием товара
SELECT
    o.id as order_id,
    o.date_order,
    c.first_name || ' ' || c.last_name as customer_name,
    p.description as product_description,
    o.quantity,
    p.price as unit_price,
    (o.quantity * p.price) as total_amount,
    os.name as status_name
FROM orders o
JOIN customer c ON o.customer_id = c.id
JOIN product p ON o.product_id = p.id
JOIN order_status os ON o.status_id = os.id
WHERE o.date_order >= CURRENT_DATE - INTERVAL '7 days'
ORDER BY o.date_order DESC;

-- 2. Топ-3 самых популярных товаров (по количеству заказов)
SELECT
    p.id,
    p.description,
    p.category,
    COUNT(o.id) as order_count,
    SUM(o.quantity) as total_quantity_sold
FROM product p
LEFT JOIN orders o ON p.id = o.product_id
GROUP BY p.id, p.description, p.category
ORDER BY total_quantity_sold DESC NULLS LAST, order_count DESC
LIMIT 3;

-- 3. Покупатели с общей суммой всех их заказов (агрегатная функция)
SELECT
    c.id,
    c.first_name || ' ' || c.last_name as customer_name,
    c.email,
    COUNT(o.id) as total_orders,
    COALESCE(SUM(o.quantity * p.price), 0) as total_spent
FROM customer c
LEFT JOIN orders o ON c.id = o.customer_id
LEFT JOIN product p ON o.product_id = p.id
GROUP BY c.id, c.first_name, c.last_name, c.email
ORDER BY total_spent DESC;

-- 4. Товары с низким запасом на складе (фильтрация)
SELECT
    id,
    description,
    price,
    quantity,
    category,
    CASE
        WHEN quantity < 5 THEN 'КРИТИЧЕСКИ НИЗКИЙ'
        WHEN quantity < 10 THEN 'НИЗКИЙ'
        ELSE 'НОРМАЛЬНЫЙ'
    END as stock_level
FROM product
WHERE quantity < 15  -- фильтрация по количеству
ORDER BY quantity ASC;

-- 5. Ежемесячная статистика продаж по категориям (агрегаты + группировка)
SELECT
    DATE_TRUNC('month', o.date_order) as month,
    p.category,
    COUNT(o.id) as orders_count,
    SUM(o.quantity) as total_quantity,
    SUM(o.quantity * p.price) as total_revenue,
    AVG(p.price) as avg_product_price
FROM orders o
JOIN product p ON o.product_id = p.id
GROUP BY DATE_TRUNC('month', o.date_order), p.category
ORDER BY month DESC, total_revenue DESC;

-- =============================================
-- UPDATE операции (Update) - 3 запроса
-- =============================================

-- 1. Обновление количества на складе при покупке
UPDATE product
SET quantity = quantity - 1
WHERE id = 1 AND quantity > 0;

-- 2. Повышение цен на товары определенной категории на 10%
UPDATE product
SET price = price * 1.10
WHERE category = 'Электроника';

-- 3. Обновление статуса заказа на "Доставлен" для старых заказов
UPDATE orders
SET status_id = (SELECT id FROM order_status WHERE name = 'Доставлен')
WHERE status_id = (SELECT id FROM order_status WHERE name = 'Отправлен')
AND date_order < CURRENT_DATE - INTERVAL '5 days';

-- =============================================
-- DELETE операции (Delete) - 2 запроса
-- =============================================

-- 1. Удаление клиентов без заказов
DELETE FROM customer
WHERE id NOT IN (SELECT DISTINCT customer_id FROM orders WHERE customer_id IS NOT NULL);

-- 2. Удаление устаревших корзины (заказов со статусом "Новый" старше 30 дней)
DELETE FROM orders
WHERE status_id = (SELECT id FROM order_status WHERE name = 'Новый')
AND date_order < CURRENT_DATE - INTERVAL '30 days';