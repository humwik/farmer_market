# Файлы для набивания в блокноте

Каждый блок — **полный готовый файл**. Сохрани как указано, проверяй:
`javac AbstractDemo.java` → `java AbstractDemo`.
В одной папке может быть только один `public`-класс, поэтому остальные классы без `public`.

---

## 1. AbstractDemo.java — абстрактный класс + вызов

```java
// Абстрактный класс: чертёж, сам по себе объект не создаётся
abstract class Animal {

    private String name;                     // инкапсуляция

    public Animal(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    // Обычный метод-каркас: вызывает абстрактный, но чей — решит объект
    public void hello() {
        System.out.println(getName() + " говорит: " + sound());
    }

    // Абстрактные методы: тела нет, обязаны реализовать все наследники
    public abstract String sound();
    public abstract String kind();
}

class Dog extends Animal {
    public Dog(String name) { super(name); }

    @Override public String sound() { return "гав"; }
    @Override public String kind()   { return "собака"; }
}

class Cat extends Animal {
    public Cat(String name) { super(name); }

    @Override public String sound() { return "мяу"; }
    @Override public String kind()   { return "кошка"; }
}

public class AbstractDemo {
    public static void main(String[] args) {

        // Animal a = new Animal("X");        // ОШИБКА: abstract создать нельзя

        Animal[] zoo = { new Dog("Бобик"), new Cat("Мурка") };

        for (Animal a : zoo) {                 // полиморфизм
            a.hello();                         // общий метод
            System.out.println("   вид: " + a.kind());
        }

        Animal one = new Dog("Шарик");
        System.out.println(one.getName() + " -> " + one.sound());
    }
}
```

Вывод:
```
Бобик говорит: гав
   вид: собака
Мурка говорит: мяу
   вид: кошка
Шарик -> гав
```

---

## 2. OopDemo1.java — класс, инкапсуляция, конструктор, объект

```java
class Product {
    private String title;                     // private — инкапсуляция
    private double price;

    public Product(String title, double price) {
        if (title == null || title.isEmpty()) {
            throw new IllegalArgumentException("Название пустое");
        }
        if (price < 0) {
            throw new IllegalArgumentException("Цена меньше нуля");
        }
        this.title = title;
        this.price = price;
    }

    public String getTitle() { return title; }

    public void setPrice(double price) {
        if (price < 0) {
            throw new IllegalArgumentException("Цена меньше нуля");
        }
        this.price = price;
    }

    public double getPrice() { return price; }

    @Override
    public String toString() {
        return title + " - " + price + " руб.";
    }
}

public class OopDemo1 {
    public static void main(String[] args) {
        Product p = new Product("Молоко", 89.5);
        p.setPrice(95);                       // только через метод — данные под защитой
        System.out.println(p);
        // p.price = -100;                    // ОШИБКА: поле private
    }
}
```

---

## 3. OopDemo2.java — наследование, @Override, полиморфизм

```java
class Employee {
    private String name;
    private double salary;

    public Employee(String name, double salary) {
        this.name = name;
        this.salary = salary;
    }

    public String getName() { return name; }
    public double getSalary() { return salary; }

    public double bonus() {                    // базовая реализация
        return salary * 0.05;
    }

    @Override
    public String toString() {
        return name + " (бонус " + bonus() + " руб.)";
    }
}

class Manager extends Employee {
    private int subordinates;

    public Manager(String name, double salary, int subordinates) {
        super(name, salary);                   // вызов конструктора родителя
        this.subordinates = subordinates;
    }

    @Override
    public double bonus() {                    // своё поведение
        return getSalary() * 0.10 + subordinates * 1000;
    }
}

public class OopDemo2 {
    public static void main(String[] args) {
        // одна переменная родительского типа — разные объекты
        Employee[] staff = {
                new Employee("Иванов", 50000),
                new Manager("Петров", 80000, 5)
        };

        for (Employee e : staff) {
            System.out.println(e);             // вызовется СВОЙ bonus()
        }
    }
}
```

Вывод:
```
Иванов (бонус 2500.0 руб.)
Петров (бонус 13000.0 руб.)
```

---

## 4. OopDemo3.java — enum, свои исключения, try/catch/finally

```java
enum Priority {
    LOW("Низкий"), MEDIUM("Средний"), HIGH("Высокий");

    private final String label;

    Priority(String label) {                   // конструктор enum
        this.label = label;
    }

    public String getLabel() { return label; }

    public static Priority fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Значение не задано");
        }
        return Priority.valueOf(value.trim().toUpperCase());
    }
}

class TaskException extends RuntimeException {  // своё исключение
    public TaskException(String message) {
        super(message);
    }
}

public class OopDemo3 {
    public static void main(String[] args) {
        try {
            Priority p = Priority.fromString("high");
            System.out.println("Приоритет: " + p.getLabel());
            checkPriority(p);
        } catch (TaskException e) {
            System.out.println("Ошибка правила: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("Плохой ввод: " + e.getMessage());
        } finally {
            System.out.println("finally — всегда, даже после ошибки");
        }

        try {
            Priority.fromString("мусор");       // valueOf бросит исключение
        } catch (IllegalArgumentException e) {
            System.out.println("Поймали: " + e.getMessage());
        }
    }

    static void checkPriority(Priority p) {
        if (p == Priority.LOW) {
            throw new TaskException("Приоритет LOW требует ручного разбора");
        }
    }
}
```

---

## 5. OopDemo4.java — коллекции, Comparator, Stream API

