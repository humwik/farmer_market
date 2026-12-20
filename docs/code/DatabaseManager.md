# `DatabaseManager.java` — единственная точка подключения к PostgreSQL

**Путь:** `src/main/java/ru/mirea/farmermarket/util/DatabaseManager.java`
**Слой:** инфраструктура / работа с БД
**Роль:** читает настройки, создаёт `Connection`, проверяет доступность базы,
при первом запуске создаёт таблицы и заливает тестовые данные.

---

## 1. Общая идея

Все остальные классы (репозитории, приложение) **не создают подключение сами**.
Они зовут:

```java
DatabaseManager.getConnection()
```

Это удобно:

- пароль и URL хранятся в одном месте;
- легко заменить базу (поменял `db.properties` — заработало везде);
- проще объяснить на защите: «JDBC-подключение инкапсулировано в утилитном классе».

Класс `final` и с приватным конструктором — значит, **создать объект нельзя**.
Используются только статические методы, как у `Math`.

---

## 2. Построчный разбор

> Каждая строка файла входит в один из диапазонов таблицы.
> Номера строк соответствуют исходнику.

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.util;` | Класс лежит в пакете `util` — «вспомогательные утилиты». |
| 2 | пустая | Разделитель. |
| 3–4 | `import java.io.IOException;` `import java.io.InputStream;` | Нужны для чтения `db.properties` и SQL-скриптов. |
| 5–8 | `StandardCharsets`, `Files`, `Path`, `Paths` | Работа с файлами и кодировкой UTF-8. |
| 9–14 | `Connection`, `DriverManager`, `PreparedStatement`, `ResultSet`, `SQLException`, `Statement` | Пять главных классов JDBC. `DriverManager` создаёт соединение, `PreparedStatement` — параметризованный запрос, `ResultSet` — таблица результата. |
| 15 | `import java.util.Properties;` | `Properties` — набор пар «ключ=значение» для файла настроек. |
| 16 | пустая | — |
| 17–26 | Javadoc `/** ... */` | Документация: класс — единственное место, где «знают» о подключении. Перечислены три обязательных объекта JDBC. |
| 27 | `public final class DatabaseManager {` | `final` запрещает наследование: логику подключения нельзя подменить наследником. |
| 28 | пустая | — |
| 29–30 | `private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/farmer_market";` | Значение по умолчанию, если `db.properties` не найден. `jdbc:postgresql://` — протокол, `localhost` — хост, `5432` — порт, `farmer_market` — имя базы. |
| 31 | `private static final String DEFAULT_USER = "postgres";` | Логин по умолчанию. |
| 32 | `private static final String DEFAULT_PASSWORD = "postgres";` | Пароль по умолчанию. В исходнике это лишь fallback; реальный пароль — в `db.properties` или переменной окружения. |
| 33 | пустая | — |
| 34–36 | `private static String url = DEFAULT_URL;` и т.д. | Изменяемые статические поля. При старте класса получают значения по умолчанию, затем могут быть перезаписаны из файла/окружения. |
| 37 | пустая | — |
| 38 | `static {` | Статический блок выполняется **один раз** при первом обращении к классу (например, при вызове `getConnection()`). |
| 39 | `loadProperties();` | Читает `db.properties`, затем переменные окружения. К этому моменту `url/user/password` уже равны значениям по умолчанию. |
| 40–42 | `try { Class.forName("org.postgresql.Driver"); }` | Загружает класс JDBC-драйвера. Внутри драйвера есть статический блок, который регистрирует себя в `DriverManager`. Без этого `getConnection` не поймёт, как соединяться с PostgreSQL. |
| 43–46 | `catch (ClassNotFoundException e) { throw new ExceptionInInitializerError(...); }` | Если драйвера нет в classpath — приложение не сможет работать. Бросаем ошибку инициализации с понятным текстом, а не молча падаем позже. |
| 47 | `}` | Конец static-блока. |
| 48 | пустая | — |
| 49–50 | `private DatabaseManager() { }` | Приватный конструктор: `new DatabaseManager()` не скомпилируется. Класс — набор статических методов. |
| 51 | пустая | — |
| 52 | Javadoc | Объясняет порядок: сначала файл, потом переменные окружения. |
| 53 | `private static void loadProperties() {` | Метод только читает настройки, ничего не возвращает. |
| 54 | `Properties props = new Properties();` | Создаётся пустой набор пар ключ-значение. |
| 55–56 | `try (InputStream in = DatabaseManager.class.getClassLoader().getResourceAsStream("db.properties")) {` | Ищет `db.properties` в **classpath** (в Maven это `src/main/resources`, после сборки — `target/classes`). `try-with-resources` закроет поток автоматически. |
| 57 | `if (in != null) {` | Если файл найден. Если нет — остаются значения по умолчанию. |
| 58 | `props.load(in);` | Читает файл формата `ключ=значение`. Например: `db.url=jdbc:postgresql://localhost:5432/farmer_market`. |
| 59 | `url = props.getProperty("db.url", url);` | Берёт `db.url`; если ключа нет — оставляет текущее `url`. |
| 60 | `user = props.getProperty("db.user", user);` | То же для логина. |
| 61 | `password = props.getProperty("db.password", password);` | То же для пароля. |
| 62 | `}` | Конец `if`. |
| 63–65 | `catch (IOException e) { System.err.println(...); }` | Ошибка чтения файла не роняет приложение: печатаем предупреждение и работаем с defaults. |
| 66–68 | `if (System.getenv("DB_URL") != null) { url = System.getenv("DB_URL"); }` | Переменная окружения имеет **приоритет** над файлом. Удобно для Docker/CI, где настройки задаются снаружи. |
| 69–71 | `if (System.getenv("DB_USER") != null) { user = ...; }` | То же для пользователя. |
| 72–74 | `if (System.getenv("DB_PASSWORD") != null) { password = ...; }` | То же для пароля. Пароль можно не хранить в файле вообще. |
| 75 | `}` | Конец `loadProperties`. |
| 76 | пустая | — |
| 77–80 | Javadoc | «Новое соединение. Каждый вызывающий обязан закрыть его». |
| 81–83 | `public static Connection getConnection() throws SQLException { return DriverManager.getConnection(url, user, password); }` | Создаёт **новое** соединение при каждом вызове. `SQLException` не глотается — пусть вызывающий решает, что делать. |
| 84 | пустая | — |
| 85–89 | Javadoc | Описание проверки доступности. |
| 90 | `public static boolean isAvailable() {` | Возвращает `true/false`, не бросает исключение наружу. |
| 91 | `String sql = "SELECT 1";` | Самый лёгкий запрос: база просто должна ответить. |
| 92–94 | `try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql); ResultSet rs = statement.executeQuery()) {` | Три ресурса в одном `try`: соединение → запрос → результат. Все закроются в обратном порядке автоматически. |
| 95 | `return rs.next() && rs.getInt(1) == 1;` | `rs.next()` — есть ли строка; `getInt(1)` — первое поле (это `1`). Если оба условия истинны — база жива. |
| 96–98 | `catch (SQLException e) { return false; }` | Любая ошибка подключения → `false`. Приложение покажет «База недоступна» и закроется. |
| 99 | `}` | Конец метода. |
| 100 | пустая | — |
| 101–104 | Javadoc | «Создание схемы и данных, если таблиц ещё нет». |
| 105 | `public static void ensureSchema() throws SQLException {` | Может бросить `SQLException` — приложение обязано обработать. |
| 106 | `if (tableExists("customers") && tableExists("orders")) {` | Проверяем **обе** таблицы. Если есть только одна — схема считается неполной. |
| 107 | `return;` | Всё уже создано — выходим, данные не трогаем. |
| 108 | `}` | Конец проверки. |
| 109 | `executeScript("sql/schema.sql");` | Создаёт таблицы, ключи, индексы. |
| 110 | `executeScript("sql/seed.sql");` | Заливает 6 покупателей и 11 заказов. |
| 111 | `System.out.println(...)` | Сообщение в консоль для разработчика. |
| 112 | `}` | Конец `ensureSchema`. |
| 113 | пустая | — |
| 114 | `private static boolean tableExists(String table) {` | Приватная проверка одной таблицы. |
| 115–116 | `String sql = "SELECT 1 FROM information_schema.tables WHERE table_schema = ? AND table_name = ?";` | `information_schema` — системный каталог PostgreSQL. Ищем таблицу по схеме `public` и имени. |
| 117–118 | `try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {` | Открываем соединение и готовим запрос. |
| 119 | `statement.setString(1, "public");` | Первый `?` — схема. |
| 120 | `statement.setString(2, table);` | Второй `?` — имя таблицы (`customers` или `orders`). |
| 121–123 | `try (ResultSet rs = statement.executeQuery()) { return rs.next(); }` | Если строка найдена — таблица существует. |
| 124–126 | `catch (SQLException e) { return false; }` | Ошибка → считаем, что таблицы нет (тогда `ensureSchema` попробует создать). |
| 127 | `}` | Конец метода. |
| 128 | пустая | — |
| 129–132 | Javadoc | Скрипт выполняется в одной транзакции. |
| 133 | `private static void executeScript(String resourcePath) throws SQLException {` | Принимает путь к ресурсу, например `sql/schema.sql`. |
| 134 | `String script = readScript(resourcePath);` | Читает весь файл в строку. |
| 135–137 | `if (script == null || script.trim().isEmpty()) { return; }` | Нет файла или он пустой — тихо выходим. |
| 138 | `try (Connection connection = getConnection()) {` | Соединение закроется автоматически. |
| 139 | `connection.setAutoCommit(false);` | Выключаем автокоммит: несколько команд выполняются как **одно целое**. |
| 140 | `try (Statement statement = connection.createStatement()) {` | `Statement` подходит для DDL-скрипта, где параметров нет. |
| 141–143 | `for (String command : splitSql(script)) { statement.execute(command); }` | Скрипт разбит на команды; выполняем по очереди. |
| 144 | `connection.commit();` | Фиксируем все изменения. |
| 145–147 | `catch (SQLException e) { connection.rollback(); throw e; }` | Если хоть одна команда упала — откатываем всё и пробрасываем ошибку. |
| 148–150 | `finally { connection.setAutoCommit(true); }` | Возвращаем соединение в обычный режим (хотя оно всё равно закроется). |
| 151 | `}` | Конец `try` соединения. |
| 152 | `}` | Конец метода. |
| 153 | пустая | — |
| 154 | Javadoc | «Можно прочитать из classpath либо из файловой системы». |
| 155 | `private static String readScript(String resourcePath) {` | Возвращает текст скрипта или `null`. |
| 156 | `try (InputStream in = ...getResourceAsStream(resourcePath)) {` | Сначала ищем в classpath: Maven копирует `sql/` в `target/classes/sql/`. |
| 157–159 | `if (in != null) { return new String(readAll(in), UTF_8); }` | Нашли — читаем все байты и превращаем в строку UTF-8. |
| 160–163 | `Path path = Paths.get(resourcePath); if (Files.exists(path)) { return new String(Files.readAllBytes(path), UTF_8); }` | Если в classpath нет — пробуем прочитать относительно текущей папки (запуск из IDE). |
| 164–166 | `catch (IOException e) { System.err.println(...); }` | Ошибка чтения — предупреждение в консоль. |
| 167 | `return null;` | Ничего не нашли. |
| 168 | `}` | Конец метода. |
| 169 | пустая | — |
| 170 | `private static byte[] readAll(InputStream in) throws IOException {` | Читает поток целиком в массив байт. |
| 171 | `java.io.ByteArrayOutputStream out = new ByteArrayOutputStream();` | Буфер, куда складываем прочитанное. |
| 172 | `byte[] buffer = new byte[8192];` | Читаем порциями по 8 КБ. |
| 173 | `int read;` | Сколько байт прочитано за раз. |
| 174–176 | `while ((read = in.read(buffer)) != -1) { out.write(buffer, 0, read); }` | `-1` — конец потока. Пишем только реально прочитанные байты. |
| 177 | `return out.toByteArray();` | Превращаем буфер в массив. |
| 178 | `}` | Конец метода. |
| 179 | пустая | — |
| 180 | Javadoc | «Разбиение с учётом `;` в строках и комментариев» (на самом деле учитываются только строки-комментарии — см. ограничения). |
| 181 | `private static String[] splitSql(String script) {` | Возвращает массив команд. |
| 182 | `StringBuilder cleaned = new StringBuilder();` | Сюда собираем скрипт без комментариев. |
| 183 | `for (String line : script.split("\r?\n")) {` | Делим на строки: `\r\n` (Windows) и `\n` (Linux). |
| 184 | `String trimmed = line.trim();` | Убираем пробелы по краям. |
| 185–187 | `if (trimmed.startsWith("--")) { continue; }` | Строка-комментарий пропускается. |
| 188 | `cleaned.append(line).append('\n');` | Обычная строка добавляется обратно. |
| 189 | `}` | Конец цикла. |
| 190 | `return cleaned.toString().split(";");` | Делим по точке с запятой. |
| 191 | `}` | Конец метода. |
| 192 | `}` | Конец класса. |

---

## 3. Переменные и объекты

| Имя | Тип | Что означает | Откуда берётся / куда идёт |
|---|---|---|---|
| `DEFAULT_URL` | `String` (static final) | Адрес базы по умолчанию | Константа класса |
| `DEFAULT_USER` | `String` | Логин по умолчанию | Константа |
| `DEFAULT_PASSWORD` | `String` | Пароль по умолчанию | Константа |
| `url` | `String` (static) | Реальный адрес базы | `db.properties` → env `DB_URL` → `getConnection()` |
| `user` | `String` (static) | Реальный логин | `db.properties` → env `DB_USER` |
| `password` | `String` (static) | Реальный пароль | `db.properties` → env `DB_PASSWORD` |
| `props` | `Properties` | Пары из `db.properties` | Локально в `loadProperties()` |
| `in` | `InputStream` | Поток чтения файла | Закрывается автоматически |
| `sql` | `String` | Текст запроса | Локально в методах |
| `connection` | `Connection` | Соединение с PostgreSQL | `getConnection()` → закрывается `try` |
| `statement` | `PreparedStatement` / `Statement` | Запрос | Создаётся из `connection` |
| `rs` | `ResultSet` | Результат `SELECT` | Читается `rs.next()` |
| `script` | `String` | Весь SQL-скрипт | `readScript()` |
| `command` | `String` | Одна SQL-команда | `splitSql()` |
| `cleaned` | `StringBuilder` | Скрипт без комментариев | `splitSql()` |
| `buffer` | `byte[]` | Буфер 8192 байта | `readAll()` |
| `read` | `int` | Число прочитанных байт | `-1` = конец |

---

## 4. Связи

```text
FarmerMarketFxApplication
    ├── isAvailable()  → true / false
    └── ensureSchema() → schema.sql + seed.sql

CustomerRepository ──┐
OrderRepository    ──┼── getConnection() ──► DatabaseManager ──► PostgreSQL
                     │                              │
                     │                              ├── db.properties (classpath)
                     │                              └── env DB_URL / DB_USER / DB_PASSWORD
```

Кто читает настройки:

1. `src/main/resources/db.properties` (в JavaFX-модуле — `javafx-client/src/main/resources/db.properties`);
2. переменные окружения — **перекрывают** файл;
3. значения по умолчанию — если нет ни того, ни другого.

---

## 5. Что спросят на защите

**Почему `DatabaseManager` — утилитный класс, а не синглтон?**
Потому что он не хранит состояние соединения: каждый вызов `getConnection()`
возвращает новое `Connection`. Синглтон нужен был бы для одного общего
соединения, но в многопоточном UI это опаснее.

**Почему не пул соединений (HikariCP)?**
Для учебного проекта с одним пользователем достаточно открывать соединение
на операцию. В продакшене пул обязателен — это можно сказать как направление
развития.

**Где пароль?**
Не в Java-коде: в `db.properties` или в переменной окружения `DB_PASSWORD`.
ТЗ требует не хранить пароль в исходниках — выполнено.

**Что будет, если база выключена?**
`isAvailable()` вернёт `false`; `FarmerMarketFxApplication` покажет Alert
и завершится. Стектрейс пользователю не показывается.

**Почему `splitSql` может сломаться?**
Если внутри строкового литерала встретится `;`, наивное деление разобьёт
команду. В наших скриптах таких строк нет. Это известное ограничение
(можно заменить на готовый SQL-раннер, например Flyway).
