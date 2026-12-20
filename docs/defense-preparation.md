# Конспект к защите КР1: разбор кода + код руками

Три части защиты:
1. объяснить любое место исходного кода проекта;
2. показать, что программа работает;
3. **написать код руками в текстовом редакторе** (без автодополнения) по темам ООП, JDBC и интерфейсы.

Всё ниже — Java 8, без библиотек, чтобы можно было набивать в блокноте.

---

## Часть A. Код с нуля: 12 задач

Рекомендация: открой пустой файл, набери каждую задачу **с закрытым примером**, повтори 2–3 раза.
Именно руками — читать бессмысленно.

### A1. Класс: инкапсуляция, конструктор, геттеры

```java
public class Book {
    private String title;      // private — инкапсуляция
    private double price;

    public Book(String title, double price) {
        if (title == null || title.isEmpty()) {
            throw new IllegalArgumentException("Название не может быть пустым");
        }
        if (price < 0) {
            throw new IllegalArgumentException("Цена не может быть отрицательной");
        }
        this.title = title;    // this — поле класса, а не параметр
        this.price = price;
    }

    public String getTitle() {
        return title;
    }

    public void setPrice(double price) {
        if (price < 0) {
            throw new IllegalArgumentException("Цена не может быть отрицательной");
        }
        this.price = price;
    }
}
```

Вопросы к этому коду:
- *Почему поля private?* — чтобы данные нельзя было испортить, минуя проверки (инкапсуляция).
- *Зачем геттер, если поле и так private?* — единственный контролируемый доступ.
- *Что такое `this.price`?* — поле класса вместо одноимённого параметра.

### A2. Наследование + переопределение + полиморфизм

```java
public class Animal {
    protected String name;

    public Animal(String name) {
        this.name = name;
    }

    public String speak() {
        return name + ": ...";
    }
}

public class Dog extends Animal {
    public Dog(String name) {
        super(name);            // вызов конструктора родителя
    }

    @Override                   // компилятор проверит, что метод реально переопределён
    public String speak() {
        return name + ": гав";
    }
}
```

Полиморфизм в одной строке:

```java
Animal a = new Dog("Шарик");
System.out.println(a.speak());   // "Шарик: гав" — вызывается метод Dog, а не Animal
```

Вопросы:
- *Что сделает `a.speak()`, если убрать `@Override`?* — то же самое; аннотация лишь ловит опечатки.
- *Можно ли `extends` два класса?* — нет, в Java только один родитель; много наследования — только у интерфейсов.

### A3. Абстрактный класс

```java
public abstract class Shape {          // abstract — создать нельзя
    private String color;

    public Shape(String color) {
        this.color = color;
    }

    public String getColor() {
        return color;                  // обычный метод — уже готов
    }

    public abstract double area();     // без тела: обязаны реализовать наследники

    public void printArea() {          // каркас алгоритма (Template Method)
        System.out.println("Площадь = " + area());
    }
}

public class Circle extends Shape {
    private double radius;

    public Circle(String color, double radius) {
        super(color);
        this.radius = radius;
    }

    @Override
    public double area() {
        return Math.PI * radius * radius;
    }
}
```

Вопросы:
- *Почему нельзя `new Shape("red")`?* — абстрактный класс не инстанцируется.
- *Абстрактный метод vs default-метод интерфейса?* — абстрактный **не имеет** тела и обязателен; default — имеет, можно не переопределять.
- *Может ли абстрактный класс быть без абстрактных методов?* — да, просто запрет на создание.

### A4. Интерфейс + реализация + полиморфизм

```java
public interface Repository {
    Object findById(int id);
    java.util.List findAll();
    void delete(int id);
}

public class CustomerRepository implements Repository {
    @Override
    public Object findById(int id) {
        return null;    // здесь будет JDBC
    }

    @Override
    public java.util.List findAll() {
        return new java.util.ArrayList();
    }

    @Override
    public void delete(int id) {
        // ...
    }
}
```

Полиморфизм — одна переменная, разные объекты:

```java
Repository repo = new CustomerRepository();
repo.findAll();        // выполнится реализация CustomerRepository
```

