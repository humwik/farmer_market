# КР2 «Фермерский рынок» — разбор кода простым языком

> Учебный конспект по JavaFX-приложению `javafx-client`.
> Внутри — карта всех файлов, пошаговое выполнение с конкретными значениями,
> разбор типичных ошибок и задания для самостоятельной практики.

---

## 0. Быстрый старт

### Наше приложение (КР2)

```powershell
cd .\javafx-client  # из корня farmer_market
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

Или вручную:

```powershell
$env:JAVA_HOME='C:\Tools\jdk-21.0.12.1+1'
$env:Path="C:\Tools\apache-maven-3.9.16\bin;$env:Path"
cd .\javafx-client  # из корня farmer_market
mvn javafx:run
```

### Демо-система из архива (Docker)

```powershell
cd C:\Users\Тимоха\PKSsemestr5\student-hub-suite-rebuilt\backend
docker compose --env-file .env -f docker-compose.yml up -d --wait
```

Проверка:

```powershell
docker ps
```

Ожидаемо: `student-hub-db-1` и `student-hub-backend-1` в статусе `Up (healthy)`.
Веб-система: <http://localhost:8080>, проверка здоровья: <http://localhost:8080/actuator/health>.

### Что где работает

| Компонент | Где | Порт |
|---|---|---|
| Наша база КР1 (`farmer_market`) | локальный PostgreSQL | 5432 |
| Наше JavaFX-приложение | обычный процесс на компьютере | — |
| Демо PostgreSQL (`student_hub`) | Docker-контейнер | 5433 |
| Демо backend (Spring Boot) | Docker-контейнер | 8080 |

---

## 1. Карта проекта: что за файл и зачем

### Общий слой (КР1, используется и в КР2)

| Файл | Назначение |
|---|---|
| `src/main/java/ru/mirea/farmermarket/Main.java` | консольный запуск КР1 (меню с цифрами) |
| `model/Customer.java` | класс «Покупатель»: id, ФИО, телефон, email |
| `model/Order.java` | класс «Заказ»: id, покупатель, дата, статус, сумма, доставка, комментарий |
| `model/OrderStatus.java` | enum статусов: CREATED, CONFIRMED, PROCESSING, COMPLETED, CANCELLED |
| `model/DeliveryType.java` | enum доставки: PICKUP, COURIER, POST |
| `exception/BusinessException.java` | своё исключение для нарушения бизнес-правил |
| `exception/EntityNotFoundException.java` | своё исключение «запись не найдена» |
| `repository/Repository.java` | интерфейс: save, update, findById, findAll, delete, count |
| `repository/CustomerRepository.java` | SQL по таблице `customers` |
| `repository/OrderRepository.java` | SQL по `orders`: CRUD, поиск, фильтры, статистика |
| `service/CustomerService.java` | правила покупателей + проверка UNIQUE |
| `service/OrderService.java` | бизнес-правила №1–№5, поиск, сортировка, статистика |
| `service/OrderStatistics.java` | объект с готовыми цифрами статистики |
| `util/DatabaseManager.java` | единственное место подключения к PostgreSQL |
| `util/TablePrinter.java` | печать таблиц в консоль (КР1) |
| `util/Exporter.java` | интерфейс экспорта |
| `util/ExcelExporter.java` | экспорт в `.xlsx` |
| `util/CsvExporter.java` | экспорт в `.csv` |

### JavaFX-приложение (КР2)

| Файл | Назначение |
|---|---|
| `javafx-client/pom.xml` | сборка: Java 21, JavaFX 21, JDBC-драйвер, POI |
| `javafx-client/run.ps1` | запуск: ставит JDK 21 + Maven и вызывает `mvn javafx:run` |
| `FarmerMarketFxApplication.java` | точка входа: проверка БД → загрузка FXML → показ окна |
| `controller/MainWindowController.java` | кнопки, таблицы, поиск, экспорт главного окна |
| `controller/OrderDialogController.java` | форма добавления/редактирования заказа |
| `controller/CustomerDialogController.java` | форма добавления/редактирования покупателя |
| `controller/StatisticsController.java` | окно статистики |
| `fxml/main-window.fxml` | разметка главного окна |
| `fxml/order-dialog.fxml` | разметка формы заказа |
| `fxml/customer-dialog.fxml` | разметка формы покупателя |
| `fxml/statistics-window.fxml` | разметка окна статистики |
| `css/app.css` | цвета, шрифты, кнопки, таблицы, ошибки |
| `db.properties` | URL/логин/пароль базы КР1 |

### Служебные файлы

| Файл | Назначение |
|---|---|
| `pom.xml` (корень) | сборка консольной КР1 (Java 8) |
| `run.ps1` (корень) | запуск КР1 |
| `reset-db.ps1` | пересоздать базу и залить тестовые данные |
| `test-input.txt` | готовый сценарий ввода для демо КР1 |
| `sql/schema.sql` | создание таблиц, ключей, проверок |
| `sql/seed.sql` | тестовые данные (6 покупателей, 11 заказов) |

---

## 2. Урок 1. От запуска до заполненной таблицы

### 2.1. `run.ps1` — подготовка окружения

```powershell
$ErrorActionPreference = "Stop"
if (Test-Path "C:\Tools\jdk-21.0.12.1+1") {
    $env:JAVA_HOME = "C:\Tools\jdk-21.0.12.1+1"
}
$env:Path = "C:\Tools\apache-maven-3.9.16\bin;" + $env:Path
Set-Location $PSScriptRoot
mvn javafx:run
```

Что происходит по шагам:

| Операция | Значение после |
|---|---|
| `$ErrorActionPreference = "Stop"` | любая ошибка PowerShell останавливает скрипт |
| `Test-Path "C:\Tools\jdk-21.0.12.1+1"` | `True` |
| `$env:JAVA_HOME = ...` | `C:\Tools\jdk-21.0.12.1+1` |
| `$env:Path = "C:\Tools\apache-maven-3.9.16\bin;" + $env:Path` | Maven добавлен в начало PATH |
| `Set-Location $PSScriptRoot` | текущая папка = `...\javafx-client` |
| `mvn javafx:run` | Maven читает `pom.xml` и запускает главный класс |

**Аналогия:** `run.ps1` — «ключи от машины»: положил JDK и Maven на место, сел в нужную папку, повернул ключ.

### 2.2. `pom.xml` — что Maven делает перед запуском

Главное:

1. `<maven.compiler.release>21</maven.compiler.release>` — компилировать под Java 21.
2. Зависимости: `javafx-controls`, `javafx-fxml` (окна), `postgresql` (JDBC), `poi-ooxml` (Excel), `slf4j` (логи).
3. `build-helper-maven-plugin` добавляет исходники КР1:

   ```xml
   <source>../src/main/java</source>
   ```

   Maven компилирует **два** каталога:
   - `javafx-client/src/main/java` — сам GUI;
   - `../src/main/java` — модели, репозитории, сервисы КР1.

   Поэтому класс `OrderService` физически лежит в `PKSsemestr5\src\...`, но приложение в `javafx-client` его видит. **Копий нет** — правишь в одном месте.

4. `javafx-maven-plugin` задаёт главный класс: `ru.mirea.farmermarket.fx.FarmerMarketFxApplication`.

### 2.3. Старт JavaFX: `FarmerMarketFxApplication.start()`

JVM запускается, JavaFX создаёт объект `Stage` (пустое окно) и вызывает `start(stage)`.

#### Шаг 1. `DatabaseManager.isAvailable()`

При первом обращении к классу Java выполняет `static`-блок:

```java
private static String url = DEFAULT_URL;       // jdbc:postgresql://localhost:5432/farmer_market
private static String user = "postgres";
private static String password = "postgres";
```

Затем `loadProperties()`:

| Шаг | `url` | `user` | `password` |
|---|---|---|---|
| старт | `jdbc:postgresql://localhost:5432/farmer_market` | `postgres` | `postgres` |
| прочитали `db.properties` | без изменений | `postgres` | `postgres` |
| проверили env `DB_URL/DB_USER/DB_PASSWORD` | не заданы → без изменений | | |
| `Class.forName("org.postgresql.Driver")` | драйвер зарегистрирован | | |

