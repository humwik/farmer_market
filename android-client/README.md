# КР4 — Android-клиент «Фермерский рынок»

Android-приложение на Java для информационной системы фермерского рынка.
Работает только через REST API backend КР3 (`farmer_market/backend`), напрямую
к PostgreSQL не подключается.

## Соответствие предметной области

| Student Hub (эталон) | Фермерский рынок |
|---|---|
| `Student` | `Order` — заказ покупателя |
| `Group` | `Customer` — покупатель |
| `StudentStatus` | `OrderStatus` (`CREATED`, `CONFIRMED`, `PROCESSING`, `COMPLETED`, `CANCELLED`) |
| `RiskLevel` (вычисляемый) | `PriorityLevel` — приоритет обработки заказа |
| `StudentNote` | `Note` — заметка менеджера к заказу |
| `TEACHER` | `MANAGER` |
| `/api/students` | `/api/orders` |
| `/api/groups` | `/api/customers` |

## Экраны

- **Вход** (`LoginActivity`) — email и пароль, `clientType: NATIVE`, восстановление
  сессии по refresh-токену, принудительная смена временного пароля.
- **Главное меню** (`MainActivity`) — пользователь, аналитика, заказы, покупатели,
  пользователи и аудит только для ADMIN, смена пароля, выход.
- **Аналитика** (`DashboardActivity`) — всего/активных/в архиве/оплаченных заказов,
  средняя сумма, группировки по покупателям, статусам и приоритету.
- **Заказы** (`OrdersActivity`) — RecyclerView, умный фильтр, серверная пагинация,
  SwipeRefreshLayout, массовые операции, импорт и экспорт CSV, выбор нескольких
  записей.
- **Карточка заказа** (`OrderDetailActivity`) — поля, статус, покупатель, сумма,
  оплата, теги, вычисляемый приоритет, заметки, архивирование, восстановление,
  безвозвратное удаление только ADMIN.
- **Форма заказа** (`OrderEditActivity`) — проверка обязательных полей, справочник
  покупателей, статус, сумма, способ получения, флаг оплаты, теги, `version`.
- **Покупатели** (`CustomersActivity`) — справочник, создание и изменение только
  ADMIN, включение и отключение записи.
- **Пользователи** (`UsersActivity`) и **аудит** (`AuditActivity`) — только ADMIN.

## Технологии

| Компонент | Версия |
|---|---|
| Язык | Java 17 |
| Android Gradle Plugin | 9.5.3 |
| Gradle Wrapper | 9.6.0 |
| compileSdk / targetSdk / minSdk | 36 / 35 / 26 |
| AppCompat, Activity, RecyclerView | 1.7.0, 1.10.1, 1.4.0 |
| Material Components | 1.12.0 |
| Retrofit + Gson Converter | 2.11.0 |
| OkHttp / Gson | 4.12.0 / 2.11.0 |
| JUnit | 4.13.2 |

Для сборки установите Android SDK Platform 36.

## Запуск

Сначала поднимите backend КР3 (Docker Desktop):

```powershell
cd farmer_market
.\backend\start-compose.ps1
```

Проверьте http://localhost:8080/actuator/health, затем откройте каталог
`android-client` в Android Studio.

1. **Gradle JDK**: Settings → Build, Execution, Deployment → Build Tools → Gradle →
   Gradle JDK → JDK 17 (например, `C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot`).
   Встроенный JBR Android Studio может быть новее и не подойти для сборки.
2. Дождитесь Gradle Sync.
3. Запустите эмулятор (`Medium_Phone_API_37.0` или любой API 26+).
4. Запустите конфигурацию `app`.

Адрес backend по умолчанию для debug-сборки:
`http://10.0.2.2:8080/api/` (в эмуляторе `10.0.2.2` — это хост-компьютер).

Для физического устройства:

```powershell
adb reverse tcp:8080 tcp:8080
.\gradlew.bat assembleDebug -PFARMER_MARKET_DEBUG_API_URL=http://127.0.0.1:8080/api/
```