Обобщённый (generic) вариант — ровно то, что в проекте:

```java
public interface Repository<T> {
    T save(T entity);
    java.util.Optional<T> findById(int id);
    java.util.List<T> findAll();
}
```

Вопросы:
- *Сколько методов обязан реализовать класс?* — все абстрактные (или сам стать abstract).
- *Можно ли в интерфейсе иметь поля?* — только `public static final`.
- *Чем `interface` отличается от `abstract class`?* — у интерфейса нет конструкторов, полей состояния и одного родителя; зато им можно «подмешать» поведение нескольким классам.

### A5. Enum с состоянием и логикой

```java
public enum Status {
    NEW("Новый"),
    IN_PROGRESS("В работе"),
    DONE("Готово"),
    CANCELLED("Отменён");

    private final String label;        // поле у enum

    Status(String label) {             // конструктор enum
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isFinal() {         // бизнес-логика прямо в enum
        return this == DONE || this == CANCELLED;
    }

    public static Status fromString(String value) {   // строка -> enum
        if (value == null) {
            throw new IllegalArgumentException("Статус не задан");
        }
        return Status.valueOf(value.trim().toUpperCase());
    }
}
```

Вопросы:
- *Почему лучше, чем `String status`?* — компилятор не даст мусорное значение, есть `values()` и `valueOf`, логика живёт рядом со значениями.
- *Что вернёт `valueOf("done")`?* — `IllegalArgumentException` (нужен `toUpperCase()`).

### A6. Свои исключения + try/catch/finally/throws

```java
public class BusinessException extends RuntimeException {   // unchecked
    private final int ruleNumber;

    public BusinessException(int ruleNumber, String message) {
        super(message);          // сообщение уходит в родителя
        this.ruleNumber = ruleNumber;
    }

    public int getRuleNumber() {
        return ruleNumber;
    }
}
```

Использование:

```java
public void create(int customerId) {
    if (customerId <= 0) {
        throw new BusinessException(1, "Нужен покупатель");
    }
}

try {
    service.create(-1);
} catch (BusinessException e) {
    System.out.println("Правило №" + e.getRuleNumber() + ": " + e.getMessage());
} catch (java.sql.SQLException e) {
    System.out.println("Ошибка БД: " + e.getMessage());
} finally {
    System.out.println("выполняется всегда");
}
```

Вопросы:
- *checked vs unchecked?* — checked (`Exception`) компилятор заставляет ловить или объявлять через `throws`; unchecked (`RuntimeException`) — нет.
- *Чем `catch` отличается от `throws`?* — `catch` **ловит** здесь же, `throws` **перекладывает** на вызывающего код.
- *Когда `finally` не выполнится?* — только если до него вызван `System.exit()` или машина выключилась.

### A7. Коллекции + Comparator + Stream

```java
import java.util.*;
import java.util.stream.Collectors;

List<String> names = new ArrayList<>();
names.add("Иван");
names.add("Пётр");
names.add("Анна");

// HashMap: ключ -> значение
Map<String, Integer> ages = new HashMap<>();
ages.put("Иван", 30);

// сортировка через Comparator
Collections.sort(names, new Comparator<String>() {
    @Override
    public int compare(String a, String b) {
        return a.length() - b.length();
    }
});

// то же лямбдой + Stream API (как в OrderService.sort())
List<String> sorted = names.stream()
        .filter(n -> n.length() > 2)                       // отбор
        .sorted(Comparator.comparing(String::length).reversed())  // сортировка
        .collect(Collectors.toList());                     // сбор в список
```

Вопросы:
- *В чём разница `List` и `Set`?* — у списка порядок и дубли, у множества — нет.
- *Что такое `Comparator`?* — объект, умеющий сравнить два элемента.
- *Где в нашем проекте Stream?* — `OrderService.sort()`.

### A8. JDBC: подключение и INSERT