**Аналогия:** `db.properties` — «адресная книжка». Код не знает пароль заранее, он читает его из файла. Поэтому пароля в исходниках нет.

#### Шаг 2. `isAvailable()` — проверка «а база жива?»

```java
String sql = "SELECT 1";
try (Connection connection = getConnection();
     PreparedStatement statement = connection.prepareStatement(sql);
     ResultSet rs = statement.executeQuery()) {
    return rs.next() && rs.getInt(1) == 1;
}
```

Значения по шагам:

| Операция | Результат |
|---|---|
| `DriverManager.getConnection(url, "postgres", "postgres")` | соединение с PostgreSQL на `localhost:5432` |
| `prepareStatement("SELECT 1")` | запрос готов |
| `executeQuery()` | `ResultSet` с одной строкой |
| `rs.next()` | `true` |
| `rs.getInt(1)` | `1` |
| `1 == 1` | `true` |

Итог: `isAvailable() = true` → окно с ошибкой не показывается, идём дальше.

Если база выключена: `SQLException` → метод вернёт `false` → приложение покажет Alert и закроется. **Стектрейс пользователю не показывается.**

#### Шаг 3. `ensureSchema()` — «а таблицы есть?»

```java
if (tableExists("customers") && tableExists("orders")) {
    return;
}
```

| Проверка | Значение |
|---|---|
| `tableExists("customers")` | `true` (запрос к `information_schema.tables`) |
| `tableExists("orders")` | `true` |
| `true && true` | `true` → `return` |

Схема **не пересоздаётся** — данные не теряются. Если бы таблиц не было, выполнились бы `sql/schema.sql` и `sql/seed.sql`.

#### Шаг 4. Загрузка FXML

```java
FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main-window.fxml"));
Parent root = loader.load();
```

Что делает `load()`:

1. Читает XML-файл.
2. Видит `fx:controller="...MainWindowController"` → создаёт контроллер (`new MainWindowController()`).
3. Видит `fx:id="ordersTable"` → ищет в контроллере поле с таким именем и **вставляет** туда объект TableView.
4. Видит `onAction="#onAddOrder"` → привязывает нажатие кнопки к методу.
5. Вызывает `initialize(...)` у контроллера.
6. Возвращает корневой элемент (`BorderPane`).

Дальше:

```java
Scene scene = new Scene(root, 1150, 720);
scene.getStylesheets().add("/css/app.css");
stage.setTitle("Фермерский рынок — управление заказами (КР2)");
stage.show();
```

| Переменная | Значение |
|---|---|
| ширина сцены | `1150` |
| высота | `720` |
| минимальная ширина окна | `900` |
| минимальная высота | `600` |

### 2.4. `MainWindowController.initialize()` — наполняем окно

Порядок важен:

```java
setupOrdersTable();
setupCustomersTable();
setupCombos();
...
loadCustomers();
reloadOrders();
```

#### `setupOrdersTable()` — настройка колонок

Для каждой колонки задаётся «фабрика значений»: функция, которая по объекту `Order` говорит, что писать в ячейку.

```java
colOrderId.setCellValueFactory(cd ->
        new SimpleObjectProperty<>(cd.getValue().getId()));
```

Пока таблица пустая, эти функции **не вызываются** — они сработают, когда появятся строки.

```java
ordersTable.setItems(ordersData);
```

| Переменная | Значение |
|---|---|
| `ordersData.size()` | `0` |
| таблица показывает | `0` строк |

`ObservableList` — «умная» коллекция: таблица **сама** перерисуется, когда в неё добавят/уберут элементы.

#### `setupCombos()` — выпадающие списки

| ComboBox | Элементы | Выбрано после настройки |
|---|---|---|
| `statusFilterCombo` | Все статусы, Создан, Подтверждён, В обработке, Завершён, Отменён | `"Все статусы"` |
| `deliveryFilterCombo` | Все типы доставки, Самовывоз, Курьер, Почта | `"Все типы доставки"` |
| `sortFieldCombo` | По дате, По сумме | `"По дате"` |
| `sortDirectionCombo` | По возрастанию, По убыванию | `"По возрастанию"` |

#### `loadCustomers()` — читаем 6 покупателей

Цепочка вызовов:

```text
MainWindowController.loadCustomers()
  → CustomerService.getAll()
    → CustomerRepository.findAll()
      → SELECT id, name, phone, email FROM customers ORDER BY id
```

`findAll()` по шагам:

```java
List<Customer> result = new ArrayList<>();          // size = 0
try (Connection connection = ...;
     PreparedStatement statement = ...;
     ResultSet rs = statement.executeQuery()) {
    while (rs.next()) {
        result.add(map(rs));
    }
}
return result;                                       // size = 6
```

`map(rs)` для первой строки:

| Колонка БД | Значение | Куда попадает |
|---|---|---|
| `id` | `1` | `customer.id` |
| `name` | `Иванов Пётр Сергеевич` | `customer.name` |
| `phone` | `+7-916-111-22-33` | `customer.phone` |
| `email` | `ivanov@mail.ru` | `customer.email` |

Получается объект:

```java
new Customer(1, "Иванов Пётр Сергеевич", "+7-916-111-22-33", "ivanov@mail.ru")
```

Список после цикла:

| id | ФИО |
|---|---|
| 1 | Иванов Пётр Сергеевич |
| 2 | Сидорова Анна Викторовна |
| 3 | Кузнецов Дмитрий Олегович |
| 4 | Смирнова Ольга Ивановна |
| 5 | Попов Артём Николаевич |
| 6 | Волкова Мария Алексеевна |