```java
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class OopDemo4 {
    public static void main(String[] args) {

        List<String> names = new ArrayList<>();
        names.add("Иван");
        names.add("Пётр");
        names.add("Александр");
        names.add("Ольга");
        System.out.println("До:    " + names);

        // Сортировка анонимным классом
        Collections.sort(names, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return a.length() - b.length();
            }
        });
        System.out.println("После: " + names);

        // То же лямбдой
        names.sort((a, b) -> b.length() - a.length());
        System.out.println("Лямбда: " + names);

        // Map
        Map<String, Integer> ages = new HashMap<>();
        ages.put("Иван", 30);
        ages.put("Ольга", 25);
        for (Map.Entry<String, Integer> e : ages.entrySet()) {
            System.out.println(e.getKey() + " -> " + e.getValue());
        }

        // Stream API
        List<String> result = names.stream()
                .filter(n -> n.length() > 4)
                .sorted(Comparator.comparing(String::length).reversed())
                .collect(Collectors.toList());
        System.out.println("Stream: " + result);
    }
}
```

---

## 6. InterfaceDemo.java — интерфейс, default-метод, полиморфизм, generic

```java
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// ---- обычный интерфейс ----
interface Printer {
    void print(String text);                       // абстрактный метод

    default void println(String text) {            // default — уже с телом (с Java 8)
        print(text + "\n");
    }
}

class ConsolePrinter implements Printer {
    @Override
    public void print(String text) {
        System.out.print(text);
    }
}

class BufferPrinter implements Printer {
    private StringBuilder buffer = new StringBuilder();

    @Override
    public void print(String text) {
        buffer.append(text);
    }

    public String getResult() {
        return buffer.toString();
    }
}

// ---- обобщённый интерфейс (как Repository<T> в проекте) ----
interface Repository<T> {
    void add(int id, T value);
    T findById(int id);
    List<T> findAll();
}

class InMemoryRepository implements Repository<String> {
    private Map<Integer, String> data = new HashMap<>();

    @Override
    public void add(int id, String value) {
        data.put(id, value);
    }

    @Override
    public String findById(int id) {
        return data.get(id);
    }

    @Override
    public List<String> findAll() {
        return new ArrayList<>(data.values());
    }
}

public class InterfaceDemo {
    public static void main(String[] args) {

        // Полиморфизм: переменная типа интерфейса
        Printer p1 = new ConsolePrinter();
        Printer p2 = new BufferPrinter();

        p1.println("В консоль");
        p2.println("В буфер");
        System.out.println("Итог буфера: " + ((BufferPrinter) p2).getResult());

        // Обобщённый интерфейс
        Repository<String> repo = new InMemoryRepository();
        repo.add(1, "Иванов");
        repo.add(2, "Петров");
        System.out.println("Все: " + repo.findAll());
        System.out.println("№2:  " + repo.findById(2));
    }
}
```

Вывод:
```
В консоль
Итог буфера: В буфер
Все: [Иванов, Петров]
№2:  Петров
```

---

## 7. JdbcDemo.java — JDBC: подключение, INSERT, SELECT

```java
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class JdbcDemo {

    public static void main(String[] args) {

        String url      = "jdbc:postgresql://localhost:5432/farmer_market";
        String user     = "postgres";
        String password = "postgres";

        // try-with-resources: всё закроется автоматически
        try (Connection connection = DriverManager.getConnection(url, user, password)) {

            // ---------- INSERT ----------
            String insertSql =
                    "INSERT INTO customers (name, phone, email) VALUES (?, ?, ?)";

            try (PreparedStatement ps =
                         connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, "Тестовый Пользователь");
                ps.setString(2, "+7-000-000-00-00");
                ps.setString(3, "test@example.com");
                ps.executeUpdate();                       // выполняет INSERT/UPDATE/DELETE

                try (ResultSet keys = ps.getGeneratedKeys()) {   // выданный SERIAL id
                    if (keys.next()) {
                        System.out.println("Создана запись id = " + keys.getInt(1));
                    }
                }
            }

            // ---------- SELECT ----------
            String selectSql =
                    "SELECT id, name FROM customers WHERE LOWER(name) LIKE LOWER(?) ORDER BY id";

            try (PreparedStatement ps = connection.prepareStatement(selectSql)) {
                ps.setString(1, "%тест%");                // параметр, а не конкатенация

                try (ResultSet rs = ps.executeQuery()) {  //.executeQuery — для SELECT
                    while (rs.next()) {                   // курсор по строкам
                        System.out.println(rs.getInt("id") + " - " + rs.getString("name"));
                    }
                }
            }

        } catch (SQLException e) {
            System.out.println("Ошибка базы данных: " + e.getMessage());
        }
    }
}
```

### Statement vs PreparedStatement (пишут почти всегда)

```java
// НЕПРАВИЛЬНО: SQL-инъекция + запрос компилируется каждый раз
Statement st = connection.createStatement();
ResultSet rs = st.executeQuery(
        "SELECT * FROM customers WHERE phone = '" + phone + "'");

// ПРАВИЛЬНО: параметры, безопасность, кэш плана запроса
String sql = "SELECT * FROM customers WHERE phone = ?";
PreparedStatement ps = connection.prepareStatement(sql);
ps.setString(1, phone);
ResultSet rs = ps.executeQuery();
```

### Три объекта JDBC (назовут наизусть)

| Объект | Роль |
|---|---|
| `Connection` | соединение с сервером |
| `PreparedStatement` | подготовленный параметризованный запрос |
| `ResultSet` | курсор результата (`rs.next()`, `rs.getInt()`, `rs.getString()`) |

---

## Порядок отработки

1. Набрать файл 1 (абстрактный класс) — закрыть пример, запустить.
2. Файлы 2–5 (ООП) — по одному, проверять `javac`/`java`.
3. Файл 6 (интерфейсы) — особенно `default` и `Repository<T>`.
4. Файл 7 (JDBC) — набить 2 раза: сначала INSERT, потом SELECT.
5. Через день повторить с нуля без примера.
