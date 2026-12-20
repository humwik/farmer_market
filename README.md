# КР1 — «Фермерский рынок»

Консольная информационная система управления **заказами покупателей**.
Java + JDBC + PostgreSQL + Apache POI (экспорт в Excel).

Архитектура:

```text
Console UI (Main)
      ↓
  Service (бизнес-правила, валидация)
      ↓
 Repository (JDBC: Connection / PreparedStatement / ResultSet)
      ↓
   PostgreSQL  (customers, orders)
```

---

## 1. Структура проекта

```text
farmer_market/
├── backend/                                — Spring Boot API: авторизация и учётные записи
│   └── src/main/
│       ├── java/ru/mirea/farmermarket/
│       │   ├── controller/                  — REST-контроллеры
│       │   ├── service/                     — бизнес-логика и транзакции
│       │   ├── repository/                  — Spring Data JPA и запросы к PostgreSQL
│       │   ├── domain/                      — JPA-сущности и enum
│       │   ├── dto/                         — входные и выходные модели REST API
│       │   ├── security/                    — JWT, роли, текущий пользователь, пароли
│       │   ├── filter/                      — поиск и безопасная фильтрация
│       │   ├── error/                       — единая обработка ошибок
│       │   └── config/                      — Spring Security, OpenAPI и параметры приложения
│       └── resources/db/migration/          — SQL-миграции Flyway
├── javafx-client/                           — настольный клиент КР2
├── pom.xml                                  — Maven-конфигурация консольной версии КР1
├── README.md                                — инструкция, ER-диаграмма, ответы к защите
├── run.ps1                                  — запуск приложения (UTF-8, свойства JVM)
├── reset-db.ps1                             — сброс базы к тестовым данным
├── test-input.txt                           — демо-сценарий ввода для защиты
├── docs/
│   ├── er-diagram.svg                       — ER-диаграмма (картинка для сдачи)
│   └── er-diagram.mmd                       — ER-диаграмма (исходник Mermaid)
├── sql/
│   ├── schema.sql                           — создание таблиц (PK, FK, NOT NULL, UNIQUE, CHECK)
│   └── seed.sql                             — тестовые данные (6 покупателей, 12 заказов)
├── src/main/resources/
│   ├── db.properties                        — параметры подключения к БД
│   └── log4j2.xml                           — конфигурация логирования Apache POI
├── src/main/java/ru/mirea/farmermarket/
│   ├── Main.java                            — консольное меню (без SQL)
│   ├── model/
│   │   ├── Customer.java                    — сущность «Покупатель»
│   │   ├── Order.java                       — основная сущность «Заказ»
│   │   ├── OrderStatus.java                 — enum статусов
│   │   └── DeliveryType.java                — enum способов доставки
│   ├── repository/
│   │   ├── Repository.java                  — интерфейс (обобщённый, <T>)
│   │   ├── CustomerRepository.java          — SQL по покупателям
│   │   └── OrderRepository.java             — SQL по заказам, поиск/фильтр/статистика
│   ├── service/
│   │   ├── CustomerService.java             — правила по покупателям
│   │   ├── OrderService.java                — 5 бизнес-правил, поиск/фильтр/сортировка
│   │   └── OrderStatistics.java             — DTO статистики
│   ├── exception/
│   │   ├── EntityNotFoundException.java     — сущность не найдена
│   │   └── BusinessException.java           — нарушение бизнес-правила
│   └── util/
│       ├── DatabaseManager.java             — Connection, db.properties, создание схемы
│       ├── Exporter.java                    — интерфейс экспорта (полиморфизм)
│       ├── ExcelExporter.java               — выгрузка в .xlsx (Apache POI)
│       ├── CsvExporter.java                 — выгрузка в .csv
│       └── TablePrinter.java                — вывод таблиц в консоль
└── export/                                  — созданные файлы выгрузки
```

---

## 2. Схема базы данных

Связь **Customer 1 — N Order**: один покупатель может иметь много заказов.

```mermaid
erDiagram
    CUSTOMERS ||--o{ ORDERS : "оформляет"
    CUSTOMERS {
        SERIAL id PK
        VARCHAR name "NOT NULL"
        VARCHAR phone "NOT NULL UNIQUE"
        VARCHAR email "NOT NULL UNIQUE"
        TIMESTAMP created_at
    }
    ORDERS {
        SERIAL id PK
        INTEGER customer_id FK "NOT NULL"
        DATE order_date "NOT NULL"
        VARCHAR status "NOT NULL CHECK"
        NUMERIC total_price "NOT NULL CHECK > 0"
        VARCHAR delivery_type "NOT NULL CHECK"
        VARCHAR comment
    }
```