Дальше:

```java
customersById.put(c.getId(), c);   // 1→Иванов, 2→Сидорова, ..., 6→Волкова
customersData.setAll(all);
```

| Переменная | Значение |
|---|---|
| `customersById.size()` | `6` |
| `customersData.size()` | `6` |
| таблица покупателей | показывает 6 строк |

#### `reloadOrders()` — читаем 11 заказов

```text
MainWindowController.reloadOrders()
  → OrderService.getAll()
    → OrderRepository.findAll()
      → query("SELECT ... FROM orders ORDER BY id", stmt -> {})
```

В базе 11 заказов (id 3 когда-то удалили):

| id | customer_id | date | status | price | delivery |
|---|---|---|---|---|---|
| 1 | 1 | 2026-09-01 | CREATED | 1250.00 | PICKUP |
| 2 | 1 | 2026-09-05 | CONFIRMED | 3400.50 | COURIER |
| 4 | 2 | 2026-09-10 | COMPLETED | 5600.00 | POST |
| 5 | 3 | 2026-08-28 | CANCELLED | 450.75 | COURIER |
| 6 | 3 | 2026-09-12 | CREATED | 2100.00 | PICKUP |
| 7 | 4 | 2026-09-02 | COMPLETED | 780.00 | PICKUP |
| 8 | 4 | 2026-09-08 | CONFIRMED | 9999.99 | COURIER |
| 9 | 4 | 2026-09-14 | PROCESSING | 1500.00 | POST |
| 10 | 5 | 2026-09-06 | COMPLETED | 3200.00 | COURIER |
| 11 | 5 | 2026-09-15 | CANCELLED | 640.00 | PICKUP |
| 12 | 6 | 2026-09-13 | CONFIRMED | 4300.25 | POST |

Как строка БД превращается в объект (`OrderRepository.map`):

```text
id=1, customer_id=1, order_date=2026-09-01,
status="CREATED", total_price=1250.00,
delivery_type="PICKUP", comment="Сборка заказа"
        ↓
OrderStatus.fromString("CREATED")   → OrderStatus.CREATED
DeliveryType.fromString("PICKUP")   → DeliveryType.PICKUP
        ↓
new Order(1, 1, LocalDate.of(2026,9,1), CREATED,
          new BigDecimal("1250.00"), PICKUP, "Сборка заказа")
```

Затем:

```java
ordersData.setAll(list);   // size 0 → 11
updateOrdersCount();       // "Показано заказов: 11"
```

#### Как таблица рисует строку

Для заказа №2:

| Колонка | Что вычисляется | Что видит пользователь |
|---|---|---|
| № | `order.getId()` | `2` |
| Дата | `order.getOrderDate().toString()` | `2026-09-05` |
| Покупатель | `customersById.get(1).getName()` | `Иванов Пётр Сергеевич` |
| Статус | `CONFIRMED.getLabel()` | `Подтверждён` |
| Сумма | `getTotalPrice()` | `3400.50` |
| Доставка | `COURIER.getLabel()` | `Курьер` |
| Комментарий | `getComment()` | `Доставка к 18:00` |

**В таблице имя покупателя, а не `customer_id`** — пользователю технические id не показываем.

### 2.5. Модели: что внутри `Customer` и `Order`

#### `Customer`

```java
private int id;
private String name;
private String phone;
private String email;
```

Два конструктора:

```java
new Customer(1, "Иванов...", "+7...", "ivanov@mail.ru")  // чтение из БД
new Customer("Иванов...", "+7...", "ivanov@mail.ru")     // новый, id = -1
```

Зачем `-1`? PostgreSQL сам выдаст id при INSERT. Это «заглушка».

`equals` сравнивает **только id**:

```java
new Customer(5, "Попов", "+7...", "popov@bk.ru")
.equals(new Customer(5, "Другое имя", "другой телефон", "x@y.ru"))  // true
```

Одинаковый id = одна и та же запись в БД.

#### `Order`

```java
private int id;
private int customerId;         // ссылка на покупателя (внешний ключ)
private LocalDate orderDate;
private OrderStatus status;
private BigDecimal totalPrice;
private DeliveryType deliveryType;
private String comment;
```

Почему `BigDecimal`, а не `double`? Потому что `double` хранит деньги приблизительно:

```java
0.1 + 0.2 == 0.30000000000000004   // неприятно для сумм
```

`BigDecimal("3400.50")` хранит ровно `3400.50`.

Почему `LocalDate`, а не `String`? Чтобы можно было сравнивать даты и прибавлять дни.

#### `OrderStatus`

```java
CREATED("Создан"), CONFIRMED("Подтверждён"), PROCESSING("В обработке"),
COMPLETED("Завершён"), CANCELLED("Отменён");
```

- `getLabel()` → русский текст для интерфейса.
- `fromString("COMPLETED")` → `COMPLETED` (из БД приходит строка).
- `isFinal()` → `true` для COMPLETED и CANCELLED (используется в правилах №4 и №5).

#### `DeliveryType`

`PICKUP("Самовывоз")`, `COURIER("Курьер")`, `POST("Почта")` — та же идея.

### 2.6. Репозитории и сервисы: кто делает SQL

#### Интерфейс `Repository<T>`

```java
public interface Repository<T> {
    T save(T entity) throws SQLException;
    boolean update(T entity) throws SQLException;
    Optional<T> findById(int id) throws SQLException;
    List<T> findAll() throws SQLException;
    boolean delete(int id) throws SQLException;
    long count() throws SQLException;
}
```

**Аналогия:** интерфейс — «договор». `CustomerRepository` и `OrderRepository` обещают его выполнить. Код может работать с `Repository<Order>` и не думать, какой именно класс внутри — это полиморфизм.

#### `CustomerRepository.findAll()` — построчно

```java
List<Customer> result = new ArrayList<>();        // []
try (Connection connection = DatabaseManager.getConnection();
     PreparedStatement statement = connection.prepareStatement(SQL_SELECT_ALL);
     ResultSet rs = statement.executeQuery()) {
    while (rs.next()) {
        result.add(map(rs));
    }
}
return result;
```

| Момент | `result.size()` |
|---|---|
| до цикла | `0` |
| после 1-й строки | `1` |
| после 6-й строки | `6` |
| `rs.next()` вернул `false` | цикл закончился |

`try-with-resources` автоматически закрывает `Connection`, `PreparedStatement`, `ResultSet` даже при ошибке.

#### `OrderRepository.query(...)` — один метод на все SELECT

```java
private List<Order> query(String sql, ParamBinder binder) throws SQLException {
    List<Order> result = new ArrayList<>();
    try (Connection connection = DatabaseManager.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)) {
        binder.bind(statement);
        try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        }
    }
    return result;
}
```

