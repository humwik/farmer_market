-- КР3: расширение таблиц КР1 полями REST API без потери данных.
-- Публичный UUID, признак активности/архива, приоритет, версия и аудит.

ALTER TABLE customers
    ADD COLUMN uuid       UUID,
    ADD COLUMN active     BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    ADD COLUMN version    BIGINT NOT NULL DEFAULT 0;

UPDATE customers SET uuid = gen_random_uuid() WHERE uuid IS NULL;

ALTER TABLE customers
    ALTER COLUMN uuid SET NOT NULL,
    ALTER COLUMN uuid SET DEFAULT gen_random_uuid(),
    ADD CONSTRAINT uq_customers_uuid UNIQUE (uuid);

CREATE INDEX idx_customers_name ON customers (name);
CREATE INDEX idx_customers_active ON customers (active);

ALTER TABLE orders
    ADD COLUMN uuid         UUID,
    ADD COLUMN order_number VARCHAR(50),
    ADD COLUMN paid         BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN priority     VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    ADD COLUMN archived     BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN archived_at  TIMESTAMP WITH TIME ZONE,
    ADD COLUMN archived_by  UUID REFERENCES app_user (id),
    ADD COLUMN created_by   UUID REFERENCES app_user (id),
    ADD COLUMN updated_by   UUID REFERENCES app_user (id),
    ADD COLUMN created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    ADD COLUMN updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    ADD COLUMN version      BIGINT NOT NULL DEFAULT 0;

UPDATE orders
SET uuid         = gen_random_uuid(),
    order_number = 'ORD-2026-' || LPAD(id::text, 4, '0'),
    paid         = (status = 'COMPLETED')
WHERE uuid IS NULL;

ALTER TABLE orders
    ALTER COLUMN uuid SET NOT NULL,
    ALTER COLUMN uuid SET DEFAULT gen_random_uuid(),
    ALTER COLUMN order_number SET NOT NULL,
    ADD CONSTRAINT uq_orders_uuid UNIQUE (uuid),
    ADD CONSTRAINT uq_orders_number UNIQUE (order_number),
    ADD CONSTRAINT ck_orders_priority CHECK (priority IN ('NOT_APPLICABLE', 'LOW', 'NORMAL', 'HIGH', 'URGENT'));

-- Приоритет вычисляется по тем же правилам, что PriorityCalculator в приложении.
UPDATE orders
SET priority = CASE
    WHEN status IN ('COMPLETED', 'CANCELLED') THEN 'NOT_APPLICABLE'
    WHEN NOT paid AND total_price >= 5000 THEN 'URGENT'
    WHEN NOT paid THEN 'HIGH'
    WHEN status = 'PROCESSING' AND delivery_type = 'COURIER' THEN 'HIGH'
    WHEN total_price < 1000 THEN 'LOW'
    ELSE 'NORMAL'
END;

CREATE INDEX idx_orders_archived ON orders (archived);
CREATE INDEX idx_orders_paid ON orders (paid);
CREATE INDEX idx_orders_priority ON orders (priority);
