-- =====================================================================
--  КР1 «Фермерский рынок» — схема базы данных PostgreSQL
--  Сущности: покупатели (customers) и заказы (orders), связь 1 : N
-- =====================================================================

DROP TABLE IF EXISTS orders CASCADE;
DROP TABLE IF EXISTS customers CASCADE;

-- ---------------------------------------------------------------------
-- Сущность «Покупатель»
-- ---------------------------------------------------------------------
CREATE TABLE customers
(
    id         SERIAL PRIMARY KEY,                          -- PRIMARY KEY (серия)
    name       VARCHAR(100) NOT NULL,                       -- NOT NULL
    phone      VARCHAR(20)  NOT NULL UNIQUE,                -- NOT NULL + UNIQUE
    email      VARCHAR(100) NOT NULL UNIQUE,                -- NOT NULL + UNIQUE
    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- ---------------------------------------------------------------------
-- Сущность «Заказ покупателя» (основная сущность)
-- ---------------------------------------------------------------------
CREATE TABLE orders
(
    id            SERIAL PRIMARY KEY,                           -- PRIMARY KEY
    customer_id   INTEGER                NOT NULL,              -- NOT NULL
    order_date    DATE                   NOT NULL DEFAULT CURRENT_DATE,
    status        VARCHAR(20)            NOT NULL DEFAULT 'CREATED',
    total_price   NUMERIC(12, 2)         NOT NULL CHECK (total_price > 0),  -- CHECK
    delivery_type VARCHAR(30)            NOT NULL,
    comment       VARCHAR(255),

    -- FOREIGN KEY -> customers(id), связь 1 : N
    CONSTRAINT fk_orders_customer
        FOREIGN KEY (customer_id) REFERENCES customers (id)
            ON UPDATE CASCADE
            ON DELETE RESTRICT,                                 -- нельзя удалить покупателя с заказами

    -- Статус только из фиксированного набора значений
    CONSTRAINT ck_orders_status
        CHECK (status IN ('CREATED', 'CONFIRMED', 'PROCESSING', 'COMPLETED', 'CANCELLED')),

    -- Тип доставки только из фиксированного набора значений
    CONSTRAINT ck_orders_delivery
        CHECK (delivery_type IN ('PICKUP', 'COURIER', 'POST'))
);

-- Индексы для ускорения поиска и фильтрации
CREATE INDEX idx_orders_customer_id ON orders (customer_id);
CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_order_date ON orders (order_date);

-- Комментарии к колонкам
COMMENT ON TABLE customers IS 'Покупатели фермерского рынка';
COMMENT ON TABLE orders IS 'Заказы покупателей (основная сущность)';
COMMENT ON COLUMN orders.customer_id IS 'Внешний ключ на покупателя (связь 1:N)';
COMMENT ON COLUMN orders.status IS 'Статус заказа (enum OrderStatus в Java)';
