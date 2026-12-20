# `DeliveryType.java` — способ доставки

**Путь:** `src/main/java/ru/mirea/farmermarket/model/DeliveryType.java`
**Слой:** модель (enum)
**Роль:** фиксированный набор способов доставки + русские подписи.

---

## 1. Общая идея

Второй enum предметной области. Устроен почти как `OrderStatus`, но без
`isFinal()`: у доставки нет «финального» состояния.

| Константа | В БД | В интерфейсе |
|---|---|---|
| `PICKUP` | `"PICKUP"` | Самовывоз |
| `COURIER` | `"COURIER"` | Курьер |
| `POST` | `"POST"` | Почта |

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.model;` | Пакет моделей. |
| 2 | пустая | — |
| 3–5 | Javadoc | «Второй enum предметной области — способ доставки». |
| 6 | `public enum DeliveryType {` | Объявление перечисления. |
| 7 | пустая | — |
| 8 | `PICKUP("Самовывоз"),` | Первый элемент; аргумент — русская подпись. |
| 9 | `COURIER("Курьер"),` | Второй. |
| 10 | `POST("Почта");` | Третий и последний — точка с запятой. |
| 11 | пустая | — |
| 12 | `private final String label;` | Поле подписи, неизменяемое. |
| 13 | пустая | — |
| 14–16 | `DeliveryType(String label) { this.label = label; }` | Приватный конструктор enum: вызывается только для констант. |
| 17 | пустая | — |
| 18–20 | `public String getLabel() { return label; }` | Отдаёт русский текст для UI. |
| 21 | пустая | — |
| 22 | `public static DeliveryType fromString(String value) {` | Преобразование строки из БД в константу. |
| 23–25 | `if (value == null) { throw new IllegalArgumentException("Тип доставки не задан"); }` | Понятная ошибка вместо `NullPointerException`. |
| 26 | `return DeliveryType.valueOf(value.trim().toUpperCase());` | `" courier "` → `COURIER`. |
| 27 | `}` | Конец `fromString`. |
| 28 | `}` | Конец enum. |

---

## 3. Значения и примеры

```java
DeliveryType d = DeliveryType.fromString("courier");
// d == DeliveryType.COURIER
// d.getLabel() == "Курьер"
// d.name() == "COURIER"  — это уйдёт в SQL-параметр
```

В форме заказа:

```java
deliveryCombo.setItems(FXCollections.observableArrayList(DeliveryType.values()));
// [PICKUP, COURIER, POST]
```

ComboBox показывает `getLabel()`, а в БД уходит `name()`.

---

## 4. Связи

```text
orders.delivery_type (строка "COURIER")
        │
        ▼
OrderRepository.map → DeliveryType.fromString(...)
        │
        ▼
Order.deliveryType
        ├── MainWindowController: getLabel() → таблица
        ├── OrderDialogController: ComboBox<DeliveryType>
        ├── OrderService: фильтр findByCriteria(deliveryType)
        └── OrderRepository: параметр SQL delivery_type = ?
```

---

## 5. Что спросят на защите

**Почему не хранить русскую подпись в БД?**
Потому что подпись — для интерфейса. В БД хранится стабильный код
(`COURIER`), который не зависит от языка и не ломается при смене текста.

**Чем `name()` отличается от `getLabel()`?**
`name()` — имя константы (`COURIER`), для SQL. `getLabel()` — русский текст
(«Курьер»), для человека.

**Что будет при `fromString("самовывоз")`?**
`IllegalArgumentException`: `valueOf` ищет только `PICKUP/COURIER/POST`.
Русские подписи в БД не хранятся — это осознанное решение.
