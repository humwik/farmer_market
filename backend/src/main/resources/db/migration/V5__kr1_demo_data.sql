-- Демонстрационные данные КР1 (sql/seed.sql) в формате КР3.
-- 6 покупателей и 12 заказов: видны поиск, фильтры, сортировка, приоритеты и архив.

INSERT INTO customers (name, phone, email) VALUES
    ('Иванов Пётр Сергеевич',    '+7-916-111-22-33', 'ivanov@mail.ru'),
    ('Сидорова Анна Викторовна', '+7-903-222-33-44', 'sidorova@yandex.ru'),
    ('Кузнецов Дмитрий Олегович', '+7-925-333-44-55', 'kuznetsov@gmail.com'),
    ('Смирнова Ольга Ивановна',  '+7-917-444-55-66', 'smirnova@list.ru'),
    ('Попов Артём Николаевич',   '+7-999-555-66-77', 'popov@bk.ru'),
    ('Волкова Мария Алексеевна', '+7-905-666-77-88', 'volkova@rambler.ru');

INSERT INTO orders (order_number, customer_id, order_date, status, total_price, delivery_type, comment, paid) VALUES
    ('ORD-2026-0001', 1, '2026-09-01', 'CREATED',    1250.00, 'PICKUP',  'Сборка заказа',       FALSE),
    ('ORD-2026-0002', 1, '2026-09-05', 'CONFIRMED',  3400.50, 'COURIER', 'Доставка к 18:00',    TRUE),
    ('ORD-2026-0003', 2, '2026-09-03', 'PROCESSING',  890.00, 'PICKUP',  NULL,                   TRUE),
    ('ORD-2026-0004', 2, '2026-09-10', 'COMPLETED',  5600.00, 'POST',    'Отправлен 11.09',      TRUE),
    ('ORD-2026-0005', 3, '2026-08-28', 'CANCELLED',   450.75, 'COURIER', 'Покупатель отменил',   FALSE),
    ('ORD-2026-0006', 3, '2026-09-12', 'CREATED',    2100.00, 'PICKUP',  NULL,                   FALSE),
    ('ORD-2026-0007', 4, '2026-09-02', 'COMPLETED',   780.00, 'PICKUP',  'Оплачено картой',      TRUE),
    ('ORD-2026-0008', 4, '2026-09-08', 'CONFIRMED',  9999.99, 'COURIER', 'Крупный заказ',        FALSE),
    ('ORD-2026-0009', 4, '2026-09-14', 'PROCESSING', 1500.00, 'POST',    NULL,                   FALSE),
    ('ORD-2026-0010', 5, '2026-09-06', 'COMPLETED',  3200.00, 'COURIER', 'Повторный заказ',      TRUE),
    ('ORD-2026-0011', 5, '2026-09-15', 'CANCELLED',   640.00, 'PICKUP',  'Нет товара',           FALSE),
    ('ORD-2026-0012', 6, '2026-09-13', 'CONFIRMED',  4300.25, 'POST',    'Хрупкое — аккуратно',  TRUE);

UPDATE orders
SET priority = CASE
    WHEN status IN ('COMPLETED', 'CANCELLED') THEN 'NOT_APPLICABLE'
    WHEN NOT paid AND total_price >= 5000 THEN 'URGENT'
    WHEN NOT paid THEN 'HIGH'
    WHEN status = 'PROCESSING' AND delivery_type = 'COURIER' THEN 'HIGH'
    WHEN total_price < 1000 THEN 'LOW'
    ELSE 'NORMAL'
END;

UPDATE orders SET archived = TRUE, archived_at = NOW() WHERE order_number = 'ORD-2026-0011';

INSERT INTO order_tag (order_id, tag) VALUES
    (2, 'курьер-вечер'),
    (4, 'отправлен'),
    (8, 'крупный'),
    (12, 'хрупкое');