`ParamBinder` — лямбда, которая подставляет параметры:

| Вызов | Что делает лямбда | SQL после подстановки |
|---|---|---|
| `query(SQL_SELECT_ALL, stmt -> {})` | ничего | без параметров |
| `query(SQL_FIND_BY_DATE, stmt -> stmt.setDate(1, ...))` | ставит дату | `WHERE order_date = '2026-09-01'` |

**Важно:** `?` в SQL и `setDate` — это `PreparedStatement`. Значения **не склеиваются** со строкой SQL, поэтому SQL-инъекция невозможна. SQL в обработчиках кнопок не пишется — только в репозиториях.

#### `OrderService.getAll()`

```java
public List<Order> getAll() {
    try {
        return orderRepository.findAll();
    } catch (SQLException e) {
        throw new BusinessException("Ошибка чтения списка заказов: " + e.getMessage());
    }
}
```

| Ситуация | Что вернётся |
|---|---|
| база доступна | список из 11 объектов |
| база упала | `BusinessException` с понятным текстом |

Контроллер ловит `RuntimeException` и показывает Alert. Пользователь видит сообщение, а не стектрейс.

### 2.7. Как FXML, CSS и контроллер связаны

В `main-window.fxml`:

```xml
<BorderPane fx:controller="ru.mirea.farmermarket.fx.controller.MainWindowController"
            stylesheets="@../css/app.css">
    ...
    <Button text="Добавить" onAction="#onAddOrder"/>
    <TableView fx:id="ordersTable"/>
</BorderPane>
```

| Запись | Что означает |
|---|---|
| `fx:controller` | какой Java-класс «оживляет» этот FXML |
| `fx:id="ordersTable"` | в контроллере есть поле `@FXML private TableView<Order> ordersTable;` — сюда вставится объект |
| `onAction="#onAddOrder"` | при нажатии вызвать метод `onAddOrder()` |
| `stylesheets` | подключить CSS к этому окну/диалогу |

**Аналогия:** FXML — чертёж дома, контроллер — электрик, который подключает выключатели, CSS — маляр.

Порядок загрузки: конструктор контроллера → вставка `@FXML`-полей → `initialize()` → показ окна.

### 2.8. Типичная ошибка новичка

**Симптом:** приложение падает с `NullPointerException` в `initialize()`, например на строке `ordersTable.setItems(ordersData)`.

**Причина:** в FXML написано `fx:id="orderTable"`, а в контроллере поле называется `ordersTable` (или забыли `@FXML`). FXMLLoader ищет поле **по точному имени**; не нашёл — ничего не вставил, поле осталось `null`.

```java
@FXML private TableView<Order> ordersTable;  // null, если fx:id не совпал
```

**Исправление:** имена должны совпадать **посимвольно**, включая регистр:

```xml
<TableView fx:id="ordersTable"/>
```
```java
@FXML private TableView<Order> ordersTable;
```

Проверка простая: в FXML `fx:id="X"` → в контроллере `@FXML ... X;`.

### 2.9. Итоговая цепочка запуска

```text
run.ps1
  → mvn javafx:run
    → FarmerMarketFxApplication.start()
      → DatabaseManager.loadProperties()   (db.properties)
      → isAvailable()                      → true
      → ensureSchema()                     → таблицы уже есть
      → FXMLLoader.load(main-window.fxml)
          → new MainWindowController()
          → вставка @FXML-полей
          → initialize()
              → setupOrdersTable / setupCustomersTable / setupCombos
              → loadCustomers()  → SQL → 6 объектов → customersData
              → reloadOrders()   → SQL → 11 объектов → ordersData
      → Scene(1150×720) + CSS
      → stage.show()
```

---

## 3. Урок 2. CRUD и валидация

### 3.1. Открытие диалога заказа

Кнопка «Добавить»:

```java
@FXML
private void onAddOrder() {
    if (customersById.isEmpty()) {
        showInfo("Сначала добавьте покупателя...");
        return;
    }
    if (openOrderDialog(null)) {
        onApply();       // перечитать список с текущими фильтрами
    }
}
```

`openOrderDialog(null)`:

1. Загружает `order-dialog.fxml` через `FXMLLoader`.
2. Берёт контроллер диалога.
3. Передаёт сервис, список покупателей (отсортированный по имени) и `null` (значит «новый заказ»).
4. Создаёт `Stage` с модальностью `WINDOW_MODAL` (главное окно блокируется, пока диалог открыт).
5. `showAndWait()` — ждёт закрытия.
6. Возвращает `dialog.isApproved()`.

Для редактирования передаётся выбранный заказ:

```java
Order selected = ordersTable.getSelectionModel().getSelectedItem();
if (selected == null) {
    showInfo("Выберите заказ...");
    return;
}
if (openOrderDialog(selected)) {
    onApply();
}
```

### 3.2. `OrderDialogController.initData()` — заполнение формы

```java
customerCombo.setItems(FXCollections.observableArrayList(customers));
statusCombo.setItems(FXCollections.observableArrayList(OrderStatus.values()));
deliveryCombo.setItems(FXCollections.observableArrayList(DeliveryType.values()));
```

Для **нового** заказа:

| Поле | Значение |
|---|---|
| покупатель | не выбран (`null`) |
| дата | `LocalDate.now()` (например, `2026-10-25`) |
| статус | `CREATED`, ComboBox заблокирован |
| доставка | `PICKUP` по умолчанию |
| сумма | пусто |
| комментарий | пусто |

Для **редактирования заказа №2**:

| Поле | Значение |
|---|---|
| покупатель | `Иванов Пётр Сергеевич` |
| дата | `2026-09-05` |
| статус | `CONFIRMED` |
| доставка | `COURIER` |
| сумма | `3400.50` |
| комментарий | `Доставка к 18:00` |

`customerCombo.setCellFactory(...)` задаёт, как покупатель выглядит в списке:

```java
setText(item.getName() + " — " + item.getPhone());
```

Например: `Иванов Пётр Сергеевич — +7-916-111-22-33`.

### 3.3. `onSave()` — валидация по шагам

Пример: добавляем заказ.

| Поле | Ввод пользователя |
|---|---|
| покупатель | Попов Артём Николаевич (id=5) |
| дата | `2026-10-20` |
| сумма | `1500,50` |
| доставка | Курьер |
| комментарий | `Тестовый заказ` |

Шаги:

1. `Customer customer = customerCombo.getValue();`
   - значение: объект `Customer(5, "Попов Артём Николаевич", ...)`.
   - Если `null` → сообщение «Правило №1: выберите покупателя...».

2. `LocalDate date = orderDatePicker.getValue();`
   - значение: `2026-10-20`.
   - Если `null` → «Укажите дату заказа».

