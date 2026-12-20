# `OrderService.java` — бизнес-правила заказов

**Путь:** `src/main/java/ru/mirea/farmermarket/service/OrderService.java`
**Слой:** сервис
**Роль:** пять обязательных бизнес-правил, поиск, фильтры, сортировка,
статистика и перевод ошибок БД в понятные сообщения.

---

## 1. Общая идея

`OrderService` — «мозг» предметной области. Контроллер спрашивает:
«можно ли создать заказ?», а сервис проверяет правила и только потом
обращается к репозиторию.

Пять правил из ТЗ:

| № | Правило | Где проверяется |
|---|---|---|
| 1 | нельзя создать заказ без покупателя (`customer_id <= 0`) | `create`, `update` |
| 2 | покупатель должен существовать в БД | `create`, `update` |
| 3 | сумма заказа больше 0 | `create`, `update` |
| 4 | нельзя изменить завершённый или отменённый заказ | `update` |
| 5 | нельзя удалить завершённый заказ | `delete` |

---

## 2. Построчный разбор

| Строки | Код | Что происходит |
|---|---|---|
| 1 | `package ...service;` | Пакет сервисов. |
| 2 | пустая | — |
| 3–4 | `BusinessException`, `EntityNotFoundException` | Свои исключения. |
| 5–8 | `Customer`, `DeliveryType`, `Order`, `OrderStatus` | Модели. |
| 9–10 | `CustomerRepository`, `OrderRepository` | Зависимости сервиса. |
| 11 | пустая | — |
| 12–19 | `BigDecimal`, `SQLException`, `LocalDate`, `ArrayList`, `Comparator`, `List`, `Map`, `Collectors` | Деньги, даты, коллекции, сортировка. |
| 20 | пустая | — |
| 21–32 | Javadoc | Перечислены пять правил. |
| 33 | `public class OrderService {` | Класс сервиса. |
| 34 | пустая | — |
| 35 | `private final OrderRepository orderRepository;` | Доступ к заказам. |
| 36 | `private final CustomerRepository customerRepository;` | Нужен для правила №2 (проверка покупателя) и поиска по имени. |
| 37 | пустая | — |
| 38–42 | `public OrderService(OrderRepository orderRepository, CustomerRepository customerRepository) { ... }` | Внедрение зависимостей через конструктор. В `MainWindowController` создаётся `new OrderService(orderRepository, customerRepository)`. |
| 43 | пустая | — |
| 44–46 | комментарий | «CRUD». |
| 47 | пустая | — |
| 48–50 | Javadoc | «Создание заказа. Правила №1, №2, №3». |
| 51–52 | `public Order create(int customerId, LocalDate orderDate, BigDecimal totalPrice, DeliveryType deliveryType, String comment) {` | Принимает поля формы. |
| 53–57 | `if (customerId <= 0) { throw new BusinessException(1, "Правило №1: ..."); }` | Правило №1. Например, `customerId = 0` → исключение с номером правила. |
| 58–62 | `if (!customerExists(customerId)) { throw new BusinessException(2, "Правило №2: покупатель с id=... не существует"); }` | Правило №2: `SELECT ... WHERE id = ?` не нашёл покупателя. |
| 63–67 | `if (totalPrice == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) { throw new BusinessException(3, ...); }` | Правило №3. `compareTo` возвращает `-1/0/1`, поэтому `<= 0` — «ноль или отрицательное». |
| 68–70 | `if (orderDate == null) { orderDate = LocalDate.now(); }` | Если дата не указана — сегодня. |
| 71–73 | `if (deliveryType == null) { deliveryType = DeliveryType.PICKUP; }` | Доставка по умолчанию — самовывоз. |
| 74 | пустая | — |
| 75–76 | `Order order = new Order(customerId, orderDate, OrderStatus.CREATED, totalPrice, deliveryType, comment);` | Новый заказ **всегда** создаётся со статусом `CREATED`. Статус из формы при создании не принимается. |
| 77 | `try {` | — |
| 78 | `return orderRepository.save(order);` | INSERT; возвращает объект с новым id. |
| 79–81 | `} catch (SQLException e) { throw new BusinessException("Ошибка сохранения заказа: " + e.getMessage()); }` | Ошибка БД → понятное сообщение. |
| 82 | `}` | Конец `create`. |
| 83 | пустая | — |
| 84–86 | Javadoc | «Изменение. Правило №4». |
| 87 | `public void update(Order order) {` | Принимает уже заполненный объект. |
| 88 | `Order existing = getById(order.getId());` | Читает текущую версию из БД. Если записи нет — `EntityNotFoundException`. |
| 89 | пустая | — |
| 90 | `// Правило №4` | — |
| 91–98 | `if (existing.getStatus().isFinal()) { throw new BusinessException(4, String.format("Правило №4: заказ №%d имеет статус %s. %s заказа запрещено.", ..., existing.getStatus() == COMPLETED ? "Изменение завершённого" : "Изменение отменённого")); }` | Проверяем **статус в БД**, а не в объекте из формы: пользователь мог подменить данные. `COMPLETED` и `CANCELLED` — финальные. |
| 99 | `// Правила №2 и №3 проверяются и для изменяемого заказа` | — |
| 100–103 | `if (order.getCustomerId() <= 0) { throw new BusinessException(1, "Правило №1: у заказа должен остаться покупатель."); }` | Нельзя «отвязать» покупателя. |
| 104–107 | `if (!customerExists(order.getCustomerId())) { throw new BusinessException(2, ...); }` | Покупатель должен существовать. |
| 108–111 | `if (order.getTotalPrice() == null || order.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) { throw new BusinessException(3, ...); }` | Сумма > 0. |
| 112 | пустая | — |
| 113 | `try {` | — |
| 114–116 | `if (!orderRepository.update(order)) { throw new EntityNotFoundException("Заказ", order.getId()); }` | UPDATE вернул `false` — строки нет. |
| 117–119 | `} catch (SQLException e) { throw new BusinessException("Ошибка изменения заказа: " + e.getMessage()); }` | — |
| 120 | `}` | Конец `update`. |
| 121 | пустая | — |
| 122–124 | Javadoc | «Удаление. Правило №5». |
| 125 | `public void delete(int id) {` | — |
| 126 | `Order existing = getById(id);` | Сначала читаем заказ. |
| 127 | пустая | — |
| 128 | `// Правило №5` | — |
| 129–133 | `if (existing.getStatus() == OrderStatus.COMPLETED) { throw new BusinessException(5, String.format("Правило №5: заказ №%d имеет статус COMPLETED. Удаление завершённого заказа запрещено.", id)); }` | Завершённый удалять нельзя. Отменённый (`CANCELLED`) — можно. |
| 134 | `try {` | — |
| 135–137 | `if (!orderRepository.delete(id)) { throw new EntityNotFoundException("Заказ", id); }` | DELETE не затронул строку — записи нет. |
| 138–140 | `} catch (SQLException e) { throw new BusinessException("Ошибка удаления заказа: " + e.getMessage()); }` | — |
| 141 | `}` | Конец `delete`. |
| 142 | пустая | — |
| 143 | `public Order getById(int id) {` | Чтение одного заказа. |
| 144 | `try {` | — |
| 145–146 | `return orderRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Заказ", id));` | `Optional` → объект или исключение. |
| 147–149 | `} catch (SQLException e) { throw new BusinessException("Ошибка чтения заказа: " + e.getMessage()); }` | — |
| 150 | `}` | Конец `getById`. |
| 151 | пустая | — |
| 152 | `public List<Order> getAll() {` | Все заказы. |
| 153–157 | `try { return orderRepository.findAll(); } catch (SQLException e) { throw new BusinessException("Ошибка чтения списка заказов: " + e.getMessage()); }` | — |
| 158 | `}` | Конец `getAll`. |
| 159 | пустая | — |
| 160–162 | комментарий | «ПОИСК (3 способа, требуется минимум 2)». |
| 163 | пустая | — |
| 164 | Javadoc | «Способ 1: по номеру (id) заказа». |
| 165 | `public List<Order> searchByIdRange(int from, int to) {` | — |
| 166–168 | `if (from > to) { throw new BusinessException("Начальный номер заказа больше конечного."); }` | Проверка диапазона. |
| 169–173 | `try { return orderRepository.findByIdRange(from, to); } catch (SQLException e) { throw new BusinessException("Ошибка поиска заказов: " + e.getMessage()); }` | — |
| 174 | `}` | Конец. |
| 175 | пустая | — |
| 176 | Javadoc | «Способ 2: по id покупателя». |
| 177 | `public List<Order> searchByCustomerId(int customerId) {` | — |
| 178–180 | `if (customerId <= 0) { throw new BusinessException("Идентификатор покупателя должен быть больше 0."); }` | — |
| 181–185 | `try { return orderRepository.findByCustomerId(customerId); } catch (SQLException e) { ... }` | — |
| 186 | `}` | Конец. |
| 187 | пустая | — |
| 188 | Javadoc | «Способ 3: по дате». |
| 189 | `public List<Order> searchByDate(LocalDate date) {` | — |
| 190–192 | `if (date == null) { throw new BusinessException("Дата поиска не указана."); }` | — |
| 193–197 | `try { return orderRepository.findByDate(date); } catch (SQLException e) { ... }` | — |
| 198 | `}` | Конец. |
| 199 | пустая | — |
| 200–203 | Javadoc | «Способ 4 (КР2): по части имени покупателя». |
| 204 | `public List<Order> searchByCustomerName(String namePart) {` | — |
| 205–207 | `if (namePart == null || namePart.trim().isEmpty()) { throw new BusinessException("Строка поиска не может быть пустой."); }` | — |
| 208 | `try {` | — |
| 209 | `List<Customer> customers = customerRepository.findByNamePart(namePart.trim());` | Сначала находим покупателей. |
| 210 | `List<Order> result = new ArrayList<>();` | Пустой результат. |
| 211–213 | `for (Customer customer : customers) { result.addAll(orderRepository.findByCustomerId(customer.getId())); }` | Для каждого покупателя — отдельный запрос заказов. Просто, но N+1 запросов. |
| 214 | `return result;` | — |
| 215–217 | `} catch (SQLException e) { throw new BusinessException("Ошибка поиска заказов по покупателю: " + e.getMessage()); }` | — |
| 218 | `}` | Конец. |
| 219 | пустая | — |
| 220–223 | комментарий | «ФИЛЬТРАЦИЯ (3 фильтра)». |
| 224–230 | `filterByStatus(OrderStatus status)` | Делегирует в репозиторий, ловит `SQLException`. |
| 231 | пустая | — |
| 232–238 | `filterByDeliveryType(DeliveryType type)` | Аналогично. |
| 239 | пустая | — |
| 240 | `public List<Order> filterByPriceRange(BigDecimal from, BigDecimal to) {` | — |
| 241–243 | `if (from == null || to == null) { throw new BusinessException("Границы диапазона сумм не заданы."); }` | — |
| 244–246 | `if (from.compareTo(to) > 0) { throw new BusinessException("Нижняя граница суммы больше верхней."); }` | — |
| 247–251 | `try { return orderRepository.filterByPriceRange(from, to); } catch (SQLException e) { ... }` | — |
| 252 | `}` | Конец. |
| 253 | пустая | — |
| 254–258 | комментарий | «СОРТИРОВКА: 2 способа; в Java, без конкатенации SQL». |
| 259 | пустая | — |
| 260 | `public enum SortField {PRICE, DATE}` | Вложенный enum: по какому полю сортировать. |
| 261 | пустая | — |
| 262 | `public enum Direction {ASC, DESC}` | Вложенный enum: направление. |
| 263 | пустая | — |
| 264–273 | Javadoc + пример `stream().sorted(...)` | Поясняет подход. |
| 274–276 | `public List<Order> sort(SortField field, Direction direction) { return sort(getAll(), field, direction); }` | Берёт все заказы из БД и сортирует. |
| 277 | пустая | — |
| 278 | Javadoc | «Сортировка уже полученного списка». |
| 279 | `public List<Order> sort(List<Order> orders, SortField field, Direction direction) {` | — |
| 280 | `Comparator<Order> comparator;` | Объявляем правило сравнения. |
| 281–285 | `if (field == SortField.PRICE) { comparator = Comparator.comparing(Order::getTotalPrice); } else { comparator = Comparator.comparing(Order::getOrderDate); }` | `Comparator.comparing` берёт ключ из объекта. `Order::getTotalPrice` — method reference. |
| 286 | `// Лямбда-выражение разворачивает порядок` | — |
| 287–288 | `Comparator<Order> finalComparator = direction == Direction.DESC ? comparator.reversed() : comparator;` | `reversed()` переворачивает порядок. |
| 289 | пустая | — |
| 290 | `// Stream API + коллекции Java` | — |
| 291–293 | `return orders.stream().sorted(finalComparator).collect(Collectors.toList());` | Создаёт новый отсортированный список; исходный не меняется. |
| 294 | `}` | Конец. |
| 295 | пустая | — |
| 296–299 | комментарий | «КР2: комбинированная операция». |
| 300 | пустая | — |
| 301–303 | `public List<Order> findOrders(String searchText, OrderStatus status, DeliveryType deliveryType, SortField sortField, Direction direction) {` | Главный метод для кнопки «Применить». |
| 304 | `try {` | — |
| 305 | `List<Order> orders = orderRepository.findByCriteria(searchText, status, deliveryType);` | Один SQL: поиск + фильтры. |
| 306 | `return sort(orders, sortField, direction);` | Сортировка в Java. |
| 307–309 | `} catch (SQLException e) { throw new BusinessException("Ошибка поиска заказов: " + e.getMessage()); }` | — |
| 310 | `}` | Конец. |
| 311 | пустая | — |
| 312–314 | комментарий | «СТАТИСТИКА (минимум 5 показателей)». |
| 315 | пустая | — |
| 316 | `public OrderStatistics getStatistics() {` | Собирает объект статистики. |
| 317 | `OrderStatistics stats = new OrderStatistics();` | Пустой DTO с нулями. |
| 318 | `try {` | — |
| 319 | `stats.setTotalCustomers(customerRepository.count());` | Всего покупателей (6). |
| 320 | `stats.setTotalOrders(orderRepository.count());` | Всего заказов (11). |
| 321 | пустая | — |
| 322–324 | `for (OrderStatus status : OrderStatus.values()) { stats.setStatusCount(status, orderRepository.countByStatus(status)); }` | 5 отдельных `COUNT`-запросов. |
| 325 | пустая | — |
| 326 | `Map<String, BigDecimal> aggregates = orderRepository.priceAggregates();` | Один запрос на SUM/AVG/MIN/MAX. |
| 327 | `stats.setTotalPrice(aggregates.get("sum"));` | `33221.49`. |
| 328 | `stats.setAveragePrice(aggregates.get("avg"));` | `3020.1354...`. |
| 329 | `stats.setMinPrice(aggregates.get("min"));` | `450.75`. |
| 330 | `stats.setMaxPrice(aggregates.get("max"));` | `9999.99`. |
| 331 | `return stats;` | Готовый объект. |
| 332–334 | `} catch (SQLException e) { throw new BusinessException("Ошибка расчёта статистики: " + e.getMessage()); }` | — |
| 335 | `}` | Конец. |
| 336 | пустая | — |
| 337 | Javadoc | «Сумма заказов по каждому покупателю (JOIN + GROUP BY)». |
| 338–344 | `public List<Map<String, Object>> sumByCustomer() { try { return orderRepository.sumGroupedByCustomer(); } catch (SQLException e) { throw new BusinessException(...); } }` | Отдельный блок статистики для таблицы по покупателям. |
| 345 | пустая | — |
| 346 | `public List<Customer> findCustomerById(int id) {` | Вспомогательный метод для консольного слоя. |
| 347 | `try {` | — |
| 348 | `List<Customer> list = new ArrayList<>();` | — |
| 349 | `customerRepository.findById(id).ifPresent(list::add);` | Если найден — добавляет в список; получается 0 или 1 элемент. |
| 350 | `return list;` | — |
| 351–353 | `} catch (SQLException e) { throw new BusinessException("Ошибка поиска покупателя: " + e.getMessage()); }` | — |
| 354 | `}` | Конец. |
| 355 | пустая | — |
| 356 | `private boolean customerExists(int customerId) {` | Проверка правила №2. |
| 357 | `try {` | — |
| 358 | `return customerRepository.findById(customerId).isPresent();` | `true`, если покупатель есть. |
| 359–361 | `} catch (SQLException e) { throw new BusinessException("Ошибка проверки покупателя: " + e.getMessage()); }` | — |
| 362 | `}` | Конец. |
| 363 | `}` | Конец класса. |

