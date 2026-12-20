# `CustomerRepository.java` — SQL для таблицы `customers`

**Путь:** `src/main/java/ru/mirea/farmermarket/repository/CustomerRepository.java`
**Слой:** репозиторий
**Роль:** выполняет INSERT/SELECT/UPDATE/DELETE для покупателей и превращает
строки `ResultSet` в объекты `Customer`.

---

## 1. Общая идея

Репозиторий — «переводчик» между Java-объектами и таблицей БД:

```text
CustomerService → CustomerRepository → SQL → PostgreSQL
                                         ← ResultSet
```

Все SQL-запросы вынесены в константы вверху класса. В методах — только
подстановка параметров через `PreparedStatement`. Это защищает от
SQL-инъекций и делает код читаемым.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.repository;` | Пакет репозиториев. |
| 2 | пустая | — |
| 3 | `import ...model.Customer;` | Репозиторий возвращает объекты `Customer`. |
| 4 | `import ...util.DatabaseManager;` | Берёт соединение только отсюда. |
| 5 | пустая | — |
| 6–10 | `Connection`, `PreparedStatement`, `ResultSet`, `SQLException`, `Statement` | Классы JDBC. `Statement` нужен для флага `RETURN_GENERATED_KEYS`. |
| 11–13 | `ArrayList`, `List`, `Optional` | Коллекции и «возможно, объект». |
| 14 | пустая | — |
| 15–18 | Javadoc | «Весь SQL здесь, а не в Main; все запросы параметризованы». |
| 19 | `public class CustomerRepository implements Repository<Customer> {` | Класс обещает выполнить контракт `Repository` для типа `Customer`. |
| 20 | пустая | — |
| 21–22 | `SQL_INSERT = "INSERT INTO customers (name, phone, email) VALUES (?, ?, ?)"` | Три `?` — имя, телефон, email. `id` не указываем: его выдаст `SERIAL`. |
| 23–24 | `SQL_UPDATE = "UPDATE customers SET name = ?, phone = ?, email = ? WHERE id = ?"` | Порядок параметров: 1 имя, 2 телефон, 3 email, 4 id. |
| 25–26 | `SQL_SELECT_BY_ID = "SELECT id, name, phone, email FROM customers WHERE id = ?"` | Один покупатель по ключу. |
| 27–28 | `SQL_SELECT_ALL = "SELECT ... ORDER BY id"` | Все покупатели, стабильный порядок по id. |
| 29–30 | `SQL_DELETE = "DELETE FROM customers WHERE id = ?"` | Удаление по ключу. |
| 31–32 | `SQL_COUNT = "SELECT COUNT(*) FROM customers"` | Число покупателей для статистики. |
| 33–34 | `SQL_SELECT_BY_NAME = "SELECT ... WHERE LOWER(name) LIKE LOWER(?) ORDER BY id"` | Поиск по части имени без учёта регистра. `LOWER` приводит обе стороны к нижнему регистру. |
| 35 | пустая | — |
| 36 | `@Override` | Метод из интерфейса `Repository`. |
| 37 | `public Customer save(Customer customer) throws SQLException {` | Сохраняет нового покупателя, возвращает его же с присвоенным id. |
| 38 | комментарий | Поясняет `try-with-resources`. |
| 39–41 | `try (Connection connection = DatabaseManager.getConnection(); PreparedStatement statement = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {` | Открывает соединение и готовит INSERT. Флаг просит PostgreSQL вернуть сгенерированный ключ. |
| 42 | пустая | — |
| 43 | `statement.setString(1, customer.getName());` | Первый `?` ← имя. |
| 44 | `statement.setString(2, customer.getPhone());` | Второй `?` ← телефон. |
| 45 | `statement.setString(3, customer.getEmail());` | Третий `?` ← email. |
| 46 | `statement.executeUpdate();` | Выполняет INSERT. Возвращает число вставленных строк (нам не нужно). |
| 47 | пустая | — |
| 48 | `try (ResultSet keys = statement.getGeneratedKeys()) {` | Получает таблицу с ключами, которые сгенерировала БД. |
| 49–51 | `if (keys.next()) { customer.setId(keys.getInt(1)); }` | Если ключ есть — записывает его в объект. Теперь `customer.getId()` не `-1`, а, например, `7`. |
| 52 | `}` | Конец `try` с ключами. |
| 53 | `return customer;` | Возвращает объект с настоящим id. |
| 54 | `}` | Конец `try` соединения — всё закрывается автоматически. |
| 55 | `}` | Конец `save`. |
| 56 | пустая | — |
| 57 | `@Override` | Метод интерфейса. |
| 58 | `public boolean update(Customer customer) throws SQLException {` | Обновляет запись. |
| 59–60 | `try (Connection ...; PreparedStatement statement = ...SQL_UPDATE) {` | Соединение + подготовленный UPDATE. |
| 61 | пустая | — |
| 62 | `statement.setString(1, customer.getName());` | Новое имя. |
| 63 | `statement.setString(2, customer.getPhone());` | Новый телефон. |
| 64 | `statement.setString(3, customer.getEmail());` | Новый email. |
| 65 | `statement.setInt(4, customer.getId());` | id — условие `WHERE`. |
| 66 | `return statement.executeUpdate() > 0;` | `true`, если UPDATE затронул хотя бы одну строку; `false`, если такого id нет. |
| 67 | `}` | Конец `try`. |
| 68 | `}` | Конец `update`. |
| 69 | пустая | — |
| 70 | `@Override` | — |
| 71 | `public Optional<Customer> findById(int id) throws SQLException {` | Ищет одного покупателя. |
| 72–73 | `try (Connection ...; PreparedStatement ...SQL_SELECT_BY_ID) {` | Соединение + SELECT. |
| 74 | пустая | — |
| 75 | `statement.setInt(1, id);` | Подставляет id в `?`. |
| 76 | `try (ResultSet rs = statement.executeQuery()) {` | Выполняет SELECT. |
| 77 | `return rs.next() ? Optional.of(map(rs)) : Optional.empty();` | Есть строка → `Optional` с объектом; нет → пустой `Optional`. |
| 78 | `}` | Конец `ResultSet`. |
| 79 | `}` | Конец `try`. |
| 80 | `}` | Конец `findById`. |
| 81 | пустая | — |
| 82 | `@Override` | — |
| 83 | `public List<Customer> findAll() throws SQLException {` | Все покупатели. |
| 84 | `List<Customer> result = new ArrayList<>();` | Пустой список, `size = 0`. |
| 85–87 | `try (Connection ...; PreparedStatement ...; ResultSet rs = statement.executeQuery()) {` | Три ресурса сразу: соединение, запрос, результат. |
| 88 | пустая | — |
| 89–91 | `while (rs.next()) { result.add(map(rs)); }` | Пока есть строки — превращаем каждую в `Customer` и добавляем. После 6 строк `size = 6`. |
| 92 | `}` | Конец `try`. |
| 93 | `return result;` | Отдаёт список. |
| 94 | `}` | Конец `findAll`. |
| 95 | пустая | — |
| 96 | `@Override` | — |
| 97 | `public boolean delete(int id) throws SQLException {` | Удаляет по id. |
| 98–99 | `try (Connection ...; PreparedStatement ...SQL_DELETE) {` | Соединение + DELETE. |
| 100 | пустая | — |
| 101 | `statement.setInt(1, id);` | id в `?`. |
| 102 | `return statement.executeUpdate() > 0;` | `true`, если строка действительно удалена. |
| 103 | `}` | Конец `try`. |
| 104 | `}` | Конец `delete`. |
| 105 | пустая | — |
| 106 | `@Override` | — |
| 107 | `public long count() throws SQLException {` | Число покупателей. |
| 108–110 | `try (Connection ...; PreparedStatement ...; ResultSet rs = ...) {` | Соединение + COUNT + результат. |
| 111 | пустая | — |
| 112 | `return rs.next() ? rs.getLong(1) : 0L;` | `COUNT(*)` всегда возвращает одну строку; `getLong(1)` — число. `0L` — страховка. |
| 113 | `}` | Конец `try`. |
| 114 | `}` | Конец `count`. |
| 115 | пустая | — |
| 116 | Javadoc | Поясняет: маска `%` — параметр, не конкатенация. |
| 117 | `public List<Customer> findByNamePart(String namePart) throws SQLException {` | Поиск по части имени. Не входит в интерфейс — дополнительный метод для КР1/КР2. |
| 118 | `List<Customer> result = new ArrayList<>();` | Пустой результат. |
| 119–120 | `try (Connection ...; PreparedStatement ...SQL_SELECT_BY_NAME) {` | Соединение + SELECT с `LIKE`. |
| 121 | пустая | — |
| 122 | `statement.setString(1, "%" + namePart + "%");` | Маска `%Иванов%`: ищем вхождение в любом месте. Само значение остаётся параметром. |
| 123 | `try (ResultSet rs = statement.executeQuery()) {` | Выполняем. |
| 124–126 | `while (rs.next()) { result.add(map(rs)); }` | Каждую строку → объект. |
| 127 | `}` | Конец `ResultSet`. |
| 128 | `}` | Конец `try`. |
| 129 | `return result;` | Список найденных. |
| 130 | `}` | Конец `findByNamePart`. |
| 131 | пустая | — |
| 132 | Javadoc | «Преобразование строки результата в объект модели». |
| 133 | `private Customer map(ResultSet rs) throws SQLException {` | Приватный помощник. |
| 134–138 | `return new Customer(rs.getInt("id"), rs.getString("name"), rs.getString("phone"), rs.getString("email"));` | Читает колонки **по имени** (надёжнее, чем по номеру) и создаёт объект. |
| 139 | `}` | Конец `map`. |
| 140 | `}` | Конец класса. |

---

## 3. Переменные и объекты

| Имя | Тип | Что означает | Откуда / куда |
|---|---|---|---|
| `SQL_INSERT` | `String` (static final) | Шаблон INSERT | Константа класса |
| `SQL_UPDATE` | `String` | Шаблон UPDATE | Константа |
| `SQL_SELECT_BY_ID` | `String` | SELECT одного | Константа |
| `SQL_SELECT_ALL` | `String` | SELECT всех | Константа |
| `SQL_DELETE` | `String` | DELETE | Константа |
| `SQL_COUNT` | `String` | COUNT(*) | Константа |
| `SQL_SELECT_BY_NAME` | `String` | Поиск по имени | Константа |
| `customer` | `Customer` | Объект для сохранения/обновления | Параметр метода |
| `connection` | `Connection` | Соединение с БД | `DatabaseManager.getConnection()` |
| `statement` | `PreparedStatement` | Запрос с `?` | Создаётся из `connection` |
| `keys` | `ResultSet` | Сгенерированные id | `getGeneratedKeys()` |
| `rs` | `ResultSet` | Результат SELECT | `executeQuery()` |
| `result` | `List<Customer>` | Накопитель строк | Возвращается сервису |
| `id` | `int` | Первичный ключ | Параметр метода |

### Пример `save`

```java
Customer c = new Customer("Орлов Илья", "+7-900-123-45-67", "orlov@mail.ru");
Customer saved = repository.save(c);
// c.getId() == -1 до вызова
// saved.getId() == 7 после INSERT ... RETURNING id
```

SQL, который уходит в базу:

```sql
INSERT INTO customers (name, phone, email) VALUES (?, ?, ?)
-- параметры: 'Орлов Илья', '+7-900-123-45-67', 'orlov@mail.ru'
```

### Пример `findByNamePart("иван")`

```sql
SELECT id, name, phone, email
FROM customers
WHERE LOWER(name) LIKE LOWER(?)
ORDER BY id
-- параметр: '%иван%'
```

Найдёт `Иванов Пётр Сергеевич`.

---

## 4. Связи

```text
CustomerService
   ├── create()  → save()
   ├── getById() → findById()
   ├── getAll()  → findAll()
   ├── update()  → update()
   ├── delete()  → delete()
   └── count()   → count()

OrderService.searchByCustomerName()
   └── findByNamePart()

CustomerRepository
   ├── DatabaseManager.getConnection()
   └── map() → new Customer(...)
```

Таблица `customers` связана с `orders` внешним ключом:

```text
customers.id ◄── orders.customer_id   (ON DELETE RESTRICT)
```

---

## 5. Что спросят на защите

**Почему SQL в константах, а не в методах?**
Так видно все запросы в одном месте, их проще проверять и менять. И нет
дублирования.

**Почему `PreparedStatement`, а не `Statement`?**
`PreparedStatement` подставляет значения через `?`, а не склеивает строку.
Поэтому кавычка в имени покупателя не сломает SQL и не позволит внедрить
чужой запрос.

**Зачем `RETURN_GENERATED_KEYS`?**
После INSERT нужно узнать id, который выдал `SERIAL`. Без флага объект
остался бы с `id = -1`.

**Что вернёт `update` для несуществующего id?**
`false` — `executeUpdate()` вернёт 0 строк. Сервис превратит это в
`EntityNotFoundException`.

**Почему `map` читает колонки по имени?**
`rs.getString("email")` не сломается, если в SELECT поменять порядок колонок.
По номеру (`getString(4)`) была бы скрытая ошибка.
