# 00. Архитектура: как файлы общаются между собой

> Это «карта местности». Начни с неё, чтобы понимать, куда смотреть дальше.
> Диаграммы даны в двух видах: **Mermaid** (красиво рендерится на GitHub)
> и **ASCII** (понятно в любом блокноте).

---

## 1. Три контура проекта

| Контур | Что внутри | Где работает |
|---|---|---|
| **JavaFX-клиент (КР2)** | `FarmerMarketFxApplication`, 4 контроллера, 4 FXML, `app.css` | обычный процесс на компьютере |
| **Общий слой данных (КР1 + КР2)** | модели, репозитории, сервисы, `DatabaseManager`, экспортёры | библиотека внутри JavaFX-клиента |
| **База данных** | PostgreSQL, база `farmer_market`, таблицы `customers`, `orders` | `localhost:5432` |
| **Docker-демо** | `student-hub` (backend + PostgreSQL) | контейнеры, порты `8080` и `5433` |

Важно: Docker-демо — **отдельная система из архива**. Она не общается с нашим
JavaFX-приложением и не использует базу `farmer_market`.

---

## 2. Общая схема (Mermaid)

```mermaid
flowchart TB
    subgraph UI["JavaFX-клиент (javafx-client)"]
        APP["FarmerMarketFxApplication"]
        MWF["main-window.fxml"]
        MWC["MainWindowController"]
        ODF["order-dialog.fxml"]
        ODC["OrderDialogController"]
        CDF["customer-dialog.fxml"]
        CDC["CustomerDialogController"]
        STF["statistics-window.fxml"]
        STC["StatisticsController"]
        CSS["css/app.css"]
    end

    subgraph CORE["Общий слой (src/main/java)"]
        OS["OrderService"]
        CS["CustomerService"]
        OR["OrderRepository"]
        CR["CustomerRepository"]
        STAT["OrderStatistics"]
        EXP["Exporter / ExcelExporter / CsvExporter"]
        DBM["DatabaseManager"]
        MOD["Customer, Order, OrderStatus, DeliveryType"]
    end

    PG[("PostgreSQL\nfarmer_market")]

    APP -->|"isAvailable, ensureSchema"| DBM
    APP -->|"load()"| MWF
    MWF -->|"fx:controller"| MWC
    MWC -->|"открывает"| ODF
    ODF --> ODC
    MWC -->|"открывает"| CDF
    CDF --> CDC
    MWC -->|"открывает"| STF
    STF --> STC
    CSS -.->|"stylesheets"| MWF
    CSS -.-> ODF
    CSS -.-> CDF
    CSS -.-> STF

    MWC --> OS
    MWC --> CS
    ODC --> OS
    CDC --> CS
    STC --> OS

    OS --> OR
    OS --> CR
    CS --> CR
    OS --> STAT
    MWC --> EXP

    OR --> DBM
    CR --> DBM
    OR --> MOD
    CR --> MOD
    DBM -->|"JDBC"| PG
```

---

## 3. Та же схема текстом (ASCII)

```text
                    ┌─────────────────────────────────────────────┐
                    │           JavaFX-клиент (КР2)               │
                    │                                             │
  app.css ────────► │  main-window.fxml ──► MainWindowController   │
                    │        │                     │              │
                    │        ├──► order-dialog.fxml ──► OrderDialogController
                    │        ├──► customer-dialog.fxml ──► CustomerDialogController
                    │        └──► statistics-window.fxml ──► StatisticsController
                    └──────────────────────┬──────────────────────┘
                                           │ вызовы методов
                                           ▼
                    ┌─────────────────────────────────────────────┐
                    │        Сервисы (бизнес-правила)             │
                    │   OrderService          CustomerService      │
                    └──────────────┬───────────────┬──────────────┘
                                   │               │
                                   ▼               ▼
                    ┌─────────────────────────────────────────────┐
                    │      Репозитории (SQL, PreparedStatement)    │
                    │   OrderRepository       CustomerRepository   │
                    └──────────────────────┬──────────────────────┘
                                           │ getConnection()
                                           ▼
                    ┌─────────────────────────────────────────────┐
                    │            DatabaseManager                   │
                    │  db.properties + env DB_URL/DB_USER/...      │
                    └──────────────────────┬──────────────────────┘
                                           │ JDBC
                                           ▼
                    ┌─────────────────────────────────────────────┐
                    │      PostgreSQL: база farmer_market          │
                    │      таблицы customers, orders                │
                    └─────────────────────────────────────────────┘
```

---

## 4. Кто кого вызывает: матрица

| Файл | Вызывает | Его вызывает |
|---|---|---|
| `FarmerMarketFxApplication` | `DatabaseManager`, `FXMLLoader` | JVM / JavaFX |
| `MainWindowController` | `OrderService`, `CustomerService`, `DatabaseManager` (диалоги), `Exporter` | `main-window.fxml` |
| `OrderDialogController` | `OrderService` | `order-dialog.fxml` |
| `CustomerDialogController` | `CustomerService` | `customer-dialog.fxml` |
| `StatisticsController` | `OrderService.getStatistics()` | `statistics-window.fxml` |
| `OrderService` | `OrderRepository`, `CustomerRepository`, `OrderStatistics` | контроллеры |
| `CustomerService` | `CustomerRepository` | контроллеры |
| `OrderRepository` | `DatabaseManager`, модели | `OrderService` |
| `CustomerRepository` | `DatabaseManager`, модель `Customer` | `CustomerService`, `OrderService` |
| `DatabaseManager` | `db.properties`, JDBC | все репозитории, `FarmerMarketFxApplication` |
| `ExcelExporter` / `CsvExporter` | модели, POI / файловая система | `MainWindowController` |
| `OrderStatistics` | `OrderStatus` | `OrderService`, `StatisticsController` |