---

## 3. Переменные и объекты

| Имя | Тип | Что означает | Откуда / куда |
|---|---|---|---|
| `orderRepository` | `OrderRepository` | SQL по заказам | Конструктор |
| `customerRepository` | `CustomerRepository` | SQL по покупателям | Конструктор |
| `customerId` | `int` | id покупателя | Параметр формы |
| `orderDate` | `LocalDate` | Дата заказа | `DatePicker` |
| `totalPrice` | `BigDecimal` | Сумма | Поле формы |
| `deliveryType` | `DeliveryType` | Доставка | ComboBox |
| `comment` | `String` | Комментарий | Поле формы |
| `order` | `Order` | Новый/изменяемый заказ | Создаётся в `create`, приходит в `update` |
| `existing` | `Order` | Текущая версия из БД | `getById` |
| `orders` | `List<Order>` | Результат поиска | `findByCriteria` |
| `comparator` | `Comparator<Order>` | Правило сравнения | `Comparator.comparing` |
| `finalComparator` | `Comparator<Order>` | С учётом направления | `reversed()` |
| `stats` | `OrderStatistics` | Объект статистики | Возвращается в UI |
| `aggregates` | `Map<String,BigDecimal>` | SUM/AVG/MIN/MAX | `priceAggregates()` |
| `customers` | `List<Customer>` | Найденные покупатели | `findByNamePart` |
| `result` | `List<Order>` | Накопитель | Возврат |

