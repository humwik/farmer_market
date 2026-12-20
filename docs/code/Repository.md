# `Repository.java` — общий «договор» для всех репозиториев

**Путь:** `src/main/java/ru/mirea/farmermarket/repository/Repository.java`
**Слой:** репозитории (абстракция)
**Роль:** задаёт набор операций CRUD, которые обязан реализовать каждый
репозиторий.

---

## 1. Общая идея

Интерфейс — это **договор**: «любой репозиторий умеет сохранять, обновлять,
искать, удалять и считать». Конкретика (SQL, таблица) — в реализациях:

- `CustomerRepository implements Repository<Customer>`
- `OrderRepository implements Repository<Order>`

Зачем:

1. **Единый набор методов** — не надо помнить, называется метод `save` или
   `insert`.
2. **Полиморфизм** — можно написать `Repository<Order> repo = new OrderRepository();`
   и работать через общий тип.
3. **Тестируемость** — в тестах можно подставить фейковую реализацию.

`<T>` — это **обобщение (generics)**: вместо `T` подставляется конкретный класс.
`Repository<Customer>` читается как «репозиторий покупателей».

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.repository;` | Пакет репозиториев. |
| 2 | пустая | — |
| 3 | `import java.sql.SQLException;` | Методы могут бросать ошибку БД. |
| 4 | `import java.util.List;` | `findAll` возвращает список. |
| 5 | `import java.util.Optional;` | `findById` возвращает «возможно, объект». |
| 6 | пустая | — |
| 7–15 | Javadoc | Поясняет: интерфейс + полиморфизм; две реализации; `T` — тип сущности. |
| 16 | `public interface Repository<T> {` | Объявление обобщённого интерфейса. `T` — параметр типа. |
| 17 | пустая | — |
| 18 | Javadoc | «Создание новой записи (INSERT), возвращает объект с присвоенным id». |
| 19 | `T save(T entity) throws SQLException;` | Принимает объект типа `T`, возвращает сохранённый объект (с новым id). Например, `Order save(Order)`. |
| 20 | пустая | — |
| 21 | Javadoc | «Обновление (UPDATE). @return true, если строка обновлена». |
| 22 | `boolean update(T entity) throws SQLException;` | `true` — UPDATE затронул строку; `false` — записи с таким id нет. |
| 23 | пустая | — |
| 24 | Javadoc | «Поиск по первичному ключу». |
| 25 | `Optional<T> findById(int id) throws SQLException;` | `Optional` заставляет явно обработать случай «не найдено», вместо `null`. |
| 26 | пустая | — |
| 27 | Javadoc | «Все записи таблицы». |
| 28 | `List<T> findAll() throws SQLException;` | Возвращает `List`, а не массив: удобно добавлять/удалять, есть Stream API. |
| 29 | пустая | — |
| 30 | Javadoc | «Удаление по первичному ключу». |
| 31 | `boolean delete(int id) throws SQLException;` | `true` — строка удалена; `false` — не найдена. |
| 32 | пустая | — |
| 33 | Javadoc | «Количество записей (`SELECT COUNT(*)`)». |
| 34 | `long count() throws SQLException;` | `long`, потому что строк может быть больше 2 млрд. |
| 35 | `}` | Конец интерфейса. |

---

## 3. Методы и их смысл

| Метод | SQL-аналог | Что возвращает | Кто использует |
|---|---|---|---|
| `save(T)` | `INSERT ... RETURNING id` | объект с настоящим id | `CustomerService.create`, `OrderService.create` |
| `update(T)` | `UPDATE ... WHERE id = ?` | `true/false` | `CustomerService.update`, `OrderService.update` |
| `findById(int)` | `SELECT ... WHERE id = ?` | `Optional<T>` | сервисы перед изменением/удалением |
| `findAll()` | `SELECT ...` | `List<T>` | главное окно, статистика |
| `delete(int)` | `DELETE ... WHERE id = ?` | `true/false` | сервисы при удалении |
| `count()` | `SELECT COUNT(*)` | `long` | статистика |

### Почему `Optional`, а не `null`

```java
// Плохо: можно забыть проверить null
Customer c = repository.findById(999);
c.getName();          // NullPointerException

// Хорошо: компилятор подсказывает, что объекта может не быть
Customer c = repository.findById(999)
        .orElseThrow(() -> new EntityNotFoundException("Покупатель", 999));
```

### Почему `throws SQLException`

Репозиторий не решает, что показать пользователю. Он честно сообщает:
«БД ответила ошибкой». Сервис переводит это в `BusinessException` с понятным
текстом, контроллер показывает Alert.

---

## 4. Связи

```text
                Repository<T>  (этот интерфейс)
                   ▲         ▲
                   │         │ implements
     CustomerRepository     OrderRepository
            ▲                     ▲
            │                     │
     CustomerService         OrderService
            ▲                     ▲
            │                     │
  CustomerDialogController   OrderDialogController
  MainWindowController       MainWindowController
```

`Repository<T>` **не знает** ни про PostgreSQL, ни про JavaFX. Это чистая
абстракция. Все детали — в наследниках.

---

## 5. Что спросят на защите

**Что такое generics `T`?**
Параметр типа. `Repository<Order>` — репозиторий заказов, `Repository<Customer>` —
покупателей. Один интерфейс, разные типы, проверка на этапе компиляции.

**Зачем интерфейс, если есть только две реализации?**
Ради полиморфизма и единого контракта. В тестах можно подменить реализацию,
не меняя сервис. Это принцип «программируй на уровне интерфейса».

**Почему методы бросают `SQLException`, а не `RuntimeException`?**
`SQLException` — проверяемое исключение: заставляет явно обработать ошибку БД.
Сервис оборачивает его в `BusinessException`, чтобы UI не зависел от JDBC.

**Чем `save` отличается от `update`?**
`save` — INSERT для нового объекта (id = -1), `update` — UPDATE существующего
(по id). В `save` id приходит из базы, в `update` — уже есть.
