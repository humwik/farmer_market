# `OrderStatistics.java` — объект с готовыми цифрами статистики

**Путь:** `src/main/java/ru/mirea/farmermarket/service/OrderStatistics.java`
**Слой:** сервис (DTO — Data Transfer Object)
**Роль:** хранит результаты расчётов, чтобы передать их из сервиса в окно
статистики одним объектом.

---

## 1. Общая идея

Сервис мог бы возвращать `Map<String, Object>` или десяток отдельных значений.
Но удобнее — один класс с полями:

```java
OrderStatistics stats = orderService.getStatistics();
stats.getTotalOrders();       // 11
stats.getTotalCustomers();    // 6
stats.countBy(COMPLETED);     // 3
stats.getTotalPrice();        // 33221.49
```

`OrderStatistics` **ничего не считает** и не ходит в БД. Это «коробка»,
которую заполняет `OrderService`, а читает `StatisticsController`.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.service;` | Пакет сервисов. |
| 2 | пустая | — |
| 3 | `import java.math.BigDecimal;` | Точный тип для денег. |
| 4 | `import java.util.EnumMap;` | Специальная map для ключей-enum. |
| 5 | `import java.util.Map;` | Общий интерфейс map. |
| 6 | пустая | — |
| 7 | `import ru.mirea.farmermarket.model.OrderStatus;` | Ключи — статусы заказа. |
| 8 | пустая | — |
| 9–12 | Javadoc | «DTO, собирается сервисом и выводится консольным слоем». |
| 13 | `public class OrderStatistics {` | Обычный класс с полями и геттерами/сеттерами. |
| 14 | пустая | — |
| 15 | `private long totalCustomers;` | Всего покупателей. По умолчанию `0`. |
| 16 | `private long totalOrders;` | Всего заказов. По умолчанию `0`. |
| 17 | `private final Map<OrderStatus, Long> statusCounts = new EnumMap<>(OrderStatus.class);` | Счётчики по статусам. `EnumMap` — эффективная реализация, где ключи — константы enum. `final` — саму map нельзя заменить, но содержимое менять можно. |
| 18 | `private BigDecimal totalPrice = BigDecimal.ZERO;` | Сумма всех заказов. Инициализирована нулём, а не `null`. |
| 19 | `private BigDecimal averagePrice = BigDecimal.ZERO;` | Средний чек. |
| 20 | `private BigDecimal minPrice = BigDecimal.ZERO;` | Минимальный заказ. |
| 21 | `private BigDecimal maxPrice = BigDecimal.ZERO;` | Максимальный заказ. |
| 22 | пустая | — |
| 23–25 | `public long getTotalCustomers() { return totalCustomers; }` | Геттер: отдаёт число покупателей. |
| 26 | пустая | — |
| 27–29 | `public void setTotalCustomers(long totalCustomers) { this.totalCustomers = totalCustomers; }` | Сеттер: сервис записывает результат `customerRepository.count()`. |
| 30 | пустая | — |
| 31–33 | `getTotalOrders()` | Отдаёт число заказов. |
| 34 | пустая | — |
| 35–37 | `setTotalOrders(long totalOrders)` | Сервис записывает `orderRepository.count()`. |
| 38 | пустая | — |
| 39–42 | `public long countBy(OrderStatus status) { Long value = statusCounts.get(status); return value == null ? 0L : value; }` | Достаёт счётчик по статусу. Если статуса ещё нет в map — возвращает `0`, а не `null`. Это защита от `NullPointerException` в UI. |
| 43 | пустая | — |
| 44–46 | `public void setStatusCount(OrderStatus status, long count) { statusCounts.put(status, count); }` | Записывает счётчик. `long` автоматически упаковывается в `Long`. |
| 47 | пустая | — |
| 48–50 | `public Map<OrderStatus, Long> getStatusCounts() { return statusCounts; }` | Отдаёт всю map. Удобно для цикла по всем статусам. |
| 51 | пустая | — |
| 52–54 | `getTotalPrice()` | Сумма. |
| 55 | пустая | — |
| 56–58 | `setTotalPrice(BigDecimal totalPrice)` | Сервис записывает `aggregates.get("sum")`. |
| 59 | пустая | — |
| 60–62 | `getAveragePrice()` | Среднее. |
| 63 | пустая | — |
| 64–66 | `setAveragePrice(...)` | Из `aggregates.get("avg")`. |
| 67 | пустая | — |
| 68–70 | `getMinPrice()` | Минимум. |
| 71 | пустая | — |
| 72–74 | `setMinPrice(...)` | Из `aggregates.get("min")`. |
| 75 | пустая | — |
| 76–78 | `getMaxPrice()` | Максимум. |
| 79 | пустая | — |
| 80–82 | `setMaxPrice(...)` | Из `aggregates.get("max")`. |
| 83 | `}` | Конец класса. |

---

## 3. Поля и значения

| Поле | Тип | Значение для текущей базы | Откуда |
|---|---|---|---|
| `totalCustomers` | `long` | `6` | `customerRepository.count()` |
| `totalOrders` | `long` | `11` | `orderRepository.count()` |
| `statusCounts` | `EnumMap` | CREATED=2, CONFIRMED=3, PROCESSING=1, COMPLETED=3, CANCELLED=2 | `countByStatus` для каждого статуса |
| `totalPrice` | `BigDecimal` | `33221.49` | SQL `SUM` |
| `averagePrice` | `BigDecimal` | `3020.14` (после округления) | SQL `AVG` |
| `minPrice` | `BigDecimal` | `450.75` | SQL `MIN` |
| `maxPrice` | `BigDecimal` | `9999.99` | SQL `MAX` |

Пример заполнения:

```java
OrderStatistics stats = new OrderStatistics();
stats.setTotalCustomers(6);
stats.setTotalOrders(11);
stats.setStatusCount(OrderStatus.CONFIRMED, 3);
stats.setTotalPrice(new BigDecimal("33221.49"));

