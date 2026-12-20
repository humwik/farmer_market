# `Customer.java` — сущность «Покупатель»

**Путь:** `src/main/java/ru/mirea/farmermarket/model/Customer.java`
**Слой:** модель (данные)
**Роль:** хранит одну строку таблицы `customers` в виде Java-объекта.

---

## 1. Общая идея

В базе есть таблица:

```sql
customers(id, name, phone, email)
```

В Java ей соответствует класс `Customer`. Одна строка БД → один объект `Customer`.
Никакого SQL внутри модели нет: она не знает, откуда её взяли и куда положат.
Это «коробка с данными» + удобные методы доступа.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.model;` | Пакет моделей предметной области. |
| 2 | пустая | — |
| 3 | `import java.util.Objects;` | Нужен для `Objects.hash(id)` в `hashCode()`. |
| 4 | пустая | — |
| 5–7 | Javadoc | Поясняет, что класс соответствует таблице `customers`. |
| 8 | `public class Customer {` | Обычный класс, не `final`: при желании можно наследовать (в проекте не наследуется). |
| 9 | пустая | — |
| 10 | `private int id;` | Первичный ключ. `0` или `-1` — «ещё не сохранён в БД». |
| 11 | `private String name;` | ФИО покупателя. В БД колонка `name`, `NOT NULL`. |
| 12 | `private String phone;` | Телефон. В БД `phone`, `NOT NULL UNIQUE`. |
| 13 | `private String email;` | Email. В БД `email`, `NOT NULL UNIQUE`. |
| 14 | пустая | — |
| 15 | Javadoc | «Конструктор для чтения из базы данных». |
| 16–21 | `public Customer(int id, String name, String phone, String email) { this.id = id; ... }` | Принимает все четыре поля. Используется в `CustomerRepository.map(rs)`, когда id уже известен. `this.id` — поле объекта, `id` — параметр; `this` различает их. |
| 22 | пустая | — |
| 23 | Javadoc | «Для вставки новой записи (id присвоит PostgreSQL)». |
| 24–26 | `public Customer(String name, String phone, String email) { this(-1, name, phone, email); }` | Цепочка конструкторов: вызывает первый с `id = -1`. Такой объект ещё не в базе. После `INSERT ... RETURNING id` репозиторий выставит настоящий id. |
| 27 | пустая | — |
| 28–30 | `public int getId() { return id; }` | Геттер: отдаёт id. Нужен таблице (`colOrderId`), `equals`, `hashCode`. |
| 31 | пустая | — |
| 32–34 | `public void setId(int id) { this.id = id; }` | Сеттер: репозиторий вызывает после `INSERT`, чтобы объект получил настоящий id. |
| 35 | пустая | — |
| 36–38 | `getName()` | Отдаёт ФИО. Используется в ComboBox (`name — phone`), в таблице заказов, в поиске. |
| 39 | пустая | — |
| 40–42 | `setName(String name)` | Меняет ФИО (редактирование покупателя). |
| 43 | пустая | — |
| 44–46 | `getPhone()` | Отдаёт телефон. Показывается в списке выбора и в колонке «Телефон» (домашнее задание). |
| 47 | пустая | — |
| 48–50 | `setPhone(String phone)` | Меняет телефон. |
| 51 | пустая | — |
| 52–54 | `getEmail()` | Отдаёт email. |
| 55 | пустая | — |
| 56–58 | `setEmail(String email)` | Меняет email. |
| 59 | пустая | — |
| 60 | `@Override` | Аннотация: переопределяем метод из `Object`. |
| 61 | `public boolean equals(Object o) {` | Сравнение объектов. |
| 62–64 | `if (this == o) { return true; }` | Если это тот же самый объект в памяти — сразу `true` (быстрая проверка). |
| 65–67 | `if (!(o instanceof Customer)) { return false; }` | Если `o` не `Customer` (или `null`) — разные. |
| 68 | `Customer customer = (Customer) o;` | Приводим тип: теперь можно читать поля. |
| 69 | `return id == customer.id;` | **Сравниваем только id.** Два объекта с id=5 — одна и та же запись БД, даже если имена разные. |
| 70 | `}` | Конец `equals`. |
| 71 | пустая | — |
| 72 | `@Override` | Переопределяем `hashCode`. |
| 73–75 | `public int hashCode() { return Objects.hash(id); }` | Хеш только по id. Правило: если `equals` true, то и `hashCode` равны. Нужно для `HashMap`/`HashSet`. |
| 76 | пустая | — |
| 77 | `@Override` | Переопределяем `toString`. |
| 78–81 | `return String.format("Customer{id=%d, name='%s', phone='%s', email='%s'}", ...);` | Удобная строка для отладки/консоли. `%d` — число, `%s` — строка. |
| 82 | `}` | Конец класса. |

---

## 3. Переменные и объекты

### Поля объекта

| Поле | Тип | Что означает | Колонка БД |
|---|---|---|---|
| `id` | `int` | Уникальный номер | `customers.id` |
| `name` | `String` | ФИО | `customers.name` |
| `phone` | `String` | Телефон | `customers.phone` |
| `email` | `String` | Email | `customers.email` |

### Примеры объектов

Новый покупатель (ещё без id):

```java
Customer c = new Customer("Орлов Илья Дмитриевич",
                          "+7-900-123-45-67",
                          "orlov@mail.ru");
// c.id == -1
```

Прочитанный из БД:

```java
new Customer(1, "Иванов Пётр Сергеевич",
             "+7-916-111-22-33", "ivanov@mail.ru")
```

### Что происходит при `equals`

```java
Customer a = new Customer(5, "Попов Артём", "+7-900", "a@b.ru");
Customer b = new Customer(5, "Другое имя",  "+7-999", "c@d.ru");

a.equals(b);   // true  — id одинаковый
a.hashCode();  // одинаковый с b
```

---

## 4. Связи

```text
customers (таблица PostgreSQL)
        │  SELECT id, name, phone, email
        ▼
CustomerRepository.map(ResultSet)
        │  new Customer(id, name, phone, email)
        ▼
Customer (этот класс)
        ├── CustomerService (create/update/delete)
        ├── OrderService.customerExists(id) — проверка правила №2
        ├── MainWindowController.customersById (id → объект)
        ├── ComboBox покупателей в OrderDialogController
        └── Таблица покупателей (customersData)
```

Кто создаёт `Customer`:

| Место | Конструктор | Зачем |
|---|---|---|
| `CustomerRepository.map` | с id | чтение из БД |
| `CustomerService.create` | без id | вставка новой записи |
| `CustomerDialogController` | без id | временный объект для проверки |

---

## 5. Что спросят на защите

**Почему id = -1, а не 0?**
Оба варианта — «заглушка». `-1` явно показывает «ещё нет в базе» и не
пересекается с настоящими id (они начинаются с 1).

**Почему `equals` только по id?**
Потому что id — первичный ключ. Два объекта с одинаковым id описывают одну
и ту же строку таблицы. Сравнивать все поля опасно: телефон могли исправить,
а запись осталась той же.

**Класс изменяемый — это плохо?**
Для учебного проекта удобно: сеттеры нужны при редактировании. В больших
системах модели часто делают неизменяемыми (`record`), но тогда каждое
изменение — новый объект.

**Где валидация полей?**
В модели её нет специально: модель — «коробка». Проверки — в
`CustomerDialogController` (формат) и `CustomerService` (обязательность, UNIQUE).