```java
import java.sql.*;

String url = "jdbc:postgresql://localhost:5432/farmer_market";
String user = "postgres";
String password = "postgres";

String sql = "INSERT INTO customers (name, phone) VALUES (?, ?)";

try (Connection connection = DriverManager.getConnection(url, user, password);
     PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

    ps.setString(1, "Иванов Иван");     // вместо конкатенации строк
    ps.setString(2, "+7-900-000-00-00");
    ps.executeUpdate();

    try (ResultSet keys = ps.getGeneratedKeys()) {
        if (keys.next()) {
            int id = keys.getInt(1);    // id, выданный SERIAL
        }
    }
} catch (SQLException e) {
    e.printStackTrace();
}
```

Вопросы:
- *Разделы URL?* `jdbc` — протокол, `postgresql` — драйвер, `localhost:5432` — сервер, `farmer_market` — база.
- *Зачем `RETURN_GENERATED_KEYS`?* — без него не узнать выданный базой `id`.
- *Что закроется автоматически?* — `Connection`, `PreparedStatement`, `ResultSet` (try-with-resources).

### A9. JDBC: SELECT в список объектов

```java
String sql = "SELECT id, name FROM customers WHERE LOWER(name) LIKE LOWER(?) ORDER BY id";
List<Customer> result = new ArrayList<>();

try (Connection connection = DriverManager.getConnection(url, user, password);
     PreparedStatement ps = connection.prepareStatement(sql)) {

    ps.setString(1, "%" + part + "%");          // маска — параметром!

    try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
            result.add(new Customer(
                    rs.getInt("id"),
                    rs.getString("name")));
        }
    }
} catch (SQLException e) {
    e.printStackTrace();
}
```

Вопросы:
- `executeQuery` vs `executeUpdate`?* — первый для `SELECT` (возвращает `ResultSet`), второй для `INSERT/UPDATE/DELETE` (возвращает число строк).
- *Что сделает `rs.next()`?* — сдвигает курсор, `false`, если строк больше нет.
- *Какие три объекта обязательны в JDBC?* — `Connection`, `PreparedStatement`, `ResultSet`.

### A10. Statement vs PreparedStatement (пишут почти всегда)

```java
// НЕПРАВИЛЬНО: конкатенация — SQL-инъекция + перекомпиляция каждый раз
Statement st = connection.createStatement();
ResultSet rs = st.executeQuery(
        "SELECT * FROM customers WHERE phone = '" + phone + "'");

// ПРАВИЛЬНО: параметризованный запрос, безопасен и переиспользуется
String sql = "SELECT * FROM customers WHERE phone = ?";
PreparedStatement ps = connection.prepareStatement(sql);
ps.setString(1, phone);
ResultSet rs = ps.executeQuery();
```

Коротко: `PreparedStatement` парсится **один раз**, значение уходит **отдельно от текста** и никогда не станет кодом SQL.

### A11. Интерфейс + класс-обёртка доступа к БД (единый стиль проекта)

```java
public interface Exporter {
    String export(List data) throws Exception;
    String getExtension();
}

public class CsvExporter implements Exporter {
    @Override
    public String export(List data) throws Exception {
        // запись в файл
        return "export/data.csv";
    }

    @Override
    public String getExtension() {
        return ".csv";
    }
}

// полиморфизм
Exporter e = new CsvExporter();
String path = e.export(list);
```

### A12. equals / hashCode (спрашивают по ООП)

```java
@Override
public boolean equals(Object o) {
    if (this == o) return true;                       // тот же объект
    if (!(o instanceof Customer)) return false;       // другой класс
    Customer c = (Customer) o;
    return id == c.id;                                // равенство по id
}

@Override
public int hashCode() {
    return Objects.hash(id);                          // обязано совпадать с equals
}
```

Вопросы: *почему связка, а не только `equals`?* — объекты кладутся в `HashSet`/`HashMap`,
хеш считается первым; при несовпадении два равных объекта не найдут друг друга.

---

## Часть B. Тест работоспособности (показываю живьём)

### Быстрый сценарий (~3 минуты)