Текстовая версия:

```text
+-------------+          +-------------+
|  customers  |          |   orders    |
+-------------+          +-------------+
| id        PK|<----+    | id        PK|
| name        |     +----| customer_id FK, NOT NULL
| phone  UNIQ |          | order_date  |
| email  UNIQ |          | status      |
+-------------+          | total_price |
        1                | delivery_type
        |                | comment     |
        | N              +-------------+
```

Ограничения в `sql/schema.sql`:

| Тип | Где |
|---|---|
| `PRIMARY KEY` | `customers.id`, `orders.id` |
| `FOREIGN KEY` | `orders.customer_id → customers.id` (`ON DELETE RESTRICT`) |
| `NOT NULL` | все ключевые колонки |
| `UNIQUE` | `customers.phone`, `customers.email` |
| `CHECK` | `total_price > 0`, значения `status` и `delivery_type` |

**ER-диаграмма отдельными файлами (для сдачи):**

- `docs/er-diagram.svg` — готовая картинка, открывается в любом браузере;
- `docs/er-diagram.mmd` — исходник Mermaid (можно перерисовать в draw.io / mermaid.live);
- в этом README выше — встроенная mermaid-версия.

---

## 3. Бизнес-правила (все 5 — в `OrderService.java`)

| № | Правило | Где реализовано |
|---|---|---|
| 1 | Нельзя создать заказ без покупателя (`customer_id <= 0`) | `OrderService.create()` |
| 2 | Нельзя создать заказ с несуществующим `customer_id` | `OrderService.create()` + `customerExists()` |
| 3 | Сумма заказа должна быть больше 0 | `OrderService.create()` / `update()` |
| 4 | Нельзя изменить отменённый или завершённый заказ | `OrderService.update()` (статус `isFinal()`) |
| 5 | Нельзя удалить завершённый заказ (`COMPLETED`) | `OrderService.delete()` |

Дополнительно: нельзя удалить покупателя, у которого есть заказы (FK `RESTRICT`).

Правила выбрасывают `BusinessException` с номером правила, `Main` ловит его и печатает сообщение.

---

## 4. Поиск / фильтрация / сортировка

**Поиск (3 способа, нужно минимум 2):**
1. по номеру заказа (диапазон `id BETWEEN ? AND ?`)
2. по `customer_id`
3. по дате заказа (`order_date = ?`)

**Фильтрация (3 фильтра, нужно минимум 2):**
1. по статусу (`status = ?`)
2. по типу доставки (`delivery_type = ?`)
3. по диапазону суммы (`total_price BETWEEN ? AND ?`)

**Сортировка (2 поля × 2 направления):**
- по сумме: дешёвые → дорогие / дорогие → дешёвые
- по дате: старые → новые / новые → старые

Сортировка выполняется в Java через **Stream API** и `Comparator` — демонстрация
коллекций, лямбд и потоковой обработки:

```java
return orders.stream()
        .sorted(finalComparator)                 // Comparator.comparing(Order::getTotalPrice)
        .collect(Collectors.toList());
```

**Статистика (8 показателей):** всего покупателей, всего заказов, количество по каждому
из 5 статусов, общая сумма, средний чек, минимальный и максимальный заказ + разбивка
сумм по покупателям (`JOIN ... GROUP BY`).

---

## 5. JDBC: как это устроено

Все запросы — параметризованные, `SQL-инъекции` исключены, ресурсы закрываются
автоматически через **try-with-resources**:

```java
private static final String SQL_FIND_BY_CUSTOMER =
        "SELECT id, customer_id, order_date, status, total_price, delivery_type, comment "
                + "FROM orders WHERE customer_id = ? ORDER BY order_date";

try (Connection connection = DatabaseManager.getConnection();
     PreparedStatement statement = connection.prepareStatement(SQL_FIND_BY_CUSTOMER)) {

    statement.setInt(1, customerId);              // параметр, а не конкатенация строк

    try (ResultSet rs = statement.executeQuery()) {
        while (rs.next()) {
            result.add(map(rs));
        }
    }
}
```

