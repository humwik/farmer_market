# Farmer Market — JavaFX-клиент (КР2)

Настольное приложение на **JavaFX** для работы с заказами «Фермерского рынка».
Подключается к PostgreSQL **напрямую через JDBC** к базе `farmer_market`, созданной в **КР1**
(общие классы model/repository/service/util переиспользуются из корня проекта — без копирования).

## Требования

- Java **21** (в проекте задано `maven.compiler.release=21`)
- Maven **3.9+**
- запущенный **PostgreSQL** с базой `farmer_market` (создаётся автоматически из `sql/`, если отсутствует)

## Запуск

```powershell
cd javafx-client
.\run.ps1          # либо: mvn javafx:run
```

Параметры подключения — `src/main/resources/db.properties`
(переопределяются переменными окружения `DB_URL`, `DB_USER`, `DB_PASSWORD`).
Пароль в исходном коде не хардкодится.

## Что реализовано

| Требование КР2 | Где в проекте |
|---|---|
| Главное окно (просмотр, добавление, редактирование, удаление с подтверждением, поиск, фильтры, сортировка, обновление, статистика, экспорт) | `fxml/main-window.fxml` + `MainWindowController` |
| Таблица `TableView` + `ObservableList` | `ordersTable`, `customersTable` |
| CRUD через диалоговые окна | `order-dialog.fxml`, `customer-dialog.fxml` |
| Связанные сущности выбираются из списка (не id руками) | `ComboBox<Customer>` в диалоге заказа |
| Валидация до сохранения + понятные сообщения | контроллеры диалогов (`errorLabel`) |
| Бизнес-правила №1–№5 (общие с КР1) | `service/OrderService` |
| Поиск: номер заказа / дата / имя покупателя | `OrderRepository.findByCriteria` (один `PreparedStatement`) |
| Фильтры: статус, тип доставки | тот же запрос (SQL-параметры) |
| Сортировка: по дате, по сумме (± направление) | `OrderService.sort` — Stream API + Comparator |
| Статистика: 11 показателей + агрегат по покупателям | `statistics-window.fxml` + `StatisticsController` |
| Экспорт `.xlsx`/`.csv` через **FileChooser** | `onExport()` + интерфейс `Exporter` (полиморфизм) |
| FXML ключевых окон | `src/main/resources/fxml/*.fxml` |
| CSS-оформление | `src/main/resources/css/app.css` |
| Слои Controller → Service → Repository → Database | пакеты `fx`, `service`, `repository`, БД |

## Структура

```
javafx-client/
├── pom.xml                     # Java 21, JavaFX 21, PostgreSQL JDBC, POI
├── run.ps1
└── src/main/
    ├── java/ru/mirea/farmermarket/
    │   ├── fx/                 # Application (Stage/Scene)
    │   └── fx/controller/      # контроллеры FXML-окон
    └── resources/
        ├── db.properties       # JDBC-подключение
        ├── fxml/               # main-window, order-dialog, customer-dialog, statistics-window
        └── css/app.css
```

Слой данных (`model`, `repository`, `service`, `exception`, `util`) подключается из
`../src/main/java` плагином `build-helper-maven-plugin` — **единая кодовая база с КР1**,
SQL и бизнес-правила не дублируются.
