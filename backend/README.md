# Фермерский рынок — backend и web-интерфейс (КР3)

REST backend информационной системы «Фермерский рынок» на Spring Boot 3, Java 21,
PostgreSQL, Flyway, Spring Security с JWT, Swagger и статическим web-интерфейсом.
Построен по образцу проекта Student Hub: та же структура пакетов и те же механизмы,
но с понятиями выбранной темы.

Продолжает КР1 (база `customers` и `orders`) и служит API для JavaFX-клиента (КР2)
и Android-приложения (КР4).

## Соответствие терминов Student Hub и темы

| Student Hub | Фермерский рынок | Класс |
|---|---|---|
| Student (основная сущность) | Заказ покупателя | `domain/CustomerOrder` (таблица `orders`) |
| StudyGroup (справочник) | Покупатель | `domain/Customer` (таблица `customers`) |
| StudentStatus | Статус заказа | `domain/OrderStatus` |
| RiskLevel (расчётный показатель) | Приоритет обработки | `domain/PriorityLevel`, `service/PriorityCalculator` |
| StudentNote | Заметка к заказу | `domain/OrderNote` (таблица `order_note`) |
| student_tag | order_tag | `CustomerOrder.tags` (таблица `order_tag`) |
| UserAccount, RefreshSession, AuditEvent, AnalyticsResponse | без изменений | — |

Доставка (`DeliveryType`: PICKUP, COURIER, POST) взята из КР1 и используется как
дополнительный признак для фильтра и приоритета.

## Структура

```text
backend/
├── pom.xml
├── docker-compose.yml            — PostgreSQL 17 и Spring Boot (маркер FARMER_MARKET_COMPOSE_V1)
├── init-env.ps1                  — создаёт ../.env с новыми секретами
├── start-compose.ps1 / stop-compose.ps1 / verify-compose.ps1
└── src/main/
    ├── java/ru/mirea/farmermarket/
    │   ├── controller/           — REST-контроллеры
    │   ├── service/              — бизнес-логика, правила, CSV, аналитика, аудит
    │   ├── repository/           — Spring Data JPA
    │   ├── domain/               — JPA-сущности и enum
    │   ├── dto/                  — входные и выходные модели API
    │   ├── security/             — JWT, роли, текущий пользователь, пароли
    │   ├── filter/               — умный фильтр заказов (разбор и Specification)
    │   ├── error/                — единый формат ошибок
    │   ├── config/               — Spring Security, OpenAPI, параметры приложения
    │   └── web/                  — correlation ID, пагинация, метаданные запроса
    └── resources/
        ├── application.yml
        ├── db/migration/         — миграции Flyway V1…V5
        └── static/               — web-интерфейс (index.html, app.js, styles.css, errors/)
```

## Миграции Flyway

| Версия | Содержание |
|---|---|
| V1 | Учётные записи, роли, refresh-сессии |
| V2 | Таблицы КР1 `customers` и `orders` (SERIAL-идентификаторы, CHECK, FK) |
| V3 | Расширение КР1: UUID, `order_number`, `paid`, `priority`, архив, аудит, версия |
| V4 | Теги `order_tag`, заметки `order_note`, журнал `audit_event`, индексы |
| V5 | Демо-данные КР1: 6 покупателей и 12 заказов |

Hibernate работает с `ddl-auto: validate`: схема меняется только миграциями.

## Бизнес-правила

Сообщения ошибок содержат номер правила.

| № | Правило | Где |
|---|---|---|
| 1 | Заказ оформляется только для существующего активного покупателя | `OrderService.requireActiveCustomer` |
| 2 | Сумма заказа больше 0 и не больше 1 000 000 | `OrderService.normalizeTotal` и DTO |
| 3 | Завершённый или отменённый заказ нельзя изменить | `OrderService.assertEditable` |
| 4 | Завершить можно только оплаченный заказ | `OrderService.validateStatusRules` |
| 5 | Завершённый заказ нельзя архивировать или удалить безвозвратно | `OrderService.archiveInternal`, `permanentDelete` |

Дополнительно: номер заказа уникален (409), версия `version` проверяется при изменении (409).

## Вычисляемый показатель: приоритет

`PriorityCalculator` рассчитывает приоритет на сервере при каждом сохранении:

1. завершённый или отменённый заказ — `NOT_APPLICABLE`;
2. неоплаченный заказ на сумму от 5000 — `URGENT`;
3. любой неоплаченный заказ — `HIGH`;
4. курьерский заказ в обработке — `HIGH`;
5. оплаченный заказ до 1000 — `LOW`;
6. иначе — `NORMAL`.

Тот же расчёт выполняется в миграции V3 для существующих строк.

## Умный фильтр

Строка поиска в `GET /api/orders?q=…`. Ключи на русском и английском:

```text
покупатель:Иванов статус:подтвержден оплачен:нет приоритет:высокий доставка:курьер
сумма>=1000 тег:срочно архив:все Иванов
```

- свободный текст ищет по номеру, комментарию, имени и email покупателя;
- `статус`, `оплачен`, `приоритет`, `доставка`, `тег`, `архив` — типизированные условия;
- `сумма` с операторами `<`, `<=`, `=`, `>=`, `>` — числовой фильтр;
- по умолчанию архивные заказы скрыты, `архив:все` показывает все.

Значения передаются в JPA Criteria как параметры. Конкатенации SQL/JPQL нет.

Сортировка через `sort=` по полям `number`, `date`, `total`, `customer`, `status`,
`priority`, `updated`. Размер страницы ограничен 1…100.

## REST API

| Метод | Путь | Роли |
|---|---|---|
| POST | `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout` | публичные |
| GET | `/api/auth/me`, POST `/api/auth/change-password`, `/api/auth/change-initial-password` | любой вошедший |
| GET | `/api/orders` — список с поиском и пагинацией | VIEWER, MANAGER, ADMIN |
| GET | `/api/orders/{id}` | VIEWER, MANAGER, ADMIN |
| POST | `/api/orders` — создание | MANAGER, ADMIN |
| PUT | `/api/orders/{id}` — изменение (нужен `version`) | MANAGER, ADMIN |
| DELETE | `/api/orders/{id}` — архив | MANAGER, ADMIN |
| POST | `/api/orders/{id}/restore` — из архива | MANAGER, ADMIN |
| DELETE | `/api/orders/{id}/permanent` — безвозвратно, заголовок `X-Confirm-Delete` | ADMIN |
| POST | `/api/orders/bulk` — ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG | MANAGER, ADMIN |
| POST | `/api/orders/import/preview`, `/api/orders/import/apply` — CSV | MANAGER, ADMIN |
| GET | `/api/orders/export?q=…` — CSV с учётом фильтра | MANAGER, ADMIN |
| GET, POST, PUT, DELETE | `/api/orders/{id}/notes[/{noteId}]` | MANAGER, ADMIN |
| GET | `/api/customers?activeOnly=` — справочник | VIEWER, MANAGER, ADMIN |
| POST, PUT | `/api/customers[/{id}]` — создание и изменение | ADMIN |
| PATCH | `/api/customers/{id}/active?active=&version=` — включение и отключение | ADMIN |
| GET | `/api/analytics/summary` — сводка и группировки | VIEWER, MANAGER, ADMIN |
| GET, POST, PUT | `/api/admin/users[/{id}]`, POST `/api/admin/users/{id}/reset-password` | ADMIN |
| GET | `/api/admin/audit` — журнал аудита | ADMIN |

CSV: заголовки `orderNumber,customerEmail,orderDate,status,totalPrice,deliveryType,paid,comment,tags`.
Режимы импорта: `CREATE_ONLY` (только новые) и `UPSERT_BY_EXTERNAL_ID` (обновление по номеру заказа).

## Запуск через Docker (основной способ)

Docker Desktop должен быть запущен. Из корня `farmer_market/`:

```powershell
.\backend\init-env.ps1              # один раз: создаёт .env с секретами
.\backend\start-compose.ps1         # PostgreSQL и Spring Boot
```

Эквивалентная команда Compose:

```powershell
docker compose --env-file .env -f backend/docker-compose.yml up -d --wait
```

| Назначение | Адрес |
|---|---|
| Web-интерфейс | http://localhost:8080/ |
| Swagger UI (только ADMIN) | http://localhost:8080/swagger-ui.html |
| REST API | http://localhost:8080/api |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |
| PostgreSQL | `jdbc:postgresql://localhost:55432/farmer_market` |

Логин администратора — `BOOTSTRAP_ADMIN_EMAIL` из `.env`, временный пароль выводит `init-env.ps1`.
После первого входа система требует заменить его. Данные PostgreSQL хранятся в volume
`farmer_market_postgres`, поэтому `stop-compose.ps1` (`docker compose down`) их не удаляет.

## Локальный запуск без Docker

Нужна PostgreSQL на `localhost:5432` с базой `farmer_market` (как в КР1):

```powershell
cd backend
.\run.ps1
```

## Тесты

```powershell
cd backend
mvn test
```

Тесты используют H2 (профиль `test`) и проверяют:

- `ContextSmokeTest` — загрузка полного Spring-контекста;
- `PriorityCalculatorTest` — вычисляемый приоритет и правила расчёта;
- `OrderFilterParserTest` — русский и английский умный фильтр, операторы суммы, ошибки ввода;
- `PasswordPolicyTest` — политика паролей;
- `AuthIntegrationTest` — роли, временный пароль, ротация refresh, cookie, блокировка перебора;
- `OrderRulesIntegrationTest` — правила 1–4, сортировка по версии, архив и восстановление, поиск через API.