3. Проверка диапазона:
   ```java
   date.isBefore(LocalDate.of(2000, 1, 1)) || date.isAfter(LocalDate.now().plusYears(1))
   ```
   - `2026-10-20` не раньше 2000-01-01 и не позже 2027-10-25 → `false`, ошибки нет.
   - Ввели `1999-12-31` → `true` → сообщение про диапазон.

4. Парсинг суммы:
   ```java
   price = new BigDecimal(priceField.getText().trim().replace(',', '.'));
   ```
   - `"1500,50"` → `"1500.50"` → `BigDecimal("1500.50")`.
   - Ввели `"abc"` → `NumberFormatException` → «Сумма заказа должна быть числом, например 1500.50».

5. `if (price.compareTo(BigDecimal.ZERO) <= 0)`
   - `1500.50 > 0` → ошибки нет.
   - Ввели `0` или `-10` → сообщение «Правило №3...».

6. Комментарий:
   - `"Тестовый заказ".length()` = `14` ≤ 500 → ок.
   - 501 символ → сообщение про максимум.

7. Вызов сервиса:
   ```java
   result = orderService.create(customer.getId(), date, price, deliveryCombo.getValue(), comment);
   ```
   - `customer.getId()` = `5`;
   - `date` = `2026-10-20`;
   - `price` = `1500.50`;
   - `deliveryCombo.getValue()` = `DeliveryType.COURIER`;
   - `comment` = `"Тестовый заказ"`.

### 3.4. `OrderService.create()` — бизнес-правила №1–№3

```java
if (customerId <= 0) { ... }                 // правило №1
if (!customerExists(customerId)) { ... }     // правило №2
if (totalPrice == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) { ... } // правило №3
```

| Проверка | Значение | Результат |
|---|---|---|
| `customerId <= 0` | `5 <= 0` → `false` | ок |
| `customerExists(5)` | `SELECT ... WHERE id = 5` → найдено | `true` |
| `price <= 0` | `1500.50 <= 0` → `false` | ок |

Создаётся объект:

```java
new Order(5, 2026-10-20, OrderStatus.CREATED, 1500.50, DeliveryType.COURIER, "Тестовый заказ")
```

Затем `orderRepository.save(order)`:

1. `INSERT INTO orders (...) VALUES (?, ?, ?, ?, ?, ?)`
2. Параметры: `5`, `2026-10-20`, `"CREATED"`, `1500.50`, `"COURIER"`, `"Тестовый заказ"`.
3. `getGeneratedKeys()` → PostgreSQL вернул, например, `13`.
4. `order.setId(13)`.

После закрытия диалога `onAddOrder()` вызывает `onApply()` — таблица перечитывается и показывает новый заказ.

### 3.5. Редактирование и правило №4

Выбрали заказ №2 (`CONFIRMED`, сумма `3400.50`), изменили сумму на `4000.00`.

`OrderService.update(order)`:

1. `Order existing = getById(2);` → из БД: `status = CONFIRMED`.
2. `existing.getStatus().isFinal()` → `CONFIRMED` не финальный → `false`, редактирование разрешено.
3. Проверки №1–№3 проходят.
4. `UPDATE orders SET ... WHERE id = ?` → обновлена 1 строка → `true`.

Если выбрать завершённый заказ №4 (`COMPLETED`):

1. `existing.getStatus().isFinal()` → `true`.
2. Выбрасывается `BusinessException(4, "Правило №4: ...")`.
3. Диалог ловит исключение и пишет **красным текстом** в `errorLabel`, окно не закрывается.

### 3.6. Удаление и правило №5

```java
Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
confirm.setHeaderText("Удалить заказ №" + selected.getId() + "?");
confirm.showAndWait().ifPresent(button -> { ... });
```

Если пользователь нажал OK:

```java
orderService.delete(selected.getId());
ordersData.remove(selected);
updateOrdersCount();
```

`OrderService.delete(id)`:

1. `getById(id)` — если нет, `EntityNotFoundException`.
2. `if (existing.getStatus() == OrderStatus.COMPLETED)` → правило №5, удаление запрещено.
3. `DELETE FROM orders WHERE id = ?`.
4. Если удалено 0 строк → `EntityNotFoundException`.

| Заказ | Статус | Что будет |
|---|---|---|
| №5 | `CANCELLED` | удалится (не COMPLETED) |
| №4 | `COMPLETED` | ошибка «Правило №5...» |
| №999 | нет в базе | ошибка «Заказ с id=999 не найден» |

### 3.7. Диалог покупателя

Новый покупатель:

| Поле | Ввод |
|---|---|
| ФИО | `Орлов Илья Дмитриевич` |
| Телефон | `+7-900-123-45-67` |
| Email | `orlov@mail.ru` |

Проверки в `CustomerDialogController.onSave()`:

1. `name.isEmpty()` → «ФИО не может быть пустым».
2. `name.length() < 2` → «слишком короткое».
3. `phone.matches("[0-9+()\\-\\s]{6,20}")`:
   - `+7-900-123-45-67` → подходит;
   - `abc` → сообщение про формат.
4. `email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}")`:
   - `orlov@mail.ru` → подходит;
   - `orlov@mail` → сообщение «Email указан неверно».

Затем `CustomerService.create()`:

- проверяет пустые поля ещё раз (защита в глубину);
- `INSERT INTO customers (name, phone, email) VALUES (?, ?, ?)`;
- ловит `SQLException` с `SQLState = 23505` (UNIQUE) → «Покупатель с таким телефоном или email уже существует»;
- возвращает объект с новым id (например, `7`).

### 3.8. Удаление покупателя

```java
customerService.delete(selected.getId());
```

В БД стоит `FOREIGN KEY ... ON DELETE RESTRICT`. Если у покупателя есть заказы, PostgreSQL вернёт ошибку класса `23xxx`, сервис переведёт её в понятное сообщение:

> «Нельзя удалить покупателя: к нему привязаны заказы (FOREIGN KEY RESTRICT).»

### 3.9. Типичные ошибки урока 2

| Ошибка | Причина | Исправление |
|---|---|---|
| `NumberFormatException` при вводе суммы | ввели `12,5,6` или буквы | проверять формат; в коде уже есть `catch` с сообщением |
| статус нового заказа не `CREATED` | забыли `statusCombo.setDisable(true)` | новый заказ всегда создаётся сервисом со статусом `CREATED` |
| редактирование завершённого заказа «прошло» | проверка только в UI | правило №4 должно быть в сервисе (у нас так и есть) |
| удаление «упало» с технической ошибкой | не обработали `SQLException` | ловить и переводить в `BusinessException` с понятным текстом |

---

## 4. Урок 3. Поиск, фильтры, сортировка, статистика, экспорт

### 4.1. Кнопка «Применить» — `onApply()`