1. `.\reset-db.ps1` — сброс к тестовым данным (иначе id будут непредсказуемые).
2. `.\run.ps1` — запуск.
3. `8` — показать таблицы БД (видно 6 покупателей и 12 заказов).
4. `2 → 3` — создать заказ с `customer_id = 0` → «Правило №1».
5. `2 → 3` — создать заказ с `customer_id = 99` → «Правило №2».
6. `2 → 3` — создать заказ с суммой `0` → «Правило №3».
7. `2 → 4` — изменить заказ №7 (статус COMPLETED) → «Правило №4».
8. `2 → 5` — удалить заказ №4 (COMPLETED) → «Правило №5».
9. `3 → 2` — поиск по покупателю №3 → 3 заказа.
10. `4 → 1` — фильтр `CONFIRMED` → 3 заказа.
11. `5 → 1 → 1` — сортировка по сумме по возрастанию.
12. `6` — статистика: 8 показателей.
13. `7 → 1` — экспорт в Excel → открыть файл из `export/` и показать 2 листа.
14. `0` — выход.

Автовариант (если спросят «запусти всё сам»):

```powershell
cmd /c "mvn -q compile exec:java < test-input.txt"
```

### Что говорить, когда программа «падает»

| Ситуация | Ответ |
|---|---|
| Не подключается БД | «Проверяем службу PostgreSQL и `db.properties`; до старта `Main` вызывает `DatabaseManager.isAvailable()` и сообщает об ошибке без падения стека» |
| Не тот id в демо | «`SERIAL`-счётчик не откатывается при удалении — нужен `reset-db.ps1`» |
| Кракозябры в консоли | «Проблема кодировки Windows; `run.ps1` ставит `chcp 65001` и кодировочные флаги JVM» |

---

## Часть C. Разбор любого места кода: горячие точки

Здесь — конкретные строки проекта, которые чаще всего показывают пальцем.

### `Main.java`

| Строка/место | Что отвечать |
|---|---|
| `BufferedReader IN = new BufferedReader(new InputStreamReader(System.in, UTF_8))` | почему не один `Scanner`: читаем строки целиком и сами парсим; UTF-8 — кириллица |
| `private Main() {}` | утилитарный класс: создавать экземпляр нельзя, только `static main` |
| `interface MenuAction { void run() throws Exception; }` | свой функциональный интерфейс — чтобы **лямбда** внутри меню могла пробросить `SQLException` наружу, где ловит `safe()` |
| `safe(MenuAction action)` | единая точка обработки ошибок: `BusinessException` → «Правило №N», `EntityNotFoundException` → «не найден», `SQLException` → «Ошибка SQL». Из-за этого **программа не падает** и остаётся в подменю |
| `while (inMenu)` в каждом подменю | требование ТЗ: после операции возврат в то же меню, выход — `0. Назад` |
| `System.exit(0)` в `readLine` при `line == null` | конец ввода (Ctrl+Z / `test-input.txt`) — штатный выход, а не авария |
| `readInt` с `while (true)` | ввод `abc` не роняет программу: ловим `NumberFormatException`, печатаем ошибку, спрашиваем снова |
| `new BigDecimal(line.replace(',', '.'))` | допускаем ввод `1500,50` вместо `1500.50` |
| `money()` + `Locale.forLanguageTag("ru-RU")` | разделитель разрядов и запятая как дробная часть |
| отсутствие слова `SELECT` | требование ТЗ: SQL не в консольном меню |

### `util/DatabaseManager.java`

| Место | Что отвечать |
|---|---|
| `static { loadProperties(); Class.forName("org.postgresql.Driver"); }` | статический блок выполняется **один раз** при первом обращении к классу; `Class.forName` загружает драйвер, который регистрирует себя в `DriverManager` |
| `getResourceAsStream("db.properties")` | файл читается **из classpath**, а не с диска — работает и в IDE, и в jar |
| `System.getenv("DB_URL")` после `loadProperties` | переменная окружения имеет приоритет над файлом (12-фактор) |
| `DriverManager.getConnection(url, user, password)` | место, где драйвер превращает Java-вызовы в сетевой протокол PostgreSQL |
| `connection.isClosed()` в `getConnection` | соединение может протухнуть — переподключаемся |
| `isAvailable()` → `SELECT 1` | «пинг» базы перед стартом |
| `tableExists()` → `information_schema.tables` | стандартный каталог PostgreSQL — «а есть ли таблица?» |
| `setAutoCommit(false)` / `commit()` / `rollback()` | выполнение `schema.sql` — **одна транзакция**: если упало серединой, откатывается всё, «полусхемы» не будет |
| `Statement.execute()` **только** здесь | оправданно: скрипт — много команд через `;`, а `PreparedStatement` принимает ровно одну. В рабочих запросах — только `PreparedStatement` |
| `splitSql()` | вырезает строки `--`, делит по `;` (учитывает, что `;` может быть внутри строки) |
| `private DatabaseManager()` | статический утилитарный класс |

