package ru.mirea.farmermarket;

import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.DeliveryType;
import ru.mirea.farmermarket.model.Order;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.repository.CustomerRepository;
import ru.mirea.farmermarket.repository.OrderRepository;
import ru.mirea.farmermarket.service.CustomerService;
import ru.mirea.farmermarket.service.OrderService;
import ru.mirea.farmermarket.service.OrderService.Direction;
import ru.mirea.farmermarket.service.OrderService.SortField;
import ru.mirea.farmermarket.service.OrderStatistics;
import ru.mirea.farmermarket.util.CsvExporter;
import ru.mirea.farmermarket.util.DatabaseManager;
import ru.mirea.farmermarket.util.ExcelExporter;
import ru.mirea.farmermarket.util.Exporter;
import ru.mirea.farmermarket.util.TablePrinter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Консольный слой информационной системы «Фермерский рынок».
 *
 * <p>Архитектура (многослойность):</p>
 * <pre>
 *   Main (Console UI) → Service (бизнес-правила) → Repository (JDBC/SQL) → PostgreSQL
 * </pre>
 *
 * <p>В этом классе нет ни одного SQL-запроса — все они живут в репозиториях.
 * Каждое подменю зациклено: после выполнения операции программа возвращается
 * в то же меню, а не завершается и не выкидывает в главное меню.</p>
 */
public final class Main {

    private static final BufferedReader IN =
            new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static CustomerService customerService;
    private static OrderService orderService;

    private Main() {
    }

    /**
     * Функциональный интерфейс действия меню: позволяет обрабатывать
     * проверяемые исключения (SQLException, IOException от экспорта)
     * внутри лямбда-выражения.
     */
    private interface MenuAction {
        void run() throws Exception;
    }