### Пример `create`

```java
orderService.create(5, LocalDate.of(2026, 10, 20),
        new BigDecimal("1500.50"), DeliveryType.COURIER, "Тест");
```

Проверки:

```text
5 <= 0                    → false
customerExists(5)         → true
1500.50 > 0               → true
→ new Order(5, 2026-10-20, CREATED, 1500.50, COURIER, "Тест")
→ INSERT → id = 13
```

### Пример правила №4

```java
Order completed = orderService.getById(4);  // COMPLETED
orderService.update(completed);
// BusinessException(4, "Правило №4: заказ №4 имеет статус COMPLETED...")
```

### Пример правила №5

```java
orderService.delete(4);   // COMPLETED → BusinessException(5)
orderService.delete(5);   // CANCELLED → удалится
```

### Пример сортировки

```java
orderService.sort(SortField.PRICE, Direction.ASC);
// 450.75, 640.00, 780.00, 1250.00, ...
orderService.sort(SortField.PRICE, Direction.DESC);
// 9999.99, 5600.00, 4300.25, ...
```

---

## 4. Связи

```text
MainWindowController
   ├── onAddOrder/onEditOrder → OrderDialogController → create/update
   ├── onDeleteOrder → delete
   ├── onApply → findOrders
   ├── onStatistics → getStatistics, sumByCustomer
   └── reloadOrders → getAll

OrderDialogController
   └── create / update

StatisticsController
   ├── getStatistics()
   └── sumByCustomer()

OrderService
   ├── OrderRepository (SQL)
   ├── CustomerRepository (правило №2, поиск по имени)
   └── OrderStatistics (DTO)
```