### `repository/OrderRepository.java`

| Место | Что отвечать |
|---|---|
| `private static final String SQL_...` | SQL собран **один раз**, лежит константой; меняется только в одном месте |
| `?` в запросах | плейсхолдеры: текст запроса и значения разведены → нет SQL-инъекций |
| `prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)` | просим базу вернуть выданный `SERIAL id` |
| `statement.setInt(1, ...)` / `setString(2, ...)` | нумерация с **1**, а не с 0 (в отличие от массивов Java) |
| `rs.next()` в `while` | курсор идёт по строкам, `false` на конце |
| `try (Connection ...; PreparedStatement ...; ResultSet ...)` | try-with-resources: закрытие в обратном порядке даже при исключении, `finally` писать не надо |
| `executeQuery() > 0` в `delete/update` | возвращает число затронутых строк — значит, запись была |
| `Optional.of(map(rs)) : Optional.empty()` | «есть» или «нет» без null — вызывающий обязан решить, что делать |
| `interface ParamBinder` + `query(sql, binder)` | **свой функциональный интерфейс**: обвязка SELECT написана один раз, а чем заполнить `?`, решает лямбда вызывающего — это и есть DRY |
| `stmt.setDate(1, Date.valueOf(date))` | `LocalDate` несовместим напрямую с JDBC — конвертируем в `java.sql.Date` |
| `status.name()` при записи и `OrderStatus.fromString()` при чтении | enum ↔ строка в БД: `name()` кладёт `CREATED`, `fromString` читает обратно с проверкой |
| `COALESCE(SUM(total_price), 0)` | у пустой таблицы `SUM` вернёт `NULL` — `COALESCE` заменяет на 0 |
| `LEFT JOIN ... GROUP BY` | **левое** соединение: нужны все покупатели, даже без единого заказа (там будет 0) |

### `service/OrderService.java`

| Место | Что отвечать |
|---|---|
| `private final OrderRepository ...` + конструктор | поля `final` + внедрение через конструктор (dependency injection руками) |
| `throw new BusinessException(1, "...")` | правило живёт **в сервисе**, а не в меню и не в SQL — слой бизнес-логики |
| `existing.getStatus().isFinal()` | правило №4: вся логика «завершён/отменён» инкапсулирована в enum, сервис лишь спрашивает |
| `customerExists(customerId)` | правило №2: сначала проверка ссылки на существующего покупателя |
| `orElseThrow(() -> new EntityNotFoundException(...))` | ленивая лямбда: сообщение собирается только если записи нет |
| `Comparator.comparing(Order::getTotalPrice)` | ссылка на метод + типизированное сравнение `BigDecimal` |
| `direction == Direction.DESC ? comparator.reversed() : comparator` | один компаратор разворачивается, а не пишется два |
| `orders.stream().sorted(...).collect(Collectors.toList())` | Stream API: поток → сортировка → сбор; исходный список не меняется |
| `enum SortField {PRICE, DATE}` **внутри класса** | типизированный выбор поля вместо строки: опечатка — ошибка компиляции |
| `for (OrderStatus s : OrderStatus.values())` | перебор всех статусов для статистики — новый статус появится в отчёте автоматически |
| `catch (SQLException e) → BusinessException` | «сырой» SQL наверх не уходит: сервис переводит его в понятное сообщение |

### `service/CustomerService.java`

| Место | Что отвечать |
|---|---|
| `"23505".equals(e.getSQLState())` | стандартный SQLSTATE PostgreSQL = нарушение UNIQUE. Ловим **код**, а не текст ошибки (текст зависит от локали) |
| `e.getSQLState().startsWith("23")` | весь класс `23` = нарушение целостности → это сработал `ON DELETE RESTRICT` при удалении покупателя с заказами |