Три обязательных объекта JDBC:
- `Connection` — соединение (`DriverManager.getConnection(url, user, password)`);
- `PreparedStatement` — запрос с плейсхолдерами `?`;
- `ResultSet` — курсор результата (`rs.next()`, `rs.getInt()`, `rs.getString()`).

### Statement или PreparedStatement? (вопрос на защите)

| | `Statement` | `PreparedStatement` |
|---|---|---|
| Подготовка | запрос создаётся и компилируется при каждом вызове | запрос **компилируется один раз**, затем переиспользуется |
| Параметры | только конкатенация строк: `"... WHERE id = '" + id + "'"` | плейсхолдеры `?` + `setInt/setString/setBigDecimal` |
| SQL-инъекции | **уязвим**: `"' OR '1'='1"` превращает фильтр в условие-истину | **безопасен**: значение уходит отдельно от текста запроса, БД не исполняет его как код |
| Производительность | ниже (повторный парсинг и план запроса) | выше (план запроса кэшируется) |
| спецсимволы `%`, `'`, `_` | нужно экранировать руками | экранирование не нужно |
| где в проекте | только `Statement` для выполнения **скриптов** схемы (`DatabaseManager.executeScript`) | **все** рабочие запросы — оба репозитория |

Пример из проекта (`CustomerRepository`):

```java
// Неправильно (в проекте такого нет):
//   "SELECT * FROM customers WHERE phone = '" + phone + "'"

// Правильно:
private static final String SQL_SELECT_BY_NAME =
        "SELECT id, name, phone, email FROM customers WHERE LOWER(name) LIKE LOWER(?) ORDER BY id";

try (Connection connection = DatabaseManager.getConnection();
     PreparedStatement statement = connection.prepareStatement(SQL_SELECT_BY_NAME)) {
    statement.setString(1, "%" + namePart + "%");   // маска подставляется параметром
    try (ResultSet rs = statement.executeQuery()) {
        while (rs.next()) {
            result.add(map(rs));
        }
    }
}
```

### Обработка ошибок (Часть 3 задания)

Программа **не завершается** при некорректном вводе — все ошибки ловятся
и возвращают пользователя в текущее меню:

| Ситуация | Как обработана | Где |
|---|---|---|
| Текст вместо числа (`abc` вместо ID) | цикл повторного запроса + сообщение `Ошибка: 'abc' не является целым числом` | `Main.readInt()`, `readBigDecimal()` |
| Нет записи с указанным ID | `EntityNotFoundException` → `! Заказ с идентификатором '99' не найден(а)` | `exception/EntityNotFoundException.java`, ловится в `Main.safe()` |
| Нарушение бизнес-правила | `BusinessException` → `! Правило №N: ...` | `OrderService`, ловится в `Main.safe()` |
| Ошибка подключения к БД | проверка `DatabaseManager.isAvailable()` до старта + понятная подсказка | `Main.main()` |
| Ошибка выполнения SQL | `SQLException` → `! Ошибка SQL: ...` | ловится в `Main.safe()` |
| Неверный статус / дата / сумма | повторный запрос с перечислением допустимых значений | `readStatus()`, `readDate()`, `readDelivery()` |

Каждое подменю зациклено: после операции (в том числе после ошибки)
программа возвращается **в то же меню**, а не завершается и не выбрасывает
в главное меню. Выход из подменю — пункт `0. Назад`.

---

## 6. Запуск

### Требования

На компьютере уже установлено и настроено:

| Компонент | Версия | Путь |
|---|---|---|
| JDK | Temurin 17.0.20 | `C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot` (`JAVA_HOME`) |
| Maven | 3.9.16 | `C:\Tools\apache-maven-3.9.16\bin` (в `PATH`) |
| PostgreSQL | 18.3 | служба `postgresql-x64-18`, база `farmer_market` |

Проект собирается под Java 8 (`maven.compiler.source/target = 8`), поэтому классы
запускаются и на более новых JDK.

### Шаг 1. Создать базу

```powershell
& 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -U postgres -h localhost -c "CREATE DATABASE farmer_market;"
```

Схему и тестовые данные приложение создаст само при первом запуске
(`DatabaseManager.ensureSchema()` выполняет `sql/schema.sql` и `sql/seed.sql`).

Можно создать вручную:

```powershell
& 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -U postgres -h localhost -d farmer_market -f sql\schema.sql
& 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -U postgres -h localhost -d farmer_market -f sql\seed.sql
```

### Шаг 2. Настроить подключение

`src/main/resources/db.properties`:

```properties
db.url=jdbc:postgresql://localhost:5432/farmer_market
db.user=postgres
db.password=postgres
```

### Шаг 3. Собрать и запустить

```powershell
# компиляция
mvn -q compile

# запуск приложения
mvn -q compile exec:java

# или через скрипт (ставит кодировку UTF-8 и свойства JVM)
.\run.ps1
```

> `run.ps1` сохранён в UTF-8 с BOM — иначе Windows PowerShell 5 читает кириллицу
> в скрипте как CP1251 и выдаёт ошибку синтаксиса.

### Шаг 4. Экспорт Excel

Пункт меню `7. Экспорт данных` → `1. Excel (.xlsx)` → файл появится в `export/farmer_market_<дата>.xlsx`
(два листа: «Покупатели» и «Заказы»).

### Шаг 5. Демо-сценарий для защиты

Файл `test-input.txt` — готовая последовательность ввода, которая прогоняет
приложение по всем пунктам меню и показывает все 5 бизнес-правил.

Сначала сбросьте базу (иначе id созданной записи будут отличаться от ожидаемых):

```powershell
.\reset-db.ps1
cmd /c "mvn -q compile exec:java < test-input.txt"
```

Сценарий последовательно выполняет: показ покупателей (с поиском по имени)
и заказов → поиск по покупателю №3 → поиск по номерам заказов 5…7 →
фильтр `CONFIRMED` → фильтр по сумме 1000…5000 → фильтр `POST` →
сортировку по сумме и по дате → статистику → экспорт в Excel → просмотр таблиц БД →
нарушение правил №1…№5 → создание и удаление заказа → создание покупателя →
дубликат телефона (проверка `UNIQUE`) → удаление покупателя.

Каждое подменю в сценарии закрывается вводом `0` (пункт «Назад»),
после ошибки программа остаётся в том же подменю.

После запуска база возвращается в исходное состояние: 6 покупателей, 12 заказов.

> В демо-сценарии удаляются заказ **№13** и покупатель **№7** — эти номера
> появляются только на свеже-засеянной базе (id растут с каждым созданием).
> Если запускаете повторно, либо сбросьте базу командой ниже, либо при удалении
> введите фактический id из предыдущего вывода.

Если нужно сбросить данные полностью:

```powershell
& 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -U postgres -h localhost -d farmer_market -c "DROP TABLE IF EXISTS orders CASCADE; DROP TABLE IF EXISTS customers CASCADE;"
```

---

## 7. Тестовые данные

- **6 покупателей** (требуется минимум 5);
- **12 заказов** (требуется минимум 10);
- **5 статусов**: `CREATED`, `CONFIRMED`, `PROCESSING`, `COMPLETED`, `CANCELLED` (требуется 3);
- **3 типа доставки**: `PICKUP`, `COURIER`, `POST`;
- даты разбросаны по августу–сентябру 2026, суммы от 450 до 9999 руб. —
  удобно показывать поиск, фильтры и сортировку.

Проверочные примеры для защиты:

```text
Поиск по покупателю 3   → заказы №5 и №6
Фильтр COMPLETED        → заказы №4, №7, №10
Фильтр по сумме 1000..5000 → заказы №2, №6, №9, №12
Сортировка по сумме ↑   → №5 (450.75) первый, №8 (9999.99) последний
Изменить заказ №7       → ошибка: Правило №4 (COMPLETED)
Удалить заказ №4        → ошибка: Правило №5 (COMPLETED)
Создать заказ без клиента → ошибка: Правило №1
```

---

## 8. ООП в проекте (что говорить на защите)

| Элемент | Где в коде |
|---|---|
| **Классы** | `Customer`, `Order`, сервисы, репозитории |
| **Интерфейс** | `Repository<T>` (обобщённый), `Exporter` |
| **Enum** | `OrderStatus`, `DeliveryType` (с методами `getLabel()`, `isFinal()`, `fromString()`) |
| **Полиморфизм** | `Repository<Customer>` vs `Repository<Order>`; `Exporter exporter = new ExcelExporter()` / `new CsvExporter()`; лямбда в `ParamBinder` |
| **Инкапсуляция** | поля приватные, доступ через геттеры/сеттеры |
| **Наследование** | `BusinessException extends RuntimeException`, `EntityNotFoundException extends RuntimeException` |
| **Коллекции** | `List`, `ArrayList`, `Collections.singletonList`, `Map`, `LinkedHashMap`, `EnumMap` |
| **Stream API** | `OrderService.sort()`: `orders.stream().sorted(comparator).collect(Collectors.toList())` |
| **Лямбды / методы-ссылки** | `Comparator.comparing(Order::getTotalPrice)`, `ParamBinder`, `MenuAction` в `Main` |
| **Исключения** | свои `BusinessException` / `EntityNotFoundException` (наследники `RuntimeException`) + обработка `SQLException` в `Main.safe()` |
| **Многослойность** | `Main (Console UI)` → `Service` → `Repository (JDBC)` → `PostgreSQL`; SQL только в репозиториях |