---

## 5. Что спросят на защите

**Где именно проверяются бизнес-правила?**
В `OrderService`. Контроллер может продублировать простые проверки для
удобства, но окончательное решение — за сервисом.

**Почему в `update` проверяется `existing.getStatus()`, а не `order.getStatus()`?**
`order` пришёл из формы, его данные могли подменить. Статус в БД — источник
истины. Иначе можно было бы отправить `COMPLETED` как `CREATED` и обойти
правило №4.

**Почему `CANCELLED` нельзя редактировать, но можно удалить?**
Так задано правилами: №4 запрещает изменение **любого** финального статуса
(`COMPLETED` и `CANCELLED`), №5 запрещает удаление только `COMPLETED`.
Отменённый заказ удалять разрешено.

**Почему сортировка в Java, а не `ORDER BY` в SQL?**
Поле и направление приходят из UI. Безопаснее не подставлять их в SQL,
а отсортировать уже полученный список через `Comparator`. Плюс сортировка
применяется к результату поиска/фильтров.

**Почему `searchByCustomerName` делает несколько запросов?**
Простая реализация: сначала покупатели, потом их заказы. Для GUI используется
`findByCriteria` — один запрос с JOIN. N+1 можно оптимизировать, но для
учебного проекта это допустимо.

**Сколько запросов делает `getStatistics`?**
`COUNT` покупателей + `COUNT` заказов + 5 `COUNT BY STATUS` + один
`SUM/AVG/MIN/MAX` = 8 запросов. Для учебной нагрузки нормально; в продакшене
можно собрать одним `GROUP BY`.