```java
String text = searchField.getText();
OrderStatus status = selectedStatus();
DeliveryType delivery = selectedDelivery();
OrderService.SortField field = "По сумме".equals(sortFieldCombo.getValue())
        ? OrderService.SortField.PRICE : OrderService.SortField.DATE;
OrderService.Direction direction = "По убыванию".equals(sortDirectionCombo.getValue())
        ? OrderService.Direction.DESC : OrderService.Direction.ASC;

List<Order> result = orderService.findOrders(text, status, delivery, field, direction);
ordersData.setAll(result);
updateOrdersCount();
```

Значения по умолчанию:

| Переменная | Значение |
|---|---|
| `text` | `""` (пусто) |
| `status` | `null` (Все статусы) |
| `delivery` | `null` (Все типы доставки) |
| `field` | `DATE` |
| `direction` | `ASC` |

### 4.2. Поиск: три режима в одном поле

`OrderRepository.findByCriteria`:

```java
String text = searchText == null ? "" : searchText.trim();
LocalDate date = text.isEmpty() ? null : tryParseDate(text);
boolean searchByNumber = text.matches("\\d+");
boolean searchByName = !text.isEmpty() && !searchByNumber && date == null;
```

| Ввод | `searchByNumber` | `date` | `searchByName` | Что ищем |
|---|---|---|---|---|
| `Иванов` | `false` | `null` | `true` | имя покупателя |
| `2` | `true` | `null` | `false` | номер заказа |
| `2026-09-01` | `false` | `2026-09-01` | `false` | дату |

#### Пример 1: ввели `Иванов`

SQL:

```sql
SELECT o.id, ... FROM orders o
JOIN customers c ON c.id = o.customer_id
WHERE c.name ILIKE ?
ORDER BY o.id
```

Параметр: `"%Иванов%"`.

Результат: заказы **№1 и №2** (оба у Иванова).

#### Пример 2: ввели `2`

SQL:

```sql
SELECT ... FROM orders o WHERE o.id = ?
```

Параметр: `2`.

Результат: **один заказ №2**.

#### Пример 3: ввели `2026-09-01`

SQL:

```sql
SELECT ... FROM orders o WHERE o.order_date = ?
```

Параметр: `2026-09-01` (как `java.sql.Date`).

Результат: **заказ №1**.

#### Комбинированный пример

Ввели `Иванов`, выбрали статус `Подтверждён`:

```sql
... JOIN customers c ...
WHERE o.status = ? AND c.name ILIKE ?
```

Параметры: `"CONFIRMED"`, `"%Иванов%"` → только **заказ №2**.

### 4.3. Фильтры

| Фильтр | Значение | Количество | Какие заказы |
|---|---|---|---|
| Статус «Подтверждён» | `CONFIRMED` | 3 | 2, 8, 12 |
| Статус «Завершён» | `COMPLETED` | 3 | 4, 7, 10 |
| Доставка «Курьер» | `COURIER` | 4 | 2, 5, 8, 10 |
| Статус «Подтверждён» + «Курьер» | оба | 2 | 2, 8 |

Условия добавляются в SQL **кодом** (фиксированные фрагменты), а значения — через `?` и `PreparedStatement`:

```java
if (status != null) {
    where.append("o.status = ?");
    params.add(status.name());
}
if (deliveryType != null) {
    where.append("o.delivery_type = ?");
    params.add(deliveryType.name());
}
```

### 4.4. Сортировка

```java
public List<Order> sort(List<Order> orders, SortField field, Direction direction) {
    Comparator<Order> comparator;
    if (field == SortField.PRICE) {
        comparator = Comparator.comparing(Order::getTotalPrice);
    } else {
        comparator = Comparator.comparing(Order::getOrderDate);
    }
    Comparator<Order> finalComparator =
            direction == Direction.DESC ? comparator.reversed() : comparator;
    return orders.stream()
            .sorted(finalComparator)
            .collect(Collectors.toList());
}
```

**Аналогия:** `Comparator` — «правило сравнения»: «кто меньше — тот раньше». `reversed()` переворачивает порядок.

#### По дате (возрастание)

| Место | id | Дата |
|---|---|---|
| 1 | 5 | 2026-08-28 |
| 2 | 1 | 2026-09-01 |
| 3 | 7 | 2026-09-02 |
| 4 | 2 | 2026-09-05 |
| 5 | 10 | 2026-09-06 |
| 6 | 8 | 2026-09-08 |
| 7 | 4 | 2026-09-10 |
| 8 | 6 | 2026-09-12 |
| 9 | 12 | 2026-09-13 |
| 10 | 9 | 2026-09-14 |
| 11 | 11 | 2026-09-15 |

#### По сумме (возрастание)

`450.75`, `640.00`, `780.00`, `1250.00`, `1500.00`, `2100.00`, `3200.00`, `3400.50`, `4300.25`, `5600.00`, `9999.99`.

**Важно:** сортировка выполняется **в Java** над списком, уже отфильтрованным SQL-запросом. Поэтому в SQL не нужно подставлять `ORDER BY` из пользовательского ввода — это безопасно.

### 4.5. Статистика — 11 показателей

`StatisticsController.initData()` вызывает `orderService.getStatistics()`.

Реальные значения для текущей базы:

| Показатель | Значение |
|---|---|
| Всего заказов | 11 |
| Всего покупателей | 6 |
| Создан (`CREATED`) | 2 |
| Подтверждён (`CONFIRMED`) | 3 |
| В обработке (`PROCESSING`) | 1 |
| Завершён (`COMPLETED`) | 3 |
| Отменён (`CANCELLED`) | 2 |
| Сумма всех заказов | 33 221.49 руб. |
| Средний чек | 3 020.14 руб. |
| Минимальный заказ | 450.75 руб. |
| Максимальный заказ | 9 999.99 руб. |
| Доля завершённых | 27.3 % |

Проверка суммы:

```text
1250.00 + 3400.50 + 5600.00 + 450.75 + 2100.00 + 780.00
+ 9999.99 + 1500.00 + 3200.00 + 640.00 + 4300.25
= 33221.49
```

Среднее:

```text
33221.49 / 11 = 3020.1354... → округление до 2 знаков → 3020.14
```

Доля завершённых:

```text
3 / 11 * 100 = 27.2727... → 27.3 %
```

Дополнительная таблица «Сумма заказов по каждому покупателю» (LEFT JOIN + GROUP BY):

| Покупатель | Заказов | Сумма |
|---|---|---|
| Смирнова Ольга Ивановна | 3 | 12 279.99 |
| Сидорова Анна Викторовна | 1 | 5 600.00 |
| Иванов Пётр Сергеевич | 2 | 4 650.50 |
| Волкова Мария Алексеевна | 1 | 4 300.25 |
| Попов Артём Николаевич | 2 | 3 840.00 |
| Кузнецов Дмитрий Олегович | 2 | 2 550.75 |

SQL:

```sql
SELECT c.id, c.name,
       COUNT(o.id) AS orders_count,
       COALESCE(SUM(o.total_price), 0) AS sum_price
FROM customers c
LEFT JOIN orders o ON o.customer_id = c.id
GROUP BY c.id, c.name
ORDER BY sum_price DESC
```

`LEFT JOIN` нужен, чтобы покупатель без заказов тоже попал в таблицу (с суммой 0).

### 4.6. Экспорт

```java
FileChooser chooser = new FileChooser();
chooser.setTitle("Экспорт данных");
chooser.setInitialFileName("farmer_market_" + ...);
chooser.getExtensionFilters().addAll(
        new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"),
        new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
File file = chooser.showSaveDialog(ordersTable.getScene().getWindow());
if (file == null) {
    return;   // пользователь отменил
}
```

Выбор реализации:

```java
Exporter exporter = file.getName().toLowerCase().endsWith(".csv")
        ? new CsvExporter()
        : new ExcelExporter();
String path = exporter.export(
        new ArrayList<>(customersData),
        new ArrayList<>(ordersData),
        file.toPath());
```

| Пользователь выбрал | Класс | Что получится |
|---|---|---|
| `C:\...\farmer.xlsx` | `ExcelExporter` | книга Excel с листами |
| `C:\...\farmer.csv` | `CsvExporter` | CSV с разделителем `;` и BOM |

`Exporter` — интерфейс, `ExcelExporter` и `CsvExporter` — реализации. Вызов `exporter.export(...)` один и тот же, а поведение разное — это **полиморфизм**.

Экспортируется **текущий набор** `ordersData`: если применили фильтр «Курьер», в файл попадут только эти 4 заказа.

---

## 5. Урок 4. FXML, CSS, Maven, SQL, Docker и защита

### 5.1. FXML: четыре окна

| FXML | Контроллер | Что содержит |
|---|---|---|
| `main-window.fxml` | `MainWindowController` | 2 вкладки, таблицы, панель фильтров, детали заказа |
| `order-dialog.fxml` | `OrderDialogController` | ComboBox покупателя, DatePicker, сумма, комментарий |
| `customer-dialog.fxml` | `CustomerDialogController` | ФИО, телефон, email |
| `statistics-window.fxml` | `StatisticsController` | 11 показателей + таблица по покупателям |

Ключевые атрибуты:

- `fx:controller` — класс-контроллер;
- `fx:id` — имя поля в контроллере;
- `onAction="#method"` — обработчик кнопки;
- `stylesheets="@../css/app.css"` — стили (есть во всех четырёх FXML).

### 5.2. CSS: что оформлено

| Класс | Где используется |
|---|---|
| `.root-pane` | фон и шрифт главного окна |
| `.app-header`, `.app-title`, `.app-subtitle` | шапка |
| `.btn-primary`, `.btn-action`, `.btn-danger` | кнопки действий |
| `.orders-table`, `.customers-table` | таблицы, заголовки, строки |
| `.text-field`, `.date-picker`, `.combo-box`, `.text-area` | поля ввода |
| `.error-label` | красный текст ошибок в диалогах |
| `.field-label`, `.detail-caption`, `.detail-value` | подписи и значения |
| `.stats-header`, `.stats-value` | окно статистики |

CSS подключается к сцене главного окна и к корню каждого диалога. Если забыть `stylesheets` в FXML диалога, он откроется в стандартном оформлении, а `.error-label` не станет красным — именно эту ошибку мы исправили.

### 5.3. Maven: зачем каждый плагин

| Плагин | Зачем |
|---|---|
| `maven-compiler-plugin` | компиляция под Java 21 (`release=21`) |
| `maven-resources-plugin` | копирование `db.properties`, FXML, CSS, SQL в `target/classes` |
| `build-helper-maven-plugin` | добавление исходников КР1 (`../src/main/java`) |
| `maven-surefire-plugin` | запуск unit-тестов |
| `javafx-maven-plugin` | команда `mvn javafx:run` |
| `maven-jar-plugin` | главный класс в manifest JAR |

### 5.4. SQL: схема и ограничения

`sql/schema.sql`:

- `customers`: `id SERIAL PRIMARY KEY`, `name NOT NULL`, `phone NOT NULL UNIQUE`, `email NOT NULL UNIQUE`;
- `orders`: `id SERIAL PRIMARY KEY`, `customer_id NOT NULL`, `order_date DATE`, `status VARCHAR(20)`, `total_price NUMERIC(12,2) CHECK (total_price > 0)`, `delivery_type VARCHAR(30)`, `comment VARCHAR(255)`;
- внешний ключ `customer_id → customers(id)` с `ON DELETE RESTRICT`;
- проверки статуса и типа доставки через `CHECK`;
- индексы по `customer_id`, `status`, `order_date`.

`sql/seed.sql`: 6 покупателей и 11 заказов.

`reset-db.ps1` пересоздаёт схему и заливает данные заново.

### 5.5. Docker: что и зачем

В Docker работают **только демо-система из архива**:

| Контейнер | Что это | Порт |
|---|---|---|
| `student-hub-db-1` | PostgreSQL демо | 5433 |
| `student-hub-backend-1` | Spring Boot демо | 8080 |

Наше приложение и наша база КР1 в Docker **не запускаются**.

Команды:

```powershell
# запуск
cd C:\Users\Тимоха\PKSsemestr5\student-hub-suite-rebuilt\backend
docker compose --env-file .env -f docker-compose.yml up -d --wait

# проверка
docker ps

# остановка (данные сохраняются)
docker compose --env-file .env -f docker-compose.yml stop
```

Особенности этой сборки архива:

1. ` .env` лежит в `backend/`, а не в корне.
2. Порт базы — `5433`, а не `55432`.
3. `start-compose.ps1` проверяет маркер `STUDENT_HUB_COMPOSE_V3`, которого в этой сборке нет, поэтому запускаем канонической командой `docker compose ...`.

Проверки после запуска:

- Docker Desktop в состоянии Running;
- `docker ps` → оба контейнера `Up (healthy)`;
- <http://localhost:8080> открывается;
- <http://localhost:8080/actuator/health> → `{"status":"UP"}`.

### 5.6. Вопросы на защите — короткие ответы

**Что такое Stage, Scene и Node?**

- `Stage` — окно операционной системы (заголовок, рамка, крестик).
- `Scene` — содержимое окна (сцена).
- `Node` — любой элемент: кнопка, таблица, поле ввода.

**Зачем FXML?**

Чтобы описать интерфейс отдельно от логики. Дизайн правится в XML, не трогая Java-код.

**Как FXML связан с контроллером?**

Через `fx:controller` (класс), `fx:id` (поля с `@FXML`) и `onAction` (методы-обработчики). FXMLLoader создаёт контроллер, вставляет поля и вызывает `initialize()`.

**Зачем ObservableList?**

Это коллекция, которая уведомляет TableView об изменениях. `ordersData.setAll(...)` → таблица перерисовывается сама.