### `model/`

| Место | Что отвечать |
|---|---|
| два конструктора в `Customer`/`Order` | один — «читаю из БД» (id уже известен), второй — «создаю нового» (id = -1, назначит база) |
| `BigDecimal` вместо `double` | деньги: `double` даёт 0.1+0.2 = 0.30000000000000004 |
| `isFinal()` в `OrderStatus` | бизнес-правило №4 и №5 живут в enum |
| `equals/hashCode` по `id` | объекты сравниваются по первичному ключу; пара обязательна из-за HashMap/HashSet |
| `enum` в целом | значения фиксированы компилятором, есть `values()`, `valueOf()`, логика рядом со значениями |

### `util/ExcelExporter.java`, `CsvExporter.java`

| Место | Что отвечать |
|---|---|
| `implements Exporter` у обоих | полиморфизм: в `exportMenu` переменная `Exporter` указывает то на `ExcelExporter`, то на `CsvExporter` |
| `new XSSFWorkbook()` | OOXML-формат `.xlsx` (для старого `.xls` был бы `HSSFWorkbook`) |
| `'\uFEFF'` в CSV | BOM — без него Excel не угадает UTF-8 и покажет кракозябры |
| `Files.createDirectories(Paths.get("export"))` | папки может не быть при первом запуске — создаём на всякий случай |
| `sheet.autoSizeColumn(i)` | ширина колонки по содержимому |

### `sql/schema.sql`

| Место | Что отвечать |
|---|---|
| `SERIAL` | счётчик + автоматически создаётся `orders_id_seq`; альтернатива `GENERATED ALWAYS AS IDENTITY` |
| `CHECK (total_price > 0)` | дублирование правила №3 **на уровне БД** — последний рубеж, если кто-то запишет мимо приложения |
| `FOREIGN KEY ... ON DELETE RESTRICT` | нельзя удалить покупателя, у которого есть заказы (в Java это же сообщение даёт `CustomerService.delete`) |
| `ON UPDATE CASCADE` | при смене id покупателя ссылки в заказах обновятся автоматически |
| индексы `idx_orders_*` | ускоряют `WHERE customer_id/status/order_date` — таблица будет расти |
| `VARCHAR` vs `TEXT` | `VARCHAR(n)` с ограничением длины — жёстче, проверяется на вставке |

### `sql/seed.sql`

| Место | Что отвечать |
|---|---|
| `ALTER SEQUENCE ... RESTART WITH 1` | сбрасывает счётчик, чтобы после пересоздания базы id шли с 1 |
| `NULL` в комментариях части заказов | специально: показать, что программа переносит пустые значения |
| 5 статусов и 3 доставки | требование ТЗ «минимум 3 различных значения статуса» выполнено с запасом |

---

## Часть D. Вопросы «по лекциям», коротко

- **Четыре столпа ООП:** инкапсуляция (private + методы), наследование (`extends`), полиморфизм (одна ссылка — разное поведение), абстракция (интерфейсы и абстрактные классы).
- **Класс vs объект:** класс — описание, объект — экземпляр в памяти.
- **Интерфейс vs абстрактный класс:** контракт «что умеет» vs основа «из чего сделан»; у интерфейса нет полей состояния и конструктора, но им можно «подмешать» поведение многим классам.
- **Зачем generics `<T>`:** типобезопасность без приведений `(Customer) obj` и без `ClassCastException` в рантайме.
- **Паттерны в проекте:** Repository (доступ к данным), DAO-подход, Template Method (общий `query()` в репозитории), DTO (`OrderStatistics`), Service Layer.
- **Транзакция ACID:** свойство, набор операций либо выполняется целиком, либо откатывается (`executeScript`).
- **Инъекция SQL:** когда пользовательский ввод склеивается со строкой запроса и становится его частью; защита — `PreparedStatement`.
- **Почему слои (Console → Service → Repository → БД):** каждый слой можно заменить, не трогая остальные; в КР3 UI станет JavaFX/Spring, а слои останутся.
