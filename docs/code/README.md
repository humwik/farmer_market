# Разбор кода по файлам — индекс

> Папка `docs/code/` содержит отдельный конспект на каждый файл проекта.
> Формат: назначение → построчный разбор (каждая строка входит в блок) →
> таблица переменных и объектов → связи с другими файлами → вопросы защиты.

## Как читать

1. Начни с [`00-architecture.md`](00-architecture.md) — там общая схема,
   кто с кем общается и как проходит запрос от кнопки до PostgreSQL.
2. Затем открывай файл, который разбираешь.
3. В каждом конспекте есть таблица «Переменные и объекты» — по ней удобно
   отвечать на вопрос «что это за переменная и куда она идёт».
4. В конце файла — мини-диаграмма связей именно этого класса.

## Статус конспектов

### Общий слой (КР1)

| Файл | Конспект | Статус |
|---|---|---|
| `util/DatabaseManager.java` | [`DatabaseManager.md`](DatabaseManager.md) | ✅ готов |
| `model/Customer.java` | [`Customer.md`](Customer.md) | ✅ готов |
| `model/Order.java` | [`Order.md`](Order.md) | ✅ готов |
| `model/OrderStatus.java` | [`OrderStatus.md`](OrderStatus.md) | ✅ готов |
| `model/DeliveryType.java` | [`DeliveryType.md`](DeliveryType.md) | ✅ готов |
| `repository/Repository.java` | [`Repository.md`](Repository.md) | ✅ готов |
| `repository/CustomerRepository.java` | [`CustomerRepository.md`](CustomerRepository.md) | ✅ готов |
| `repository/OrderRepository.java` | [`OrderRepository.md`](OrderRepository.md) | ✅ готов |
| `service/CustomerService.java` | [`CustomerService.md`](CustomerService.md) | ✅ готов |
| `service/OrderService.java` | [`OrderService.md`](OrderService.md) | ✅ готов |
| `service/OrderStatistics.java` | [`OrderStatistics.md`](OrderStatistics.md) | ✅ готов |
| `exception/BusinessException.java` | `BusinessException.md` | ⏳ партия 3 |
| `exception/EntityNotFoundException.java` | `EntityNotFoundException.md` | ⏳ партия 3 |
| `util/Exporter.java` | `Exporter.md` | ⏳ партия 3 |
| `util/ExcelExporter.java` | `ExcelExporter.md` | ⏳ партия 3 |
| `util/CsvExporter.java` | `CsvExporter.md` | ⏳ партия 3 |
| `util/TablePrinter.java` | `TablePrinter.md` | ⏳ партия 3 |
| `Main.java` (КР1) | `Main.md` | ⏳ партия 3 |

### JavaFX-приложение (КР2)

| Файл | Конспект | Статус |
|---|---|---|
| `FarmerMarketFxApplication.java` | `FarmerMarketFxApplication.md` | ⏳ партия 4 |
| `controller/MainWindowController.java` | `MainWindowController.md` | ⏳ партия 4 |
| `controller/OrderDialogController.java` | `OrderDialogController.md` | ⏳ партия 4 |
| `controller/CustomerDialogController.java` | `CustomerDialogController.md` | ⏳ партия 4 |
| `controller/StatisticsController.java` | `StatisticsController.md` | ⏳ партия 4 |
| `fxml/main-window.fxml` | `main-window-fxml.md` | ⏳ партия 5 |
| `fxml/order-dialog.fxml` | `order-dialog-fxml.md` | ⏳ партия 5 |
| `fxml/customer-dialog.fxml` | `customer-dialog-fxml.md` | ⏳ партия 5 |
| `fxml/statistics-window.fxml` | `statistics-window-fxml.md` | ⏳ партия 5 |
| `css/app.css` | `app-css.md` | ⏳ партия 5 |

### Сборка, SQL, скрипты

| Файл | Конспект | Статус |
|---|---|---|
| `javafx-client/pom.xml` | `javafx-pom.md` | ⏳ партия 6 |
| `pom.xml` (корень) | `kr1-pom.md` | ⏳ партия 6 |
| `sql/schema.sql` | `schema-sql.md` | ⏳ партия 6 |
| `sql/seed.sql` | `seed-sql.md` | ⏳ партия 6 |
| `reset-db.ps1` | `reset-db.md` | ⏳ партия 6 |
| `run.ps1` (КР1) | `kr1-run.md` | ⏳ партия 6 |
| `javafx-client/run.ps1` | `javafx-run.md` | ⏳ партия 6 |
| `test-input.txt` | `test-input.md` | ⏳ партия 6 |

## Соглашение об объяснении

- **Строки** указаны как в исходном файле (номера из редактора).
- Одинаковые по смыслу строки (например, блок `import`) объединены в один
  диапазон, но **каждая строка входит в какой-то диапазон** — пропусков нет.
- Для каждой переменной указано: тип, смысл, откуда приходит значение,
  куда уходит дальше.
- Схемы связей — в конце каждого конспекта и в `00-architecture.md`.

## Связанные документы

- [`../kr2-code-walkthrough.md`](../kr2-code-walkthrough.md) — большой
  учебный разбор «от запуска до экспорта» с заданиями.
- [`../defense-preparation.md`](../defense-preparation.md) — вопросы защиты КР1.
- [`../practice-files.md`](../practice-files.md) — практические файлы КР1.