---

## 9. Меню приложения

Главное меню:

```text
-----------------------------------------
1. Покупатели
2. Заказы (CRUD)
3. Поиск заказов
4. Фильтрация заказов
5. Сортировка заказов
6. Статистика
7. Экспорт данных
8. Вывести таблицы базы данных
0. Выход
-----------------------------------------
Выберите действие:
```

Каждый пункт 1–5 и 7 открывает **подменю**, которое зациклено: после выполнения
операции (и после ошибки) программа возвращается в это же подменю.
Выход — пункт `0. Назад`:

```text
--- Заказы ---
1. Показать все заказы
2. Найти заказ по ID
3. Создать заказ
4. Изменить заказ
5. Удалить заказ
0. Назад
Действие:
```

Примеры подменю: «Поиск» (по номеру заказа / по ID покупателя / по дате),
«Фильтрация» (по статусу / по типу доставки / по диапазону суммы),
«Сортировка» (по сумме / по дате × направление), «Экспорт» (Excel / CSV).

---

## 10. Чек-лист требований КР1 → где выполнено

| Требование задания | Статус | Где |
|---|---|---|
| **Часть 1.** JDBC-подключение к PostgreSQL | ✅ | `DatabaseManager`, `db.properties` |
| Интерактивное главное меню по предметной области | ✅ | `Main.printMainMenu()` |
| Возврат в меню после операции, программа не завершается | ✅ | циклы `while (inMenu)` в каждом подменю |
| Многослойность `Console UI → Service → Repository → PostgreSQL` | ✅ | SQL только в `repository/` |
| SQL не в консольном меню | ✅ | в `Main.java` нет ни одного запроса |
| **Часть 2.** Две связанные сущности | ✅ | `Customer` + `Order`, связь 1:N |
| Одна сущность — участник предметной области | ✅ | `Customer` (покупатель) |
| 8 операций CRUD над основной сущностью | ✅ | меню «2. Заказы» (создание, все, по ID, изменение, удаление, поиск, фильтр, сортировка) |
| Минимум один `enum` | ✅ | `OrderStatus` + `DeliveryType` |
| **Часть 3.** 5 бизнес-правил в Java-коде | ✅ | `OrderService` (правила №1–№5) |
| Нет аварийного завершения при ошибках ввода | ✅ | таблица в разделе 5 «Обработка ошибок» |
| **Часть 4.** Минимум 2 способа поиска | ✅ **3** | номер заказа, `customer_id`, дата |
| Минимум 2 фильтра | ✅ **3** | статус, тип доставки, диапазон суммы |
| Минимум 2 сортировки | ✅ | по сумме и по дате, ×2 направления, через Stream API |
| Статистика: отдельный пункт, ≥5 показателей | ✅ **8** + разбивка по покупателям | меню «6» |
| Экспорт `.xlsx` (`.csv` дополнительно) | ✅ | Apache POI, 2 листа |
| ООП: классы, инкапсуляция, `private`, конструкторы | ✅ | `model/`, `service/`, `repository/` |
| Минимум один интерфейс | ✅ **2** | `Repository<T>`, `Exporter` |
| Полиморфизм | ✅ | реализации `Repository`, `Exporter`, лямбды |
| Коллекции | ✅ | `List`, `Map`, `EnumMap`, `Comparator` |
| Собственные исключения | ✅ | `BusinessException`, `EntityNotFoundException` |
| JDBC: `Connection`, `PreparedStatement`, `ResultSet`, try-with-resources | ✅ | оба репозитория |
| Параметризованные запросы (без конкатенации) | ✅ | плейсхолдеры `?` во всех запросах |
| 2 связанные таблицы: PK, FK, NOT NULL, UNIQUE, ограничения значений | ✅ | `sql/schema.sql` |
| ≥5 покупателей, ≥10 записей, ≥3 статуса | ✅ | 6 / 12 / 5 статусов |
| Данные позволяют показать поиск, фильтр, сортировку | ✅ | `sql/seed.sql`, демо в `test-input.txt` |

