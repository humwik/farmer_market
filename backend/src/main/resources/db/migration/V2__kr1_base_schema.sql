-- КР1 «Фермерский рынок»: базовые таблицы из sql/schema.sql.
-- Сохранены integer-идентификаторы КР1 и связь покупателя с заказами 1 : N.
-- Тип created_at уточнён до TIMESTAMP WITH TIME ZONE, чтобы совпасть с Java Instant.

CREATE TABLE customers (
    id         SERIAL PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    phone      VARCHAR(20)  NOT NULL UNIQUE,
    email      VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE orders (
    id            SERIAL PRIMARY KEY,
    customer_id   INTEGER        NOT NULL,
    order_date    DATE           NOT NULL DEFAULT CURRENT_DATE,
    status        VARCHAR(20)    NOT NULL DEFAULT 'CREATED',
    total_price   NUMERIC(12, 2) NOT NULL CHECK (total_price > 0),
    delivery_type VARCHAR(30)    NOT NULL,
    comment       VARCHAR(255),

    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers (id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    CONSTRAINT ck_orders_status CHECK (status IN ('CREATED', 'CONFIRMED', 'PROCESSING', 'COMPLETED', 'CANCELLED')),

    CONSTRAINT ck_orders_delivery CHECK (delivery_type IN ('PICKUP', 'COURIER', 'POST'))
);

CREATE INDEX idx_orders_customer_id ON orders (customer_id);
CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_order_date ON orders (order_date);
