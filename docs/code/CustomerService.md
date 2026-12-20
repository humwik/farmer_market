# `CustomerService.java` — бизнес-правила покупателей

**Путь:** `src/main/java/ru/mirea/farmermarket/service/CustomerService.java`
**Слой:** сервис
**Роль:** проверяет данные перед сохранением и переводит ошибки БД в понятные
сообщения для интерфейса.

---

## 1. Общая идея

Сервис стоит между контроллером и репозиторием:

```text
CustomerDialogController → CustomerService → CustomerRepository → PostgreSQL
```

Контроллер не должен знать про `SQLException` и коды PostgreSQL. Сервис:

1. проверяет обязательные поля;
2. вызывает репозиторий;
3. ловит `SQLException`;
4. бросает `BusinessException` или `EntityNotFoundException` с русским текстом.

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ru.mirea.farmermarket.service;` | Пакет сервисов. |
| 2 | пустая | — |
| 3–4 | `import ...BusinessException; import ...EntityNotFoundException;` | Свои исключения для понятных ошибок. |
| 5 | `import ...Customer;` | Модель покупателя. |
| 6 | `import ...CustomerRepository;` | Репозиторий, с которым работает сервис. |
| 7 | пустая | — |
| 8–9 | `java.sql.SQLException`, `java.util.List` | Ошибка БД и список. |
| 10 | пустая | — |
| 11–13 | Javadoc | «Сервисный слой: валидация и бизнес-правила поверх репозитория». |
| 14 | `public class CustomerService {` | Класс сервиса. |
| 15 | пустая | — |
| 16 | `private final CustomerRepository customerRepository;` | Зависимость. `final` — задаётся в конструкторе и не меняется. |
| 17 | пустая | — |
| 18–20 | `public CustomerService(CustomerRepository customerRepository) { this.customerRepository = customerRepository; }` | Внедрение зависимости через конструктор. В тестах можно передать фейковый репозиторий. |
| 21 | пустая | — |
| 22 | Javadoc | «Создание покупателя. Проверяет обязательность имени, телефона и email». |
| 23 | `public Customer create(String name, String phone, String email) {` | Принимает три строки, возвращает сохранённого покупателя. |
| 24–26 | `if (name == null || name.trim().isEmpty()) { throw new BusinessException("Имя покупателя не может быть пустым."); }` | Защита от `null` и строки из одних пробелов. `trim()` убирает пробелы по краям. |
| 27–29 | `if (phone == null || phone.trim().isEmpty()) { ... }` | Телефон обязателен. |
| 30–32 | `if (email == null || email.trim().isEmpty()) { ... }` | Email обязателен. |
| 33 | `try {` | Начало блока, где возможна ошибка БД. |
| 34–35 | `return customerRepository.save(new Customer(name.trim(), phone.trim(), email.trim()));` | Создаёт объект с очищенными строками и сохраняет. Возвращает объект с id. |
| 36 | `} catch (SQLException e) {` | Ловит любую ошибку JDBC. |
| 37 | `if (isUniqueViolation(e)) {` | Проверяет, что это нарушение UNIQUE. |
| 38–40 | `throw new BusinessException("Покупатель с таким телефоном или email уже существует (ограничение UNIQUE).");` | Понятное сообщение вместо технического `duplicate key value violates unique constraint`. |
| 41 | `throw new BusinessException("Ошибка сохранения покупателя: " + e.getMessage());` | Любая другая ошибка — с контекстом. |
| 42 | `}` | Конец `catch`. |
| 43 | `}` | Конец `create`. |
| 44 | пустая | — |
| 45 | Javadoc | «Получение покупателя по id». |
| 46 | `public Customer getById(int id) {` | Возвращает объект или бросает исключение. |
| 47 | `try {` | — |
| 48–49 | `return customerRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Покупатель", id));` | `Optional`: если пусто — `EntityNotFoundException` с id. |
| 50–52 | `} catch (SQLException e) { throw new BusinessException("Ошибка чтения покупателя: " + e.getMessage()); }` | Ошибка БД → понятное сообщение. |
| 53 | `}` | Конец `getById`. |
| 54 | пустая | — |
| 55 | `public List<Customer> getAll() {` | Список всех покупателей. |
| 56–60 | `try { return customerRepository.findAll(); } catch (SQLException e) { throw new BusinessException(...); }` | Прямая делегация + перевод ошибки. |
| 61 | `}` | Конец `getAll`. |
| 62 | пустая | — |
| 63 | `public List<Customer> searchByName(String part) {` | Поиск по части имени. |
| 64–66 | `if (part == null || part.trim().isEmpty()) { throw new BusinessException("Строка поиска не может быть пустой."); }` | Пустой запрос запрещён: иначе вернулись бы все. |
| 67 | `try {` | — |
| 68 | `return customerRepository.findByNamePart(part.trim());` | Передаёт очищенную строку. |
| 69–71 | `} catch (SQLException e) { throw new BusinessException("Ошибка поиска покупателей: " + e.getMessage()); }` | — |
| 72 | `}` | Конец `searchByName`. |
| 73 | пустая | — |
| 74 | `public void update(Customer customer) {` | Обновление. Ничего не возвращает. |
| 75–77 | `if (customer.getId() <= 0) { throw new EntityNotFoundException("Покупатель", customer.getId()); }` | Нельзя обновить запись без настоящего id. |
| 78–80 | `if (customer.getName() == null || customer.getName().trim().isEmpty()) { throw new BusinessException("Имя покупателя не может быть пустым."); }` | Повторная проверка имени. |
| 81 | `try {` | — |
| 82–84 | `if (!customerRepository.update(customer)) { throw new EntityNotFoundException("Покупатель", customer.getId()); }` | Если UPDATE не затронул строку — записи нет. |
| 85 | `} catch (SQLException e) {` | — |
| 86–88 | `if (isUniqueViolation(e)) { throw new BusinessException("Телефон или email уже используются другим покупателем (UNIQUE)."); }` | При редактировании тоже может сработать UNIQUE. |
| 89–90 | `throw new BusinessException("Ошибка обновления покупателя: " + e.getMessage());` | — |
| 91 | `}` | Конец `catch`. |
| 92 | `}` | Конец `update`. |
| 93 | пустая | — |
| 94–97 | Javadoc | Дополнительное правило: нельзя удалить покупателя с заказами. |
| 98 | `public void delete(int id) {` | Удаление. |
| 99 | `try {` | — |
| 100 | `getById(id);` | Сначала проверяем, что покупатель существует. Если нет — `EntityNotFoundException`. |
| 101–103 | `if (!customerRepository.delete(id)) { throw new EntityNotFoundException("Покупатель", id); }` | Если DELETE не затронул строку — записи уже нет. |
| 104 | `} catch (SQLException e) {` | — |
| 105 | `if (e.getSQLState().startsWith("23")) {` | Класс `23xxx` — нарушение ограничений целостности (в т.ч. FOREIGN KEY). |
| 106–107 | `throw new BusinessException("Нельзя удалить покупателя: к нему привязаны заказы (FOREIGN KEY RESTRICT).");` | Понятное объяснение вместо технического текста PostgreSQL. |
| 108–109 | `throw new BusinessException("Ошибка удаления покупателя: " + e.getMessage());` | Другие ошибки. |
| 110 | `}` | Конец `catch`. |
| 111 | `}` | Конец `delete`. |
| 112 | пустая | — |
| 113 | `public long count() {` | Число покупателей. |
| 114–118 | `try { return customerRepository.count(); } catch (SQLException e) { throw new BusinessException("Ошибка подсчёта покупателей: " + e.getMessage()); }` | — |
| 119 | `}` | Конец `count`. |
| 120 | пустая | — |
| 121 | Javadoc | «Код состояния SQL 23505 в PostgreSQL». |
| 122 | `private boolean isUniqueViolation(SQLException e) {` | Помощник распознавания UNIQUE. |
| 123 | `return "23505".equals(e.getSQLState()) || "23505".equals(e.getErrorCode() + "");` | `getSQLState()` для PostgreSQL — `"23505"`. Вторая проверка страховочная (у PostgreSQL `getErrorCode()` обычно `0`, поэтому она почти всегда `false`). |
| 124 | `}` | Конец помощника. |
| 125 | `}` | Конец класса. |

---

## 3. Переменные и объекты

| Имя | Тип | Что означает | Откуда / куда |
|---|---|---|---|
| `customerRepository` | `CustomerRepository` | Доступ к таблице `customers` | Конструктор |
| `name` | `String` | ФИО | Параметр `create` |
| `phone` | `String` | Телефон | Параметр `create` |
| `email` | `String` | Email | Параметр `create` |
| `customer` | `Customer` | Объект для сохранения/обновления | Параметр `update` |
| `id` | `int` | Первичный ключ | Параметры `getById/delete` |
| `part` | `String` | Часть имени для поиска | Параметр `searchByName` |
| `e` | `SQLException` | Ошибка JDBC | `catch` |

### Пример `create`

```java
Customer c = service.create("  Орлов Илья  ", "+7-900-123-45-67", "orlov@mail.ru");
// name.trim() → "Орлов Илья"
// c.getId()   → 7 (id от PostgreSQL)
```

Если email уже есть:

```text
SQLState = 23505
→ BusinessException("Покупатель с таким телефоном или email уже существует...")
```

### Пример `delete`

```java
service.delete(5);   // у Попова есть заказы → FK RESTRICT
// BusinessException("Нельзя удалить покупателя: к нему привязаны заказы...")
```

---

## 4. Связи

```text
CustomerDialogController
   ├── create(name, phone, email) → CustomerService
   ├── update(customer)           → CustomerService
   └── delete(id)                 → CustomerService

CustomerService
   ├── create  → CustomerRepository.save
   ├── getById → CustomerRepository.findById
   ├── getAll  → CustomerRepository.findAll
   ├── update  → CustomerRepository.update
   ├── delete  → CustomerRepository.delete
   ├── count   → CustomerRepository.count
   └── searchByName → CustomerRepository.findByNamePart

Ошибки:
SQLException → BusinessException / EntityNotFoundException → Alert в UI
```

---

## 5. Что спросят на защите

**Зачем сервис, если репозиторий уже умеет сохранять?**
Репозиторий умеет только SQL. Сервис решает, **можно ли** сохранять:
проверяет поля, переводит ошибки БД в понятные сообщения, соблюдает правила.

**Почему проверки дублируются в диалоге и в сервисе?**
Диалог даёт быстрый отклик пользователю, сервис — «защита в глубину»:
его можно вызвать не только из формы, но и из другого места.

**Что будет при удалении покупателя с заказами?**
PostgreSQL вернёт ошибку класса `23xxx`, сервис поймает её и покажет:
«Нельзя удалить покупателя: к нему привязаны заказы».

**Почему `update` проверяет только имя, а не формат телефона/email?**
Формат проверяется в диалоге. Это известное ограничение: для большей
надёжности стоит продублировать проверки и в сервисе.

**Почему `isUniqueViolation` смотрит `SQLState`, а не текст ошибки?**
Текст локализован и может меняться, а `23505` — стандартный код PostgreSQL.