## 11. Что представить на защиту

| № | Документ | Файл |
|---|---|---|
| 1 | Исходный код Java-проекта | `src/main/java/ru/mirea/farmermarket/` |
| 2 | Файл `pom.xml` | `pom.xml` |
| 3 | SQL-скрипт создания базы | `sql/schema.sql` + `sql/seed.sql` |
| 4 | ER-диаграмма | `docs/er-diagram.svg` (+ `.mmd`, mermaid в этом README) |
| 5 | Экспортированный Excel-файл | `export/farmer_market_*.xlsx` |
| 6 | Инструкция по запуску | `README.md` (раздел 6) |
| 7 | Рабочее консольное приложение | `.\run.ps1` или `mvn compile exec:java` |

Полный перечень вопросов, которые нужно уметь объяснять (назначение классов,
инкапсуляция, интерфейсы, enum, полиморфизм, коллекции, исключения, JDBC,
Statement vs PreparedStatement, связи таблиц, бизнес-правила, CRUD,
поиск/фильтр/сортировка, экспорт) — разделы 3–5, 8 и 10 этого файла.

## 12. КР2 — JavaFX-клиент (`javafx-client/`)

Настольное приложение на JavaFX (Java 21) с **отдельным JDBC-подключением**
к той же базе `farmer_market` — детали в [`javafx-client/README.md`](javafx-client/README.md).

Подробный разбор кода по шагам (значения переменных, типичные ошибки, задания) —
в [`docs/kr2-code-walkthrough.md`](docs/kr2-code-walkthrough.md).

### Запуск КР2

```powershell
cd javafx-client
.\run.ps1        # либо mvn javafx:run
```

### Что добавлено в общий слой данных (переиспользуется КР1 и КР2)

| Изменение | Файл |
|---|---|
| Экспорт в конкретный файл (FileChooser) — новый метод интерфейса | `util/Exporter` (+ `ExcelExporter`, `CsvExporter`) |
| Комбинированный запрос «поиск + 2 фильтра» одним PreparedStatement | `repository/OrderRepository.findByCriteria` |
| Поиск заказов по части имени покупателя | `service/OrderService.searchByCustomerName` |
| Комбинированная операция для GUI: SQL-поиск/фильтры + сортировка в Java | `service/OrderService.findOrders` |

Консольная КР1 после этих изменений собирается и работает как раньше
(новые методы — дополнения, существующие не изменены).

## 13. КР3 — backend и web-интерфейс (`backend/`)

REST API на Spring Boot 3 и PostgreSQL построен по образцу проекта Student Hub.
Основная сущность — заказ покупателя (`CustomerOrder`), справочник — покупатели (`Customer`).
Подробное описание, бизнес-правила, API и умный фильтр — в [`backend/README.md`](backend/README.md).

Запуск (Docker Desktop должен быть запущен), из корня `farmer_market/`:

```powershell
.\backend\init-env.ps1        # создаёт .env с секретами (один раз)
.\backend\start-compose.ps1   # PostgreSQL + Spring Boot
```

| Назначение | Адрес |
|---|---|
| Web-интерфейс | http://localhost:8080/ |
| Swagger UI (ADMIN) | http://localhost:8080/swagger-ui.html |
| REST API | http://localhost:8080/api |
| Health | http://localhost:8080/actuator/health |
| PostgreSQL | jdbc:postgresql://localhost:55432/farmer_market |

## 14. КР4 — Android-клиент (`android-client/`)

Android-приложение на Java по теме «Фермерский рынок» работает с backend КР3 через
REST API (Retrofit + Gson + OkHttp). Эмулятор обращается к компьютеру по адресу
`http://10.0.2.2:8080/api/`, для физического устройства используется
`adb reverse tcp:8080 tcp:8080`.

```powershell
cd farmer_market\android-client
.\gradlew.bat assembleDebug        # APK в app/build/outputs/apk/debug/
.\gradlew.bat testDebugUnitTest    # unit-тесты
```

Подробности: экраны, структура, безопасное хранение refresh-токена, тесты и
возможные проблемы окружения — в [`android-client/README.md`](android-client/README.md).
#   f a r m e r _ m a r k e t  
 