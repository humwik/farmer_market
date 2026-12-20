# `OrderRepository.java` — весь SQL по заказам

**Путь:** `src/main/java/ru/mirea/farmermarket/repository/OrderRepository.java`
**Слой:** репозиторий
**Роль:** CRUD заказов, поиск, фильтры, статистика и преобразование строк
`ResultSet` в объекты `Order`.

---

## 1. Общая идея

Это самый большой класс слоя данных. Здесь собраны **все** SQL-запросы,
связанные с заказами:

- базовый CRUD (`save`, `update`, `findById`, `findAll`, `delete`, `count`);
- поиск по покупателю, дате, диапазону id;
- фильтры по статусу, доставке, сумме;
- комбинированный запрос `findByCriteria` для JavaFX (поиск + 2 фильтра);
- статистика (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`, `JOIN + GROUP BY`).

Сервис `OrderService` вызывает эти методы и не знает, как именно устроен SQL.
Контроллер не вызывает репозиторий напрямую.

---

## 2. Константы SQL (строки 29–74)

| Строки | Константа | SQL и смысл |
|---|---|---|
| 29–30 | `COLUMNS` | Список колонок: `id, customer_id, order_date, status, total_price, delivery_type, comment`. Используется в SELECT, чтобы не дублировать. |
| 32–34 | `SQL_INSERT` | `INSERT INTO orders (...) VALUES (?, ?, ?, ?, ?, ?)` — 6 параметров. |
| 35–37 | `SQL_UPDATE` | `UPDATE orders SET ... WHERE id = ?` — 7 параметров (6 полей + id). |
| 38–39 | `SQL_SELECT_BY_ID` | `SELECT ... FROM orders WHERE id = ?`. |
| 40–41 | `SQL_SELECT_ALL` | `SELECT ... FROM orders ORDER BY id`. |
| 42–43 | `SQL_DELETE` | `DELETE FROM orders WHERE id = ?`. |
| 44–45 | `SQL_COUNT` | `SELECT COUNT(*) FROM orders`. |
| 48–49 | `SQL_FIND_BY_CUSTOMER` | Заказы конкретного покупателя, сортировка по дате. |
| 50–51 | `SQL_FIND_BY_DATE` | Заказы на конкретную дату. |
| 52–53 | `SQL_FIND_BY_ID_RANGE` | Заказы с id в диапазоне `BETWEEN ? AND ?`. |
| 56–57 | `SQL_FILTER_BY_STATUS` | Фильтр по статусу. |
| 58–59 | `SQL_FILTER_BY_DELIVERY` | Фильтр по типу доставки. |
| 60–61 | `SQL_FILTER_BY_PRICE` | Фильтр по диапазону суммы. |
| 64–65 | `SQL_COUNT_BY_STATUS` | `COUNT(*)` для одного статуса. |
| 66–68 | `SQL_SUM_PRICE` | Четыре агрегата сразу: `SUM`, `AVG`, `MIN`, `MAX`. `COALESCE(..., 0)` защищает от `NULL` на пустой таблице. |
| 71–74 | `SQL_SUM_BY_CUSTOMER` | `LEFT JOIN` покупателей с заказами + `GROUP BY`; считает число заказов и сумму по каждому покупателю. |

---

## 3. Построчный разбор методов

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ...repository;` | Пакет репозиториев. |
| 2 | пустая | — |
| 3–6 | импорты моделей и `DatabaseManager` | `DeliveryType`, `Order`, `OrderStatus`, подключение. |
| 8–20 | импорты Java | `BigDecimal`, JDBC (`Connection`, `Date`, `PreparedStatement`, `ResultSet`, `SQLException`, `Statement`), `LocalDate`, коллекции. |
| 22–26 | Javadoc | «Репозиторий заказов; все SQL здесь: поиск, фильтрация, сортировка, статистика». |
| 27 | `public class OrderRepository implements Repository<Order> {` | Реализация общего интерфейса для типа `Order`. |
| 28 | пустая | — |
| 29–74 | константы | Разобраны в таблице выше. |
| 75 | пустая | — |
| 76 | `@Override` | Метод интерфейса. |
| 77 | `public Order save(Order order) throws SQLException {` | Сохраняет новый заказ. |
| 78–80 | `try (Connection ...; PreparedStatement ... = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {` | Соединение + INSERT с запросом сгенерированного id. |
| 81 | пустая | — |
| 82 | `setOrderParams(statement, order, false);` | Заполняет 6 параметров; `false` — id в SQL не нужен (его выдаст база). |
| 83 | `statement.executeUpdate();` | Выполняет INSERT. |
| 84 | пустая | — |
| 85–89 | `try (ResultSet keys = statement.getGeneratedKeys()) { if (keys.next()) { order.setId(keys.getInt(1)); } }` | Записывает новый id в объект. Например, `order.getId()` стал `13`. |
| 90 | `return order;` | Возвращает объект с id. |
| 91–92 | `}` | Конец `try` и метода. |
| 93 | пустая | — |
| 94 | `@Override` | — |
| 95 | `public boolean update(Order order) throws SQLException {` | Обновляет существующий заказ. |
| 96–97 | `try (Connection ...; PreparedStatement ...SQL_UPDATE) {` | Соединение + UPDATE. |
| 98 | пустая | — |
| 99 | `setOrderParams(statement, order, true);` | 6 полей + id (7-й параметр). |
| 100 | `return statement.executeUpdate() > 0;` | `true`, если строка обновлена; `false`, если id не найден. |
| 101–102 | `}` | Конец. |
| 103 | пустая | — |
| 104 | `@Override` | — |
| 105 | `public Optional<Order> findById(int id) throws SQLException {` | Один заказ по id. |
| 106–107 | `try (Connection ...; PreparedStatement ...SQL_SELECT_BY_ID) {` | Соединение + SELECT. |
| 108 | пустая | — |
| 109 | `statement.setInt(1, id);` | id в `?`. |
| 110–112 | `try (ResultSet rs = statement.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }` | Есть строка → объект; нет → пустой `Optional`. |
| 113–114 | `}` | Конец. |
| 115 | пустая | — |
| 116 | `@Override` | — |
| 117–119 | `public List<Order> findAll() throws SQLException { return query(SQL_SELECT_ALL, stmt -> { }); }` | Вызывает общий `query` с «пустой» лямбдой: параметров нет. |
| 120 | `}` | Конец. |
| 121 | пустая | — |
| 122 | `@Override` | — |
| 123 | `public boolean delete(int id) throws SQLException {` | Удаление. |
| 124–125 | `try (Connection ...; PreparedStatement ...SQL_DELETE) {` | — |
| 126 | пустая | — |
| 127 | `statement.setInt(1, id);` | id в `?`. |
| 128 | `return statement.executeUpdate() > 0;` | `true`, если удалено. |
| 129–130 | `}` | Конец. |
| 131 | пустая | — |
| 132 | `@Override` | — |
| 133 | `public long count() throws SQLException {` | Число заказов. |
| 134–136 | `try (Connection ...; PreparedStatement ...; ResultSet rs = ...) {` | — |
| 137 | пустая | — |
| 138 | `return rs.next() ? rs.getLong(1) : 0L;` | `COUNT(*)` → `long`. |
| 139–140 | `}` | Конец. |
| 141 | пустая | — |
| 142–144 | комментарий-разделитель | «ПОИСК». |
| 145 | пустая | — |
| 146 | Javadoc | «Поиск по идентификатору покупателя». |
| 147 | `public List<Order> findByCustomerId(int customerId) throws SQLException {` | — |
| 148 | `return query(SQL_FIND_BY_CUSTOMER, stmt -> stmt.setInt(1, customerId));` | Лямбда подставляет id; `query` выполняет SELECT и мапит строки. |
| 149 | `}` | Конец. |
| 150 | пустая | — |
| 151 | Javadoc | «Поиск по дате». |
| 152 | `public List<Order> findByDate(LocalDate date) throws SQLException {` | — |
| 153 | `return query(SQL_FIND_BY_DATE, stmt -> stmt.setDate(1, Date.valueOf(date)));` | `LocalDate` → `java.sql.Date` (JDBC не понимает `LocalDate` напрямую). |
| 154 | `}` | Конец. |
| 155 | пустая | — |
| 156 | Javadoc | «Поиск по диапазону номеров». |
| 157 | `public List<Order> findByIdRange(int from, int to) throws SQLException {` | — |
| 158–161 | `return query(..., stmt -> { stmt.setInt(1, from); stmt.setInt(2, to); });` | Две лямбды-параметра: границы. |
| 162 | `}` | Конец. |
| 163 | пустая | — |
| 164–166 | комментарий | «ФИЛЬТРАЦИЯ». |
| 167 | пустая | — |
| 168–170 | `filterByStatus(OrderStatus status)` | `query(SQL_FILTER_BY_STATUS, stmt -> stmt.setString(1, status.name()))`. В SQL уходит `"CONFIRMED"`. |
| 171 | пустая | — |
| 172–174 | `filterByDeliveryType(DeliveryType type)` | То же с `type.name()` → `"COURIER"`. |
| 175 | пустая | — |
| 176–181 | `filterByPriceRange(BigDecimal from, BigDecimal to)` | Два `setBigDecimal`; SQL `BETWEEN ? AND ?`. |
| 182 | пустая | — |
| 183–185 | комментарий | «КР2: комбинированный запрос». |
| 186 | пустая | — |
| 187–197 | Javadoc `findByCriteria` | Важное: условия добавляются **кодом**, значения — только через `?`. Текст поиска: номер / дата / имя. |
| 198–199 | `public List<Order> findByCriteria(String searchText, OrderStatus status, DeliveryType deliveryType) throws SQLException {` | Главный метод поиска для GUI. |
| 200 | `String text = searchText == null ? "" : searchText.trim();` | `null` → пустая строка; иначе обрезаем пробелы. |
| 201 | `LocalDate date = text.isEmpty() ? null : tryParseDate(text);` | Пусто → даты нет. Иначе пытаемся разобрать `ГГГГ-ММ-ДД`; если не дата — `null`. |
| 202 | `boolean searchByNumber = text.matches("\\d+");` | Только цифры? `"2"` → `true`; `"Иванов"` и `"2026-09-01"` → `false`; `""` → `false`. |
| 203 | `boolean searchByName = !text.isEmpty() && !searchByNumber && date == null;` | Не пусто, не число, не дата → ищем по имени. |
| 204 | пустая | — |
| 205–207 | `StringBuilder sql = new StringBuilder("SELECT o.id, o.customer_id, ... FROM orders o");` | Начало SQL. Алиас `o` — чтобы не путать с `customers c`. |
| 208–210 | `if (searchByName) { sql.append(" JOIN customers c ON c.id = o.customer_id"); }` | JOIN нужен **только** для поиска по имени: без него нет таблицы `c`. |
| 211 | пустая | — |
| 212 | `StringBuilder where = new StringBuilder();` | Сюда собираем условия. |
| 213 | `List<Object> params = new ArrayList<>();` | Список значений для `?` в порядке добавления. |
| 214 | пустая | — |
| 215–218 | `if (status != null) { where.append("o.status = ?"); params.add(status.name()); }` | Первое условие, поэтому без `AND`. |
| 219–223 | `if (deliveryType != null) { appendCondition(where); where.append("o.delivery_type = ?"); params.add(deliveryType.name()); }` | Если условие не первое — `appendCondition` добавит `AND `. |
| 224–236 | `if (!text.isEmpty()) { appendCondition(where); if (searchByNumber) { where.append("o.id = ?"); params.add(Integer.parseInt(text)); } else if (date != null) { where.append("o.order_date = ?"); params.add(Date.valueOf(date)); } else { where.append("c.name ILIKE ?"); params.add("%" + text + "%"); } }` | Три режима поиска. `ILIKE` — регистронезависимый `LIKE` в PostgreSQL. Маска `%...%` — параметр, не часть SQL. |
| 237–239 | `if (where.length() > 0) { sql.append(" WHERE ").append(where); }` | Добавляем `WHERE`, только если есть условия. |
| 240 | `sql.append(" ORDER BY o.id");` | Стабильный порядок до сортировки в Java. |
| 241 | пустая | — |
| 242 | `return queryWithParams(sql.toString(), params);` | Выполняет запрос с динамическим списком параметров. |
| 243 | `}` | Конец `findByCriteria`. |
| 244 | пустая | — |
| 245–249 | `private void appendCondition(StringBuilder where) { if (where.length() > 0) { where.append(" AND "); } }` | Добавляет `AND`, если уже есть хотя бы одно условие. |
| 250 | пустая | — |
| 251 | Javadoc | «Разбор даты ISO; если не дата — null». |
| 252–258 | `try { return LocalDate.parse(text); } catch (RuntimeException e) { return null; }` | `LocalDate.parse` бросает `DateTimeParseException` (наследник `RuntimeException`) при неверном формате. Ловим и возвращаем `null` — значит, будем искать по имени. |
| 259 | пустая | — |
| 260 | Javadoc | «Общий SELECT с произвольным списком параметров». |
| 261 | `private List<Order> queryWithParams(String sql, List<Object> params) throws SQLException {` | — |
| 262 | `return query(sql, stmt -> {` | Передаёт лямбду в общий `query`. |
| 263 | `for (int i = 0; i < params.size(); i++) {` | Идём по параметрам; JDBC-индексы начинаются с 1, поэтому дальше `i + 1`. |
| 264 | `Object p = params.get(i);` | Очередное значение. |
| 265–266 | `if (p instanceof String) { stmt.setString(i + 1, (String) p); }` | Строка: статус, доставка, маска имени. |
| 267–268 | `else if (p instanceof Integer) { stmt.setInt(i + 1, (Integer) p); }` | Число: id заказа. |
| 269–270 | `else if (p instanceof Date) { stmt.setDate(i + 1, (Date) p); }` | Дата: `order_date`. |
| 271–272 | `else if (p instanceof BigDecimal) { stmt.setBigDecimal(i + 1, (BigDecimal) p); }` | Сумма (на будущее; в текущем `findByCriteria` не используется). |
| 273–274 | `}` | Конец цикла. |
| 275 | `});` | Конец лямбды. |
| 276 | `}` | Конец метода. |
| 277 | пустая | — |
| 278–281 | комментарий | «СТАТИСТИКА». |
| 282 | `public long countByStatus(OrderStatus status) throws SQLException {` | Число заказов в статусе. |
| 283–284 | `try (Connection ...; PreparedStatement ...SQL_COUNT_BY_STATUS) {` | — |
| 285 | пустая | — |
| 286 | `statement.setString(1, status.name());` | `"COMPLETED"` и т.п. |
| 287–289 | `try (ResultSet rs = statement.executeQuery()) { return rs.next() ? rs.getLong(1) : 0L; }` | `COUNT(*)` → `long`. |
| 290–291 | `}` | Конец. |
| 292 | пустая | — |
| 293–297 | Javadoc | «Агрегаты: сумма, среднее, минимум, максимум; ключи sum/avg/min/max». |
| 298 | `public Map<String, BigDecimal> priceAggregates() throws SQLException {` | — |
| 299 | `Map<String, BigDecimal> result = new LinkedHashMap<>();` | `LinkedHashMap` сохраняет порядок вставки (sum, avg, min, max) — удобно при отладке. |
| 300–302 | `try (Connection ...; PreparedStatement ...SQL_SUM_PRICE; ResultSet rs = ...) {` | Один запрос — четыре агрегата. |
| 303 | пустая | — |
| 304–309 | `if (rs.next()) { result.put("sum", rs.getBigDecimal(1)); ... }` | Колонки идут в порядке SQL: 1 sum, 2 avg, 3 min, 4 max. |
| 310–311 | `}` | Конец. |
| 312 | `}` | Конец метода. |
| 313 | пустая | — |
| 314 | Javadoc | «Количество и сумма по каждому покупателю (JOIN + GROUP BY)». |
| 315 | `public List<Map<String, Object>> sumGroupedByCustomer() throws SQLException {` | Возвращает «таблицу» строк: каждая строка — map с ключами. |
| 316 | `List<Map<String, Object>> result = new ArrayList<>();` | — |
| 317–319 | `try (Connection ...; PreparedStatement ...SQL_SUM_BY_CUSTOMER; ResultSet rs = ...) {` | — |
| 320 | пустая | — |
| 321 | `while (rs.next()) {` | По строке на покупателя. |
| 322 | `Map<String, Object> row = new LinkedHashMap<>();` | Одна строка результата. |
| 323 | `row.put("id", rs.getInt("id"));` | id покупателя. |
| 324 | `row.put("name", rs.getString("name"));` | ФИО. |
| 325 | `row.put("orders", rs.getInt("orders_count"));` | Число заказов (алиас из SQL). |
| 326 | `row.put("sum", rs.getBigDecimal("sum_price"));` | Сумма (алиас из SQL). |
| 327 | `result.add(row);` | Добавляем строку. |
| 328 | `}` | Конец цикла. |
| 329–330 | `}` | Конец. |
| 331 | `}` | Конец метода. |
| 332 | пустая | — |
| 333–335 | комментарий | «Внутренние помощники». |
| 336 | пустая | — |
| 337 | Javadoc | «Функциональный интерфейс для подстановки параметров». |
| 338–340 | `private interface ParamBinder { void bind(PreparedStatement statement) throws SQLException; }` | Свой функциональный интерфейс: один метод. Позволяет передавать лямбду `stmt -> ...` в `query`. |
| 341 | пустая | — |
| 342 | Javadoc | «Общий SELECT: PreparedStatement + ResultSet в try-with-resources». |
| 343 | `private List<Order> query(String sql, ParamBinder binder) throws SQLException {` | Универсальный исполнитель SELECT. |
| 344 | `List<Order> result = new ArrayList<>();` | — |
| 345–346 | `try (Connection ...; PreparedStatement statement = connection.prepareStatement(sql)) {` | — |
| 347 | пустая | — |
| 348 | `binder.bind(statement);` | Лямбда расставляет параметры. |
| 349–353 | `try (ResultSet rs = statement.executeQuery()) { while (rs.next()) { result.add(map(rs)); } }` | Каждую строку → `Order`. |
| 354–355 | `}` | Конец. |
| 356 | `}` | Конец `query`. |
| 357 | пустая | — |
| 358–359 | `private void setOrderParams(PreparedStatement statement, Order order, boolean withId) throws SQLException {` | Общий помощник для INSERT и UPDATE. |
| 360 | `statement.setInt(1, order.getCustomerId());` | 1 — покупатель. |
| 361 | `statement.setDate(2, Date.valueOf(order.getOrderDate()));` | 2 — дата (`LocalDate` → `java.sql.Date`). |
| 362 | `statement.setString(3, order.getStatus().name());` | 3 — статус строкой. |
| 363 | `statement.setBigDecimal(4, order.getTotalPrice());` | 4 — сумма. |
| 364 | `statement.setString(5, order.getDeliveryType().name());` | 5 — доставка строкой. |
| 365 | `statement.setString(6, order.getComment());` | 6 — комментарий (может быть `null` — JDBC это допускает). |
| 366–368 | `if (withId) { statement.setInt(7, order.getId()); }` | Для UPDATE добавляем 7-й параметр — id в `WHERE`. |
| 369 | `}` | Конец. |
| 370 | пустая | — |
| 371 | Javadoc | «Сопоставление строки ResultSet с объектом Order». |
| 372 | `private Order map(ResultSet rs) throws SQLException {` | — |
| 373–380 | `return new Order(rs.getInt("id"), rs.getInt("customer_id"), rs.getDate("order_date").toLocalDate(), OrderStatus.fromString(rs.getString("status")), rs.getBigDecimal("total_price"), DeliveryType.fromString(rs.getString("delivery_type")), rs.getString("comment"));` | Читает 7 колонок по именам. Строки статуса/доставки превращаются в enum. `java.sql.Date → LocalDate` через `toLocalDate()`. |
| 381 | `}` | Конец `map`. |
| 382 | `}` | Конец класса. |

---

## 4. Переменные и объекты

| Имя | Тип | Что означает | Откуда / куда |
|---|---|---|---|
| `COLUMNS` | `String` | Список колонок для SELECT | Константа |
| `SQL_*` | `String` | Шаблоны запросов | Константы |
| `order` | `Order` | Заказ для сохранения/обновления | Параметр |
| `connection` | `Connection` | Соединение | `DatabaseManager` |
| `statement` | `PreparedStatement` | Запрос с `?` | Из `connection` |
| `keys` | `ResultSet` | Сгенерированный id | `getGeneratedKeys()` |
| `rs` | `ResultSet` | Результат SELECT | `executeQuery()` |
| `text` | `String` | Очищенный поисковый запрос | `findByCriteria` |
| `date` | `LocalDate` | Распознанная дата или `null` | `tryParseDate` |
| `searchByNumber` | `boolean` | Текст — только цифры | `matches("\\d+")` |
| `searchByName` | `boolean` | Текст — имя | Комбинация условий |
| `sql` | `StringBuilder` | Собираемый SQL | `findByCriteria` |
| `where` | `StringBuilder` | Условия `WHERE` | `findByCriteria` |
| `params` | `List<Object>` | Значения для `?` | `findByCriteria` |
| `result` | `List<Order>` | Накопитель строк | Возврат сервису |
| `row` | `Map<String,Object>` | Одна строка статистики | `sumGroupedByCustomer` |
| `binder` | `ParamBinder` | Лямбда подстановки | `query` |
| `withId` | `boolean` | Добавлять ли 7-й параметр | `setOrderParams` |

### Пример `findByCriteria("Иванов", CONFIRMED, null)`

```text
text = "Иванов"
date = null
searchByNumber = false
searchByName = true
→ SQL:
SELECT o.id, ... FROM orders o
JOIN customers c ON c.id = o.customer_id
WHERE o.status = ? AND c.name ILIKE ?
ORDER BY o.id
→ params: ["CONFIRMED", "%Иванов%"]
→ результат: заказ №2
```

### Пример `findByCriteria("2", null, null)`

```text
text = "2"
searchByNumber = true
→ WHERE o.id = ?
→ params: [2]
→ заказ №2
```

### Пример `findByCriteria("2026-09-01", null, null)`

```text
date = 2026-09-01
searchByNumber = false
→ WHERE o.order_date = ?
→ params: [java.sql.Date(2026-09-01)]
→ заказ №1
```

### Пример `priceAggregates()`

```text
SQL: SELECT COALESCE(SUM(...),0), COALESCE(AVG(...),0), ...
result:
  "sum" → 33221.49
  "avg" → 3020.135454...
  "min" → 450.75
  "max" → 9999.99
```

---

## 5. Связи

```text
OrderService
   ├── create()   → save()
   ├── update()   → update()
   ├── getById()  → findById()
   ├── getAll()   → findAll()
   ├── delete()   → delete()
   ├── findOrders() → findByCriteria()
   ├── searchBy... → findByCustomerId / findByDate / findByIdRange
   ├── filterBy... → filterByStatus / filterByDeliveryType / filterByPriceRange
   ├── getStatistics() → count(), countByStatus(), priceAggregates()
   └── sumByCustomer() → sumGroupedByCustomer()

OrderRepository
   ├── DatabaseManager.getConnection()
   ├── setOrderParams() → INSERT/UPDATE
   ├── query() / queryWithParams() → SELECT
   └── map() → new Order(...)
```

---

## 6. Что спросят на защите

**Почему `findByCriteria` безопасен, если SQL собирается динамически?**
Пользовательские значения не попадают в текст SQL: в строку добавляются только
фиксированные фрагменты (`o.status = ?`, `c.name ILIKE ?`), а значения идут
через `PreparedStatement.setXxx`. SQL-инъекция невозможна.

**Зачем `JOIN` только при поиске по имени?**
Без JOIN нет таблицы `customers c`, а для остальных режимов она не нужна.
Лишний JOIN замедлил бы запрос.

**Почему сортировка не в SQL?**
Поле и направление приходят из UI. Безопаснее отсортировать список в Java
через `Comparator`, чем подставлять `ORDER BY` в строку. Плюс сортировка
применяется к уже отфильтрованному результату.

**Что будет, если ввести число больше `int`?**
`Integer.parseInt` бросит `NumberFormatException` — это известное ограничение.
Можно добавить проверку длины или ловить исключение.

**Почему `COALESCE` в статистике?**
На пустой таблице `SUM/AVG/MIN/MAX` вернули бы `NULL`; `COALESCE(..., 0)`
даёт `0`, и UI не падает.

**Почему `map` использует `toLocalDate()`?**
JDBC возвращает `java.sql.Date`; в модели удобнее `java.time.LocalDate`.