    /**
     * Единая обработка ошибок для любого пункта меню.
     * Ошибка не завершает программу — управление возвращается в текущее меню.
     */
    private static void safe(MenuAction action) {
        try {
            action.run();
        } catch (BusinessException e) {
            printBusinessError(e);
        } catch (EntityNotFoundException e) {
            System.out.println("! " + e.getMessage());
        } catch (SQLException e) {
            System.out.println("! Ошибка SQL: " + e.getMessage());
            System.out.println("  (проверьте, что база farmer_market создана и доступна)");
        } catch (Exception e) {
            System.out.println("! Ошибка: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        CustomerRepository customerRepository = new CustomerRepository();
        OrderRepository orderRepository = new OrderRepository();

        customerService = new CustomerService(customerRepository);
        orderService = new OrderService(orderRepository, customerRepository);

        printBanner();

        if (!DatabaseManager.isAvailable()) {
            System.err.println("Не удалось подключиться к PostgreSQL (jdbc:postgresql://localhost:5432/farmer_market).");
            System.err.println("Проверьте, что сервер запущен, а логин/пароль верны (src/main/resources/db.properties).");
            return;
        }
        safe(DatabaseManager::ensureSchema);

        boolean running = true;
        while (running) {
            printMainMenu();
            String choice = readLine("Выберите действие: ");
            if ("0".equals(choice)) {
                running = false;
                continue;
            }
            safe(() -> {
                switch (choice) {
                    case "1":
                        customersMenu();
                        break;
                    case "2":
                        ordersMenu();
                        break;
                    case "3":
                        searchMenu();
                        break;
                    case "4":
                        filterMenu();
                        break;
                    case "5":
                        sortMenu();
                        break;
                    case "6":
                        statisticsMenu();
                        break;
                    case "7":
                        exportMenu();
                        break;
                    case "8":
                        showDatabaseMenu();
                        break;
                    default:
                        System.out.println("Неизвестная команда: " + choice);
                }
            });
        }
        System.out.println("Работа завершена. До встречи!");
    }

    // ==================================================================
    //  ГЛАВНОЕ МЕНЮ
    // ==================================================================

    private static void printBanner() {
        System.out.println("=========================================");
        System.out.println("           ФЕРМЕРСКИЙ РЫНОК");
        System.out.println("   Консольная ИС управления заказами");
        System.out.println("       Java + PostgreSQL + JDBC");
        System.out.println("=========================================");
    }

    private static void printMainMenu() {
        System.out.println();
        System.out.println("-----------------------------------------");
        System.out.println("1. Покупатели");
        System.out.println("2. Заказы (CRUD)");
        System.out.println("3. Поиск заказов");
        System.out.println("4. Фильтрация заказов");
        System.out.println("5. Сортировка заказов");
        System.out.println("6. Статистика");
        System.out.println("7. Экспорт данных");
        System.out.println("8. Вывести таблицы базы данных");
        System.out.println("0. Выход");
        System.out.println("-----------------------------------------");
    }

    // ==================================================================
    //  1. ПОКУПАТЕЛИ  (подменю возвращается в себя же)
    // ==================================================================

    private static void customersMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Покупатели ---");
            System.out.println("1. Показать всех");
            System.out.println("2. Найти по ID");
            System.out.println("3. Добавить");
            System.out.println("4. Изменить");
            System.out.println("5. Удалить");
            System.out.println("6. Поиск по имени (часть строки)");
            System.out.println("0. Назад");

            String choice = readLine("Действие: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                switch (choice) {
                    case "1":
                        TablePrinter.section("ВСЕ ПОКУПАТЕЛИ");
                        TablePrinter.printCustomers(customerService.getAll());
                        break;
                    case "2": {
                        int id = readInt("ID покупателя: ");
                        TablePrinter.section("ПОКУПАТЕЛЬ №" + id);
                        TablePrinter.printCustomers(
                                java.util.Collections.singletonList(customerService.getById(id)));
                        break;
                    }
                    case "3": {
                        String name = readLine("ФИО: ");
                        String phone = readLine("Телефон: ");
                        String email = readLine("Email: ");
                        Customer created = customerService.create(name, phone, email);
                        System.out.println("Создан покупатель: " + created);
                        break;
                    }
                    case "4": {
                        int id = readInt("ID покупателя: ");
                        Customer current = customerService.getById(id);
                        System.out.println("Текущие данные: " + current);
                        String name = readLineOrKeep("Новое ФИО", current.getName());
                        String phone = readLineOrKeep("Новый телефон", current.getPhone());
                        String email = readLineOrKeep("Новый email", current.getEmail());
                        customerService.update(new Customer(id, name, phone, email));
                        System.out.println("Покупатель №" + id + " обновлён.");
                        break;
                    }
                    case "5": {
                        int id = readInt("ID покупателя: ");
                        customerService.delete(id);
                        System.out.println("Покупатель №" + id + " удалён.");
                        break;
                    }
                    case "6": {
                        String part = readLine("Часть имени: ");
                        TablePrinter.printCustomers(customerService.searchByName(part));
                        break;
                    }
                    default:
                        System.out.println("Неизвестная команда: " + choice);
                }
            });
        }
    }

    // ==================================================================
    //  2. ЗАКАЗЫ — CRUD (подменю возвращается в себя же)
    // ==================================================================

    private static void ordersMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Заказы ---");
            System.out.println("1. Показать все заказы");
            System.out.println("2. Найти заказ по ID");
            System.out.println("3. Создать заказ");
            System.out.println("4. Изменить заказ");
            System.out.println("5. Удалить заказ");
            System.out.println("0. Назад");

            String choice = readLine("Действие: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                switch (choice) {
                    case "1":
                        TablePrinter.section("ВСЕ ЗАКАЗЫ");
                        TablePrinter.printOrders(orderService.getAll());
                        break;
                    case "2": {
                        int id = readInt("ID заказа: ");
                        TablePrinter.section("ЗАКАЗ №" + id);
                        TablePrinter.printOrders(
                                java.util.Collections.singletonList(orderService.getById(id)));
                        break;
                    }
                    case "3":
                        createOrder();
                        break;
                    case "4":
                        updateOrder();
                        break;
                    case "5": {
                        int id = readInt("ID заказа для удаления: ");
                        orderService.delete(id);
                        System.out.println("Заказ №" + id + " удалён.");
                        break;
                    }
                    default:
                        System.out.println("Неизвестная команда: " + choice);
                }
            });
        }
    }

    /** Создание заказа: правила №1, №2, №3 проверяются в OrderService. */
    private static void createOrder() {
        TablePrinter.section("СОЗДАНИЕ ЗАКАЗА");
        int customerId = readInt("ID покупателя: ");
        LocalDate date = readDate("Дата заказа (дд.мм.гггг, пусто = сегодня): ", true);
        BigDecimal price = readBigDecimal("Сумма заказа, руб.: ");
        DeliveryType delivery = readDelivery("Тип доставки (PICKUP/COURIER/POST): ");
        String comment = readLine("Комментарий (может быть пустым): ");

        Order order = orderService.create(customerId, date, price, delivery, comment);
        System.out.println("Заказ создан: №" + order.getId()
                + ", статус " + order.getStatus().getLabel());
    }

    /** Изменение заказа: правило №4 блокирует заказ в статусе COMPLETED/CANCELLED. */
    private static void updateOrder() {
        TablePrinter.section("ИЗМЕНЕНИЕ ЗАКАЗА");
        int id = readInt("ID заказа: ");
        Order current = orderService.getById(id);
        System.out.println("Текущие данные заказа №" + id + ":");
        TablePrinter.printOrders(java.util.Collections.singletonList(current));

        int customerId = readIntOrKeep("ID покупателя", current.getCustomerId());
        LocalDate date = readDate("Дата (дд.мм.гггг)", false, current.getOrderDate());
        OrderStatus status = readStatusOrKeep("Статус", current.getStatus());
        BigDecimal price = readBigDecimalOrKeep("Сумма", current.getTotalPrice());
        DeliveryType delivery = readDeliveryOrKeep("Доставка", current.getDeliveryType());
        String comment = readLineOrKeep("Комментарий",
                current.getComment() == null ? "" : current.getComment());

        Order updated = new Order(id, customerId, date, status, price, delivery, comment);
        orderService.update(updated);
        System.out.println("Заказ №" + id + " изменён.");
    }

    // ==================================================================
    //  3. ПОИСК (3 способа, требуется минимум 2)
    // ==================================================================

    private static void searchMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Поиск заказов ---");
            System.out.println("1. По номеру заказа (диапазон от..до)");
            System.out.println("2. По ID покупателя");
            System.out.println("3. По дате заказа");
            System.out.println("0. Назад");

            String choice = readLine("Действие: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                switch (choice) {
                    case "1": {
                        int from = readInt("Номер заказа от: ");
                        int to = readInt("Номер заказа до: ");
                        TablePrinter.section("РЕЗУЛЬТАТ ПОИСКА ПО НОМЕРУ ЗАКАЗА");
                        TablePrinter.printOrders(orderService.searchByIdRange(from, to));
                        break;
                    }
                    case "2": {
                        int customerId = readInt("ID покупателя: ");
                        TablePrinter.section("РЕЗУЛЬТАТ ПОИСКА ПО ПОКУПАТЕЛЮ №" + customerId);
                        TablePrinter.printOrders(orderService.searchByCustomerId(customerId));
                        break;
                    }
                    case "3": {
                        LocalDate date = readDate("Дата (дд.мм.гггг): ", false);
                        TablePrinter.section("РЕЗУЛЬТАТ ПОИСКА ПО ДАТЕ " + date);
                        TablePrinter.printOrders(orderService.searchByDate(date));
                        break;
                    }
                    default:
                        System.out.println("Неизвестная команда: " + choice);
                }
            });
        }
    }

    // ==================================================================
    //  4. ФИЛЬТРАЦИЯ (3 фильтра, требуется минимум 2)
    // ==================================================================

    private static void filterMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Фильтрация заказов ---");
            System.out.println("1. Фильтр по статусу");
            System.out.println("2. Фильтр по типу доставки");
            System.out.println("3. Фильтр по диапазону суммы");
            System.out.println("0. Назад");

            String choice = readLine("Действие: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                switch (choice) {
                    case "1": {
                        OrderStatus status = readStatus(
                                "Статус (CREATED/CONFIRMED/PROCESSING/COMPLETED/CANCELLED): ");
                        TablePrinter.section("ФИЛЬТР ПО СТАТУСУ: " + status);
                        TablePrinter.printOrders(orderService.filterByStatus(status));
                        break;
                    }
                    case "2": {
                        DeliveryType type = readDelivery("Тип доставки (PICKUP/COURIER/POST): ");
                        TablePrinter.section("ФИЛЬТР ПО ДОСТАВКЕ: " + type);
                        TablePrinter.printOrders(orderService.filterByDeliveryType(type));
                        break;
                    }
                    case "3": {
                        BigDecimal from = readBigDecimal("Сумма от, руб.: ");
                        BigDecimal to = readBigDecimal("Сумма до, руб.: ");
                        TablePrinter.section("ФИЛЬТР ПО СУММЕ ОТ " + from + " ДО " + to);
                        TablePrinter.printOrders(orderService.filterByPriceRange(from, to));
                        break;
                    }
                    default:
                        System.out.println("Неизвестная команда: " + choice);
                }
            });
        }
    }

    // ==================================================================
    //  5. СОРТИРОВКА (2 поля × 2 направления, через Stream API)
    // ==================================================================

    private static void sortMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Сортировка заказов ---");
            System.out.println("1. По сумме заказа");
            System.out.println("2. По дате заказа");
            System.out.println("0. Назад");

            String choice = readLine("Сортировка: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                SortField field;
                if ("1".equals(choice)) {
                    field = SortField.PRICE;
                } else if ("2".equals(choice)) {
                    field = SortField.DATE;
                } else {
                    System.out.println("Неизвестная команда: " + choice);
                    return;
                }

                String variant = readLine(field == SortField.PRICE
                        ? "1 — от дешёвых к дорогим, 2 — от дорогих к дешёвым: "
                        : "1 — сначала старые, 2 — сначала новые: ");
                Direction direction = "2".equals(variant) ? Direction.DESC : Direction.ASC;

                TablePrinter.section("СОРТИРОВКА: " + field + ", " + direction);
                TablePrinter.printOrders(orderService.sort(field, direction));
            });
        }
    }

    // ==================================================================
    //  6. СТАТИСТИКА (8 показателей, требуется минимум 5)
    // ==================================================================

    private static void statisticsMenu() {
        OrderStatistics stats = orderService.getStatistics();

        TablePrinter.section("СТАТИСТИКА");
        System.out.printf("Всего покупателей:        %d%n", stats.getTotalCustomers());
        System.out.printf("Всего заказов:            %d%n", stats.getTotalOrders());
        for (OrderStatus status : OrderStatus.values()) {
            System.out.printf("%-26s %d%n", status.getLabel() + ":", stats.countBy(status));
        }
        System.out.printf("Общая сумма заказов:      %s руб.%n", money(stats.getTotalPrice()));
        System.out.printf("Средняя сумма заказа:     %s руб.%n", money(stats.getAveragePrice()));
        System.out.printf("Минимальный заказ:        %s руб.%n", money(stats.getMinPrice()));
        System.out.printf("Максимальный заказ:       %s руб.%n", money(stats.getMaxPrice()));

        TablePrinter.section("СУММЫ ЗАКАЗОВ ПО ПОКУПАТЕЛЯМ");
        System.out.printf("%-5s %-30s %-10s %s%n", "ID", "Покупатель", "Заказов", "Сумма, руб.");
        for (Map<String, Object> row : orderService.sumByCustomer()) {
            System.out.printf("%-5s %-30s %-10s %s%n",
                    row.get("id"), row.get("name"), row.get("orders"),
                    money((BigDecimal) row.get("sum")));
        }
    }

    // ==================================================================
    //  7. ЭКСПОРТ ДАННЫХ (подменю возвращается в себя же)
    // ==================================================================

    private static void exportMenu() {
        boolean inMenu = true;
        while (inMenu) {
            System.out.println();
            System.out.println("--- Экспорт данных ---");
            System.out.println("1. Excel (.xlsx) — Apache POI");
            System.out.println("2. CSV (дополнительно)");
            System.out.println("0. Назад");

            String choice = readLine("Формат: ");
            if ("0".equals(choice)) {
                inMenu = false;
                continue;
            }
            safe(() -> {
                Exporter exporter;
                if ("1".equals(choice)) {
                    exporter = new ExcelExporter();
                } else if ("2".equals(choice)) {
                    exporter = new CsvExporter();
                } else {
                    System.out.println("Неизвестная команда: " + choice);
                    return;
                }

                List<Customer> customers = customerService.getAll();
                List<Order> orders = orderService.getAll();

                // Полиморфизм: переменная типа Exporter, объект ExcelExporter/CsvExporter
                String path = exporter.export(customers, orders);
                System.out.println("Экспорт выполнен: " + path);
                System.out.println("Покупателей: " + customers.size() + ", заказов: " + orders.size());
            });
        }
    }

    // ==================================================================
    //  8. ТАБЛИЦЫ БАЗЫ ДАННЫХ
    // ==================================================================

    private static void showDatabaseMenu() {
        TablePrinter.section("ТАБЛИЦА customers");
        TablePrinter.printCustomers(customerService.getAll());

        TablePrinter.section("ТАБЛИЦА orders");
        TablePrinter.printOrders(orderService.getAll());

        TablePrinter.section("СВЯЗЬ ТАБЛИЦ (Customer 1 — N Order)");
        for (Map<String, Object> row : orderService.sumByCustomer()) {
            System.out.printf("  Покупатель %-4s %-28s -> заказов: %-3s сумма: %s руб.%n",
                    row.get("id"), row.get("name"), row.get("orders"),
                    money((BigDecimal) row.get("sum")));
        }
    }

    // ==================================================================
    //  ВВОД ДАННЫХ И ОБРАБОТКА ОШИБОК
    // ==================================================================

    private static String readLine(String prompt) {
        System.out.print(prompt);
        try {
            String line = IN.readLine();
            if (line == null) {
                // Ctrl+Z / Ctrl+D / конец файла ввода — корректное завершение
                System.out.println();
                System.out.println("Ввод завершён. Работа завершена. До встречи!");
                System.exit(0);
            }
            return line.trim();
        } catch (IOException e) {
            throw new RuntimeException("Ошибка чтения: " + e.getMessage());
        }
    }

    private static String readLineOrKeep(String prompt, String current) {
        String value = readLine(prompt + " [" + current + "]: ");
        return value.isEmpty() ? current : value;
    }

    /** Чтение целого числа: текст вместо числа не роняет программу. */
    private static int readInt(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Ошибка: '" + line + "' не является целым числом. Повторите ввод.");
            }
        }
    }

    private static int readIntOrKeep(String prompt, int current) {
        String line = readLine(prompt + " [" + current + "]: ");
        if (line.isEmpty()) {
            return current;
        }
        try {
            return Integer.parseInt(line);
        } catch (NumberFormatException e) {
            System.out.println("Ошибка: '" + line + "' не является целым числом, сохранено: " + current);
            return current;
        }
    }

    /** Чтение суммы: текст вместо числа не роняет программу. */
    private static BigDecimal readBigDecimal(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return new BigDecimal(line.replace(',', '.'));
            } catch (NumberFormatException e) {
                System.out.println("Ошибка: '" + line
                        + "' не является суммой. Введите число, например 1500.50");
            }
        }
    }

    private static BigDecimal readBigDecimalOrKeep(String prompt, BigDecimal current) {
        String line = readLine(prompt + " [" + current + "]: ");
        if (line.isEmpty()) {
            return current;
        }
        try {
            return new BigDecimal(line.replace(',', '.'));
        } catch (NumberFormatException e) {
            System.out.println("Ошибка: '" + line + "' не является суммой, сохранено: " + current);
            return current;
        }
    }

    /** Дата в формате дд.мм.гггг или гггг-мм-дд. */
    private static LocalDate parseDate(String line) {
        String value = line.trim();
        if (value.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return LocalDate.parse(value);
        }
        return LocalDate.parse(value, DATE_FORMAT);
    }

    private static LocalDate readDate(String prompt, boolean emptyMeansToday) {
        while (true) {
            String line = readLine(prompt);
            if (line.isEmpty() && emptyMeansToday) {
                return LocalDate.now();
            }
            try {
                return parseDate(line);
            } catch (DateTimeParseException e) {
                System.out.println("Ошибка: дата вводится в формате дд.мм.гггг, например 15.09.2026");
            }
        }
    }

    private static LocalDate readDate(String prompt, boolean emptyMeansToday, LocalDate keep) {
        String line = readLine(prompt + " [" + keep.format(DATE_FORMAT) + "]: ");
        if (line.isEmpty()) {
            return emptyMeansToday ? LocalDate.now() : keep;
        }
        try {
            return parseDate(line);
        } catch (DateTimeParseException e) {
            System.out.println("Ошибка: дата в формате дд.мм.гггг, сохранено прежнее значение.");
            return keep;
        }
    }

    private static OrderStatus readStatus(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return OrderStatus.fromString(line);
            } catch (IllegalArgumentException e) {
                System.out.println("Ошибка: недопустимый статус. "
                        + "Допустимые значения: CREATED, CONFIRMED, PROCESSING, COMPLETED, CANCELLED");
            }
        }
    }

    private static OrderStatus readStatusOrKeep(String prompt, OrderStatus current) {
        String line = readLine(prompt + " [" + current + "]: ");
        if (line.isEmpty()) {
            return current;
        }
        try {
            return OrderStatus.fromString(line);
        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка: недопустимый статус, сохранено: " + current);
            return current;
        }
    }

    private static DeliveryType readDelivery(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return DeliveryType.fromString(line);
            } catch (IllegalArgumentException e) {
                System.out.println("Ошибка: недопустимый тип доставки. "
                        + "Допустимые значения: PICKUP, COURIER, POST");
            }
        }
    }

    private static DeliveryType readDeliveryOrKeep(String prompt, DeliveryType current) {
        String line = readLine(prompt + " [" + current + "]: ");
        if (line.isEmpty()) {
            return current;
        }
        try {
            return DeliveryType.fromString(line);
        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка: недопустимый тип доставки, сохранено: " + current);
            return current;
        }
    }

    /** Красивый вывод денег: 245 800,00 */
    private static String money(BigDecimal value) {
        if (value == null) {
            return "0,00";
        }
        return String.format(Locale.forLanguageTag("ru-RU"), "%,.2f", value);
    }

    /** Ошибка бизнес-правила: номер правила уже есть в тексте сообщения. */
    private static void printBusinessError(BusinessException e) {
        System.out.println("! " + e.getMessage());
    }
}
