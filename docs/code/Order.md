# `Order.java` — сущность «Заказ»

**Путь:** `src/main/java/ru/mirea/farmermarket/model/Order.java`
**Слой:** модель (данные)
**Роль:** хранит одну строку таблицы `orders`.

---

## 1. Общая идея

Таблица `orders`:

```sql
orders(id, customer_id, order_date, status, total_price, delivery_type, comment)
```

Класс `Order` — Java-представление этой строки. Он **не хранит объект
`Customer`**, а хранит только `customerId` — как в базе. Имя покупателя
интерфейс достаёт отдельно из `customersById`.

Почему так:

- модель повторяет структуру таблицы (легко объяснить);
- нет «циклических» ссылок `Order → Customer → Order`;
- один и тот же заказ можно читать без лишнего JOIN.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.model;` | Пакет моделей. |
| 2 | пустая | — |
| 3 | `import java.math.BigDecimal;` | Точный тип для денег. |
| 4 | `import java.time.LocalDate;` | Тип для даты без времени. |
| 5 | `import java.util.Objects;` | Для `Objects.hash(id)`. |
| 6 | пустая | — |
| 7–9 | Javadoc | «Основная сущность КР1 — заказ покупателя». |
| 10 | `public class Order {` | Класс заказа. |
| 11 | пустая | — |
| 12 | `private int id;` | Первичный ключ `orders.id`. `-1` = новый, ещё не сохранён. |
| 13 | `private int customerId;` | Внешний ключ `orders.customer_id → customers.id`. |
| 14 | `private LocalDate orderDate;` | Дата заказа, колонка `order_date DATE`. |
| 15 | `private OrderStatus status;` | Статус, колонка `status VARCHAR(20)`. В Java — enum, в БД — строка `CREATED` и т.п. |
| 16 | `private BigDecimal totalPrice;` | Сумма, колонка `total_price NUMERIC(12,2)`. |
| 17 | `private DeliveryType deliveryType;` | Доставка, колонка `delivery_type VARCHAR(30)`. |
| 18 | `private String comment;` | Комментарий, колонка `comment VARCHAR(255)`, может быть `NULL`. |
| 19 | пустая | — |
| 20–21 | `public Order(int id, int customerId, LocalDate orderDate, OrderStatus status, BigDecimal totalPrice, DeliveryType deliveryType, String comment) {` | Полный конструктор — для чтения из БД, когда id уже известен. |
| 22–28 | `this.id = id; this.customerId = customerId; ... this.comment = comment;` | Присваиваем каждый параметр полю. `this` обязателен: имена параметров совпадают с полями. |
| 29 | `}` | Конец конструктора. |
| 30 | пустая | — |
| 31–32 | `public Order(int customerId, LocalDate orderDate, OrderStatus status, BigDecimal totalPrice, DeliveryType deliveryType, String comment) {` | Конструктор для **нового** заказа — без id. |
| 33 | `this(-1, customerId, orderDate, status, totalPrice, deliveryType, comment);` | Вызывает полный конструктор с `id = -1`. |
| 34 | `}` | Конец. |
| 35 | пустая | — |
| 36–38 | `getId()` | Отдаёт id. Нужен таблице (колонка «№»), правилам №4/№5. |
| 39 | пустая | — |
| 40–42 | `setId(int id)` | Репозиторий вызывает после `INSERT ... RETURNING id`. |
| 43 | пустая | — |
| 44–46 | `getCustomerId()` | Отдаёт id покупателя. UI ищет по нему имя в `customersById`. |
| 47 | пустая | — |
| 48–50 | `setCustomerId(int customerId)` | Меняет ссылку на покупателя (редактирование). |
| 51 | пустая | — |
| 52–54 | `getOrderDate()` | Отдаёт дату. Используется в сортировке `Comparator.comparing(Order::getOrderDate)`. |
| 55 | пустая | — |
| 56–58 | `setOrderDate(LocalDate orderDate)` | Меняет дату. |
| 59 | пустая | — |
| 60–62 | `getStatus()` | Отдаёт статус. В правилах №4/№5 проверяется `isFinal()`. |
| 63 | пустая | — |
| 64–66 | `setStatus(OrderStatus status)` | Меняет статус (при редактировании). |
| 67 | пустая | — |
| 68–70 | `getTotalPrice()` | Отдаёт сумму. Используется в сортировке, статистике, экспорте. |
| 71 | пустая | — |
| 72–74 | `setTotalPrice(BigDecimal totalPrice)` | Меняет сумму. |
| 75 | пустая | — |
| 76–78 | `getDeliveryType()` | Отдаёт тип доставки. Показывается в таблице как русская подпись. |
| 79 | пустая | — |
| 80–82 | `setDeliveryType(DeliveryType deliveryType)` | Меняет доставку. |
| 83 | пустая | — |
| 84–86 | `getComment()` | Отдаёт комментарий (может быть `null`). |
| 87 | пустая | — |
| 88–90 | `setComment(String comment)` | Меняет комментарий. |
| 91 | пустая | — |
| 92 | `@Override` | Переопределяем `equals`. |
| 93 | `public boolean equals(Object o) {` | Сравнение заказов. |
| 94–96 | `if (this == o) return true;` | Тот же объект — сразу `true`. |
| 97–99 | `if (!(o instanceof Order)) return false;` | Другой тип или `null` — `false`. |
| 100 | `Order order = (Order) o;` | Приведение типа. |
| 101 | `return id == order.id;` | Сравниваем **только id** — как у `Customer`. |
| 102 | `}` | Конец `equals`. |
| 103 | пустая | — |
| 104 | `@Override` | Переопределяем `hashCode`. |
| 105–107 | `return Objects.hash(id);` | Хеш по id, согласован с `equals`. |
| 108 | пустая | — |
| 109 | Javadoc | «Красивая строка для таблицы в консоли». |
| 110 | `public String toTableRow() {` | Формирует строку для КР1 (консоль). |
| 111–113 | `String.format("%-5d %-6d %-12s %-12s %-14s %-11s %s", id, customerId, orderDate, status, totalPrice, deliveryType, comment == null ? "" : comment);` | `%-5d` — число шириной 5 с выравниванием влево; `%s` — строка. Если `comment == null`, подставляется пустая строка, иначе `String.format` напечатал бы `null`. |
| 114 | `}` | Конец `toTableRow`. |
| 115 | пустая | — |
| 116 | `@Override` | Переопределяем `toString`. |
| 117–119 | `return toTableRow();` | `toString()` просто делегирует в `toTableRow()` — одна реализация форматирования. |
| 120 | `}` | Конец класса. |

---

## 3. Переменные и объекты

### Поля и колонки БД

| Поле | Тип Java | Колонка БД | Пример |
|---|---|---|---|
| `id` | `int` | `orders.id` | `2` |
| `customerId` | `int` | `orders.customer_id` | `1` (Иванов) |
| `orderDate` | `LocalDate` | `orders.order_date` | `2026-09-05` |
| `status` | `OrderStatus` | `orders.status` | `CONFIRMED` |
| `totalPrice` | `BigDecimal` | `orders.total_price` | `3400.50` |
| `deliveryType` | `DeliveryType` | `orders.delivery_type` | `COURIER` |
| `comment` | `String` | `orders.comment` | `"Доставка к 18:00"` |

### Пример: заказ №2 из базы

```java
Order order = new Order(
        2,                          // id
        1,                          // customerId (Иванов)
        LocalDate.of(2026, 9, 5),   // orderDate
        OrderStatus.CONFIRMED,      // status
        new BigDecimal("3400.50"),  // totalPrice
        DeliveryType.COURIER,       // deliveryType
        "Доставка к 18:00"          // comment
);
```

Новый заказ до сохранения:

```java
Order fresh = new Order(5, LocalDate.now(), OrderStatus.CREATED,
        new BigDecimal("1500.50"), DeliveryType.COURIER, "Тест");