stats.countBy(OrderStatus.CONFIRMED);  // 3
stats.countBy(OrderStatus.PROCESSING); // 1
stats.countBy(OrderStatus.CANCELLED);  // 2
```

### Почему `EnumMap`

```java
new EnumMap<>(OrderStatus.class)
```

Внутри — массив по индексам констант, а не хеш-таблица. Быстрее и не даёт
добавить ключ, которого нет в enum. Идеально для «счётчик по каждому статусу».

### Почему `countBy` возвращает `0`, а не `null`

```java
Long value = statusCounts.get(status);   // может быть null
return value == null ? 0L : value;       // в UI всегда число
```

Иначе в `StatisticsController` пришлось бы писать проверки на `null` для
каждого статуса.

---

## 4. Связи

```text
OrderService.getStatistics()
   ├── new OrderStatistics()
   ├── setTotalCustomers(...)
   ├── setTotalOrders(...)
   ├── setStatusCount(status, count)   ← цикл по OrderStatus.values()
   ├── setTotalPrice / setAveragePrice / setMinPrice / setMaxPrice
   └── return stats

StatisticsController.initData(stats)
   ├── stats.getTotalOrders()
   ├── stats.getTotalCustomers()
   ├── stats.countBy(OrderStatus.CREATED)
   ├── stats.getTotalPrice()
   └── ...
```

---

## 5. Что спросят на защите

**Что такое DTO?**
Data Transfer Object — объект только для переноса данных между слоями.
У него нет бизнес-логики и SQL.

**Почему статистика не считается в контроллере?**
Контроллер — UI. Расчёты — бизнес-логика, её место в сервисе. Контроллер
только показывает готовые цифры.

**Зачем `EnumMap`, а не `HashMap`?**
Ключи — фиксированный enum. `EnumMap` компактнее и быстрее, не требует
`hashCode` для ключей.

**Почему деньги в `BigDecimal`, а не `double`?**
Суммы должны сходиться до копейки; `double` даёт погрешность.