**Как обновляется TableView?**

Через `setItems(observableList)` и `setAll/add/remove` у списка. Вручную `refresh()` нужен только в особых случаях (например, изменились данные покупателя, а строки заказа остались те же).

**Где бизнес-логика?**

В сервисах: `OrderService` (правила №1–№5), `CustomerService` (проверки покупателя). Контроллеры только вызывают сервисы и показывают результат.

**Где работа с данными?**

В репозиториях: `OrderRepository`, `CustomerRepository`. Там SQL и `PreparedStatement`. Подключение — в `DatabaseManager`.

**Как обрабатываются исключения?**

Репозитории бросают `SQLException`; сервисы переводят их в `BusinessException` с понятным текстом; контроллеры ловят и показывают Alert или красную метку. Стектрейс пользователю не показывается.

**Как проверяются данные?**

Два уровня: валидация в диалоге (пустые поля, формат, диапазоны) и повторная проверка в сервисе (бизнес-правила, существование покупателя, UNIQUE).

**Как реализован поиск и фильтрация?**

Один SQL-запрос `findByCriteria`: поиск по id/дате/имени + фильтры по статусу и доставке. Значения передаются через `?` (PreparedStatement). Сортировка — в Java через `Comparator`/Stream API.

**Как считается статистика?**

SQL-агрегаты: `COUNT(*)`, `COUNT(*) WHERE status = ?`, `SUM/AVG/MIN/MAX`, `LEFT JOIN + GROUP BY` по покупателям. Результат складывается в `OrderStatistics`.

**Как выполняется экспорт?**

`FileChooser` выбирает путь; по расширению создаётся `ExcelExporter` или `CsvExporter`; вызывается `export(customers, orders, path)`. Жёстких путей нет.

**Как запускается Docker-демо?**

`docker compose --env-file .env -f docker-compose.yml up -d --wait` из `backend/`; проверка `docker ps`, `localhost:8080`, `/actuator/health`.

### 5.7. Что показать на защите

- [ ] запуск приложения `mvn javafx:run`;
- [ ] таблица заказов заполнена;
- [ ] добавление заказа через диалог;
- [ ] редактирование заказа;
- [ ] удаление с подтверждением;
- [ ] попытка нарушения правила №4 или №5 → понятное сообщение;
- [ ] поиск по имени (`Иванов`), по номеру (`2`), по дате (`2026-09-01`);
- [ ] фильтры «статус» и «доставка»;
- [ ] сортировка по дате и по сумме, в обе стороны;
- [ ] статистика (11 показателей);
- [ ] экспорт в `.xlsx` и `.csv` через FileChooser;
- [ ] вкладка «Покупатели», добавление/редактирование/удаление;
- [ ] `docker ps` → контейнеры healthy;
- [ ] <http://localhost:8080> и `/actuator/health`.

---

## 6. Домашние задания

### Задание 1 (к уроку 1)

Добавь в таблицу заказов столбец **«Телефон покупателя»**.

1. В `main-window.fxml` после колонки «Покупатель»:

   ```xml
   <TableColumn fx:id="colOrderPhone" text="Телефон" prefWidth="140"/>
   ```

2. В `MainWindowController`:

   ```java
   @FXML private TableColumn<Order, String> colOrderPhone;
   ```

3. В `setupOrdersTable()`:

   ```java
   colOrderPhone.setCellValueFactory(cd -> {
       Customer c = customersById.get(cd.getValue().getCustomerId());
       return new SimpleStringProperty(c != null ? c.getPhone() : "—");
   });
   ```

Проверка:

- заказ №1 → `+7-916-111-22-33`;
- заказ №4 → `+7-903-222-33-44`;
- если покупатель не найден → `—`.

**Бонус:** сделай сортировку по умолчанию «По убыванию» (`sortDirectionCombo.setValue("По убыванию")`) и объясни, что изменится.

### Задание 2 (к уроку 3)

Добавь третий фильтр — **минимальная сумма заказа**.

Подсказка:

1. В FXML добавь `TextField fx:id="minPriceField"`.
2. В контроллере прочитай значение и передай в сервис.
3. В репозитории добавь условие `o.total_price >= ?`.
4. Пустое поле = фильтр не применяется.

Проверка: при `minPrice = 3000` остаются заказы №2, 4, 8, 10, 12.

### Задание 3 (на понимание)

Ответь своими словами:

1. Почему пароль базы лежит в `db.properties`, а не в `DatabaseManager.java`?
2. Почему в таблице показывается имя покупателя, а не `customer_id`?
3. Что произойдёт, если в FXML указать `fx:id="ordersTable"`, а в контроллере поле назвать `orderTable`?
4. Почему сортировка сделана в Java, а не через `ORDER BY` из ввода пользователя?
5. Чем отличается `BusinessException` от `SQLException` и кто их обрабатывает?

---

## 7. Шпаргалка «одной фразой»

1. **Stage** — окно, **Scene** — содержимое, **Node** — элемент.
2. **FXML** — чертёж интерфейса, **Controller** — электрик, **CSS** — маляр.
3. **fx:id** — имя поля, **onAction** — имя метода.
4. **ObservableList** — коллекция, которая сама сообщает таблице об изменениях.
5. **Service** — бизнес-правила, **Repository** — SQL, **DatabaseManager** — подключение.
6. **PreparedStatement** — параметры через `?`, а не склейка строк → защита от SQL-инъекций.
7. **BigDecimal** — деньги без ошибок округления, **LocalDate** — даты.
8. **Enum** — фиксированный набор значений (статус, доставка) с русскими подписями.
9. **try-with-resources** — автоматическое закрытие Connection/Statement/ResultSet.
10. **Полиморфизм** — `Exporter exporter = new ExcelExporter()` или `new CsvExporter()`, вызов один.
11. **Docker** — только демо-система из архива; наша КР2 работает через JDBC с базой КР1.
12. **Ошибки** — пользователю понятный текст, а не стектрейс.

---

## 8. Известные ограничения (честно, для защиты)

1. Если в поиск ввести число больше `2 147 483 647`, `Integer.parseInt` бросит исключение — в Alert попадёт технический текст. Исправление: ограничить длину ввода или ловить `NumberFormatException` в `findByCriteria`.
2. `CustomerService.update()` проверяет только имя; формат телефона/email проверяется в диалоге. Для «защиты в глубину» можно продублировать проверки в сервисе.
3. Пароль в `db.properties` хранится открытым текстом — это допустимо для учебного проекта (ТЗ запрещает пароль **в исходном коде**), но в продакшене используют переменные окружения/секреты.
4. `start-compose.ps1` из архива проверяет маркер, которого нет в этой сборке; используем прямую команду `docker compose`.

---

*Файл создан для подготовки к защите КР2. При изменении кода обновляй соответствующие разделы.*