// fresh.getId() == -1
```

### Почему `BigDecimal`, а не `double`

```java
double a = 0.1 + 0.2;          // 0.30000000000000004
BigDecimal b = new BigDecimal("0.1").add(new BigDecimal("0.2"));
// 0.3 — точное десятичное значение
```

Деньги нельзя округлять «как получится»: в статистике суммы должны сходиться
копейка в копейку.

### Почему `LocalDate`, а не `String`

- можно сравнивать: `date1.isBefore(date2)`;
- можно прибавлять: `date.plusYears(1)`;
- формат для показа задаётся отдельно (`toString()` даёт `2026-09-05`).

---

## 4. Связи

```text
orders (таблица PostgreSQL)
        │ SELECT id, customer_id, order_date, status,
        │        total_price, delivery_type, comment
        ▼
OrderRepository.map(ResultSet)
        │ new Order(id, customerId, date, status, price, delivery, comment)
        ▼
Order (этот класс)
        ├── OrderService (правила №1–№5, сортировка, статистика)
        ├── OrderRepository.save/update (INSERT/UPDATE)
        ├── MainWindowController.ordersData (TableView)
        ├── OrderDialogController (форма)
        ├── StatisticsController (цифры)
        └── ExcelExporter / CsvExporter (выгрузка)
```

Связь с покупателем:

```text
Order.customerId = 1  ──►  customersById.get(1)  ──►  Customer(1, "Иванов...")
```

---

## 5. Что спросят на защите

**Почему в `Order` нет поля `Customer customer`?**
Модель повторяет таблицу, где хранится `customer_id`. Если положить объект
`Customer`, при чтении заказа придётся всегда делать JOIN, а при
сериализации/сравнении — тащить лишние данные. Имя берётся в UI по id.

**Почему `equals` по id, а не по всем полям?**
id — первичный ключ. Один id = одна запись, даже если сумму или статус
отредактировали.

**Что вернёт `getComment()`, если в БД `NULL`?**
`null`. Поэтому в таблице и экспорте есть проверки/подстановки.

**Почему `totalPrice` не `double`?**
Потому что `double` — двоичная дробь с погрешностью. Для денег используют
`BigDecimal` (или целые копейки).