---

## 5. Пять сценариев работы

### Сценарий 1. Запуск приложения

```text
run.ps1
  └─ mvn javafx:run
      └─ FarmerMarketFxApplication.start()
          ├─ DatabaseManager.isAvailable()
          │    └─ DriverManager.getConnection(...) → PostgreSQL
          ├─ DatabaseManager.ensureSchema()
          │    └─ tableExists("customers"), tableExists("orders")
          ├─ FXMLLoader.load("main-window.fxml")
          │    ├─ new MainWindowController()
          │    ├─ вставка @FXML-полей
          │    └─ initialize()
          │         ├─ loadCustomers() → CustomerService → CustomerRepository → SQL
          │         └─ reloadOrders()  → OrderService → OrderRepository → SQL
          └─ stage.show()
```

### Сценарий 2. Добавление заказа

```text
Кнопка «Добавить»
  └─ MainWindowController.onAddOrder()
      └─ openOrderDialog(null)
          ├─ FXMLLoader.load("order-dialog.fxml")
          ├─ OrderDialogController.initData(orderService, customers, null)
          └─ showAndWait()
              └─ пользователь заполнил форму → onSave()
                  ├─ валидация полей (пустое, дата, сумма, комментарий)
                  ├─ OrderService.create(customerId, date, price, delivery, comment)
                  │    ├─ правило №1: customerId > 0
                  │    ├─ правило №2: customerExists(customerId)
                  │    ├─ правило №3: price > 0
                  │    └─ OrderRepository.save(order) → INSERT ... RETURNING id
                  └─ approved = true; dialog.close()
      └─ onApply() → таблица перечитывается
          └─ ordersData.setAll(...) → TableView перерисовывается
```

### Сценарий 3. Поиск, фильтры и сортировка

```text
Кнопка «Применить»
  └─ MainWindowController.onApply()
      ├─ читает searchField, statusFilterCombo, deliveryFilterCombo,
      │         sortFieldCombo, sortDirectionCombo
      └─ OrderService.findOrders(text, status, delivery, field, direction)
          ├─ OrderRepository.findByCriteria(text, status, delivery)
          │    ├─ определяет режим: id / дата / имя
          │    ├─ собирает SQL с ?-параметрами
          │    └─ SELECT ... FROM orders [JOIN customers] WHERE ...
          └─ сортировка в Java (Comparator / Stream.sorted)
      └─ ordersData.setAll(result)
```

### Сценарий 4. Статистика

```text
Кнопка «Статистика»
  └─ MainWindowController.openStatistics()
      ├─ FXMLLoader.load("statistics-window.fxml")
      ├─ StatisticsController.initData(statistics)
      │    └─ OrderService.getStatistics()
      │         ├─ count()                          → всего заказов
      │         ├─ countByStatus(...)               → по статусам
      │         ├─ priceAggregates()                → SUM/AVG/MIN/MAX
      │         ├─ CustomerService.getAll()         → всего покупателей
      │         └─ sumGroupedByCustomer()           → LEFT JOIN + GROUP BY
      └─ showAndWait()
```

### Сценарий 5. Экспорт

```text
Кнопка «Экспорт»
  └─ MainWindowController.onExport()
      ├─ FileChooser.showSaveDialog(...)
      ├─ if (file == null) return;                  // отмена
      ├─ Exporter exporter = file.endsWith(".csv")
      │        ? new CsvExporter()
      │        : new ExcelExporter();
      └─ exporter.export(customers, orders, file.toPath())
          ├─ ExcelExporter → Apache POI → .xlsx
          └─ CsvExporter   → OutputStreamWriter + ';' + BOM → .csv
```

---

## 6. Правила слоёв (главное для защиты)

1. **FXML** не содержит логики — только разметку, `fx:id`, `onAction`.
2. **Контроллер** не пишет SQL и не знает про `Connection` — только вызывает сервис
   и показывает результат.
3. **Сервис** содержит бизнес-правила и переводит `SQLException` в
   `BusinessException` с понятным текстом.
4. **Репозиторий** — единственное место, где есть SQL, `PreparedStatement`,
   `ResultSet`.
5. **DatabaseManager** — единственное место, где создаётся `Connection`.
6. **Модели** не знают ни про UI, ни про SQL — это просто данные.
7. **Экспортёры** скрыты за интерфейсом `Exporter` — полиморфизм.

---

## 7. Отдельный контур: Docker-демо

```text
student-hub-suite-rebuilt/backend/
  docker-compose.yml
      ├─ db       → PostgreSQL 16, порт 5433, volume
      ├─ backend  → Spring Boot, порт 8080, зависит от db
      └─ connection-info → одноразовый контейнер, печатает данные входа

Браузер → http://localhost:8080 → backend → db:5432 (внутри сети Docker)
```

Демо не связано с `farmer_market`: у него своя база внутри контейнера.

---

## 8. Куда идти дальше

- Индекс всех конспектов: [`README.md`](README.md)
- Подробный учебный разбор: [`../kr2-code-walkthrough.md`](../kr2-code-walkthrough.md)
- Первый файл: [`DatabaseManager.md`](DatabaseManager.md)
