-- Таблица продуктов
CREATE TABLE IF NOT EXISTS product (
    id SERIAL PRIMARY KEY,
    description TEXT NOT NULL,
    price NUMERIC(10, 2) NOT NULL CHECK(price >= 0),
    quantity INT NOT NULL CHECK(quantity >= 0),
    category VARCHAR(50) NOT NULL
);

COMMENT ON COLUMN product.price IS 'Цена продукта';
COMMENT ON COLUMN product.quantity IS 'Количество на складе';

-- Таблица покупателей
CREATE TABLE IF NOT EXISTS customer (
    id SERIAL PRIMARY KEY,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    phone VARCHAR(15) UNIQUE NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL
);

COMMENT ON COLUMN customer.first_name IS 'Имя клиента';
COMMENT ON COLUMN customer.last_name IS 'Фамилия клиента';

-- Справочная таблица статусов заказов
CREATE TABLE IF NOT EXISTS order_status (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE
);

COMMENT ON COLUMN order_status.name IS 'Название статуса заказа';

-- Основная таблица заказов
CREATE TABLE IF NOT EXISTS orders (
    id SERIAL PRIMARY KEY,
    product_id INT REFERENCES product(id),
    customer_id INT REFERENCES customer(id),
    date_order TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    quantity INT NOT NULL CHECK(quantity > 0),
    status_id INT REFERENCES order_status(id)
);

COMMENT ON COLUMN orders.date_order IS 'Дата размещения заказа';
COMMENT ON COLUMN orders.status_id IS 'Идентификатор текущего статуса заказа';

-- Индексы
CREATE INDEX IF NOT EXISTS idx_product_fk ON orders(product_id);
CREATE INDEX IF NOT EXISTS idx_customer_fk ON orders(customer_id);
CREATE INDEX IF NOT EXISTS idx_date_order ON orders(date_order);