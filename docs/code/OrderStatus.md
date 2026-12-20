# `OrderStatus.java` — статусы заказа

**Путь:** `src/main/java/ru/mirea/farmermarket/model/OrderStatus.java`
**Слой:** модель (enum)
**Роль:** фиксированный набор статусов + русские подписи + проверка «финальный ли».

---

## 1. Общая идея

Статус — это не произвольная строка, а одно из пяти значений:
`CREATED`, `CONFIRMED`, `PROCESSING`, `COMPLETED`, `CANCELLED`.

Если бы статус был `String`, можно было бы случайно написать
`"COMPLETE"` или `"completed "` — и база/код разошлись бы. `enum` запрещает
такие опечатки на уровне компилятора.

В БД статус хранится строкой (`VARCHAR`), потому что PostgreSQL не знает
Java-классы. Преобразование туда-обратно делают `name()` и `fromString()`.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.model;` | Пакет моделей. |
| 2 | пустая | — |
| 3–7 | Javadoc | Поясняет: enum — обязательный элемент ООП в КР1; каждый элемент несёт русскую подпись. |
| 8 | `public enum OrderStatus {` | Объявление перечисления. |
| 9 | пустая | — |
| 10 | `CREATED("Создан"),` | Первый элемент. В скобках — аргумент конструктора `label`. |
| 11 | `CONFIRMED("Подтверждён"),` | Второй элемент. |
| 12 | `PROCESSING("В обработке"),` | Третий. |
| 13 | `COMPLETED("Завершён"),` | Четвёртый. |
| 14 | `CANCELLED("Отменён");` | Пятый и последний — поэтому `;`, а не запятая. |
| 15 | пустая | — |
| 16 | `private final String label;` | Поле у каждого элемента. `final` — после создания не меняется. |
| 17 | пустая | — |
| 18–20 | `OrderStatus(String label) { this.label = label; }` | Конструктор enum. Он **всегда приватный** (даже без слова `private`): снаружи `new OrderStatus(...)` нельзя. Вызывается только для констант выше. |
| 21 | пустая | — |
| 22–24 | `public String getLabel() { return label; }` | Отдаёт русскую подпись: `CREATED → "Создан"`. Используется в таблице и ComboBox. |
| 25 | пустая | — |
| 26–30 | Javadoc | «Безопасное превращение строки из БД в enum». |
| 31 | `public static OrderStatus fromString(String value) {` | Статический метод: можно звать `OrderStatus.fromString("CREATED")` без объекта. |
| 32–34 | `if (value == null) { throw new IllegalArgumentException("Статус заказа не задан"); }` | `null` нельзя передать в `valueOf` — была бы `NullPointerException` с непонятным текстом. Даём понятное исключение. |
| 35 | `return OrderStatus.valueOf(value.trim().toUpperCase());` | `trim()` убирает пробелы по краям, `toUpperCase()` приводит к верхнему регистру, `valueOf` ищет константу по имени. `" confirmed "` → `CONFIRMED`. |
| 36 | `}` | Конец `fromString`. |
| 37 | пустая | — |
| 38–40 | Javadoc | «Завершён ли заказ (правила №4 и №5)». |
| 41–43 | `public boolean isFinal() { return this == COMPLETED || this == CANCELLED; }` | `true` только для двух статусов. Именно это проверяет сервис перед редактированием/удалением. |
| 44 | `}` | Конец enum. |

---

## 3. Значения и подписи

| Константа | `getLabel()` | `isFinal()` | Смысл |
|---|---|---|---|
| `CREATED` | Создан | `false` | заказ только оформлен |
| `CONFIRMED` | Подтверждён | `false` | менеджер подтвердил |
| `PROCESSING` | В обработке | `false` | собирается/готовится |
| `COMPLETED` | Завершён | `true` | выдан покупателю, менять нельзя |
| `CANCELLED` | Отменён | `true` | отменён, менять нельзя |

Примеры:

```java
OrderStatus s = OrderStatus.fromString(" completed ");
// s == OrderStatus.COMPLETED
// s.getLabel() == "Завершён"
// s.isFinal() == true

OrderStatus.valueOf("НЕТ ТАКОГО");
// IllegalArgumentException: No enum constant ...
```

---

## 4. Связи

```text
orders.status (строка "CONFIRMED")
        │
        ▼
OrderRepository.map → OrderStatus.fromString(...)
        │
        ▼
Order.status
        ├── MainWindowController: status.getLabel() → таблица
        ├── OrderDialogController: ComboBox<OrderStatus>
        ├── OrderService: правило №4 (isFinal) и №5 (== COMPLETED)
        └── StatisticsController: countByStatus(...)
```

Обратное преобразование:

```text
OrderStatus.CONFIRMED.name()  →  "CONFIRMED"  →  параметр SQL
```

---

## 5. Что спросят на защите

**Зачем enum, если в БД всё равно строка?**
В БД — строка для хранения, в Java — enum для безопасности типов. Опечатку
`CONFIRMEDD` не пропустит компилятор.

**Что делает `fromString`?**
Приводит строку из БД к константе: обрезает пробелы, делает верхний регистр,
вызывает `valueOf`. Если значение `null` — понятное исключение.

**Почему `isFinal` — метод enum, а не проверка в сервисе?**
Потому что «финальность» — свойство самого статуса. Если завтра добавится
новый финальный статус, правится одно место — enum, а не все сервисы.

**Что будет при неизвестном статусе в БД?**
`IllegalArgumentException`. Это сигнал, что данные повреждены; приложение
покажет ошибку, а не тихо подставит `CREATED`.