Release-сборка требует HTTPS-адрес через `-PFARMER_MARKET_API_URL=https://...`.

## Сборка и тесты

JDK 17 должен быть указан как `JAVA_HOME` либо выбран в Android Studio.

```powershell
cd farmer_market\android-client
.\gradlew.bat assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat testDebugUnitTest    # unit-тесты
```

Unit-тесты (минимум три по заданию):

| Тест | Что проверяет |
|---|---|
| `PasswordValidatorTest` | политика пароля, запрет логина в пароле |
| `PhoneFormatterTest` | форматтер телефона покупателя `+7-999-999-99-99` |
| `UiTextTest` | локализация ролей, статусов, приоритета и денежной суммы |

## Структура

```
app/src/main/java/ru/mirea/farmermarket/android/
├── FarmerMarketApp.java      composition root
├── model/ApiModels.java      DTO REST API и enum домена
├── net/
│   ├── FarmerMarketApi.java  Retrofit-контракт всех endpoint'ов
│   ├── ApiProvider.java      public и authenticated клиенты
│   ├── AuthInterceptor.java  Bearer JWT + correlation ID
│   ├── RefreshAuthenticator.java  refresh после 401, синхронизация
│   └── ApiErrorUtil.java     разбор JSON ApiError
├── security/
│   ├── SessionManager.java   access JWT только в памяти
│   └── EncryptedTokenStore.java  refresh AES/GCM + Android Keystore
├── ui/                       Activity экранов
│   └── adapter/              RecyclerView-адаптеры
└── util/                     UiText, PhoneMask/PhoneFormatter, PasswordValidator, FileTransferUtil
```

## Безопасность

- Access JWT хранится только в памяти процесса.
- Refresh-токен шифруется AES/GCM ключом Android Keystore и лишь затем попадает
  в SharedPreferences; открытым текстом не хранится.
- Пароль пользователя не сохраняется.
- Пароли и токены не пишутся в Logcat.
- Экраны помечены `FLAG_SECURE` (запрет скриншотов и превью в Recent Apps).
- Cleartext HTTP разрешён только в debug-сборке и только для `10.0.2.2`,
  `localhost`, `127.0.0.1`; release использует HTTPS.
- При выходе локальная сессия очищается; ошибка refresh возвращает на экран входа.

## Возможные проблемы окружения

- **`Could not find or load main class worker.org.gradle.process.internal.worker.GradleWorkerMain`**
  при `testDebugUnitTest` на Windows-аккаунте с кириллицей в пути. Gradle пишет
  classpath тестового JVM в `@argfile` во временном каталоге, и кодировка этого
  файла не совпадает с кодировкой, которую ожидает JVM. Это ограничение Gradle,
  не ошибка проекта. Обход — запустить тесты из `cmd` с кодовой страницей 1251,
  чтобы daemon записал argfile в той же кодировке:
  ```powershell
  cmd /c "chcp 1251 >nul & .\gradlew.bat --stop & .\gradlew.bat testDebugUnitTest"
  ```
  Если это не помогает, можно выполнить сборку по ASCII-пути через junction-ссылки:
  ```powershell
  New-Item -ItemType Junction -Path C:\Tools\gradle-home -Target "$env:USERPROFILE\.gradle"
  New-Item -ItemType Junction -Path C:\AndroidSdk -Target "$env:LOCALAPPDATA\Android\Sdk"
  New-Item -ItemType Junction -Path C:\PKS -Target "C:\Users\Тимоха\PKSsemestr5"
  ```
  затем в `local.properties` указать `sdk.dir=C:/AndroidSdk` и запускать
  `C:\PKS\farmer_market\android-client\gradlew.bat` с `GRADLE_USER_HOME=C:\Tools\gradle-home`.
- **`Failed to find target with hash string 'android-37'`** — установлена только
  предварительная платформа `android-37.0`. Оставьте `compileSdk 36` и установите
  Android SDK Platform 36 через SDK Manager.
- **`sdk.dir` в `local.properties`** зависит от машины и в git не попадает.
  Android Studio обычно перезаписывает его сама.
