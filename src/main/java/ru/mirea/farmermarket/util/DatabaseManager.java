package ru.mirea.farmermarket.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Единственное место в приложении, где знают о подключении к PostgreSQL.
 *
 * <p>Используются три обязательных объекта JDBC:</p>
 * <ul>
 *   <li>{@link Connection}   — соединение с сервером;</li>
 *   <li>{@link PreparedStatement} — параметризованный запрос (защита от SQL-инъекций);</li>
 *   <li>{@link ResultSet}    — результат выборки.</li>
 * </ul>
 */
public final class DatabaseManager {

    private static final String DEFAULT_URL =
            "jdbc:postgresql://localhost:5432/farmer_market";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "postgres";

    private static String url = DEFAULT_URL;
    private static String user = DEFAULT_USER;
    private static String password = DEFAULT_PASSWORD;

    static {
        loadProperties();
        try {
            // Регистрация драйвера в DriverManager (Java 8 / JDBC 4.0)
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(
                    "JDBC-драйвер PostgreSQL не найден в classpath: " + e.getMessage());
        }
    }

    private DatabaseManager() {
    }

    /** Чтение настроек подключения из db.properties (classpath), затем переопределение переменными окружения. */
    private static void loadProperties() {
        Properties props = new Properties();
        try (InputStream in = DatabaseManager.class.getClassLoader()
                .getResourceAsStream("db.properties")) {
            if (in != null) {
                props.load(in);
                url = props.getProperty("db.url", url);
                user = props.getProperty("db.user", user);
                password = props.getProperty("db.password", password);
            }
        } catch (IOException e) {
            System.err.println("[DatabaseManager] db.properties не прочитан, используются значения по умолчанию");
        }
        if (System.getenv("DB_URL") != null) {
            url = System.getenv("DB_URL");
        }
        if (System.getenv("DB_USER") != null) {
            user = System.getenv("DB_USER");
        }
        if (System.getenv("DB_PASSWORD") != null) {
            password = System.getenv("DB_PASSWORD");
        }
    }

    /**
     * Новое соединение с базой данных.
     * Каждый вызывающий обязан закрыть его через try-with-resources.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Проверка доступности базы: маленький параметризованный запрос.
     *
     * @throws SQLException если сервер недоступен
     */
    public static boolean isAvailable() {
        String sql = "SELECT 1";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Создание схемы и наполнение тестовыми данными, если таблиц ещё нет.
     * SQL лежит в папке sql/ и подключается как ресурс Maven.
     */
    public static void ensureSchema() throws SQLException {
        if (tableExists("customers") && tableExists("orders")) {
            return;
        }
        executeScript("sql/schema.sql");
        executeScript("sql/seed.sql");
        System.out.println("[DatabaseManager] Схема базы данных создана, тестовые данные загружены.");
    }

    private static boolean tableExists(String table) {
        String sql = "SELECT 1 FROM information_schema.tables "
                + "WHERE table_schema = ? AND table_name = ?";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "public");
            statement.setString(2, table);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Выполнение SQL-скрипта из ресурсов класса или из папки sql/ проекта.
     * Каждая команда выполняется через Statement.execute(sql) в одной транзакции.
     */
    private static void executeScript(String resourcePath) throws SQLException {
        String script = readScript(resourcePath);
        if (script == null || script.trim().isEmpty()) {
            return;
        }
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                for (String command : splitSql(script)) {
                    statement.execute(command);
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    /** SQL-скрипт можно прочитать из classpath либо напрямую из файловой системы. */
    private static String readScript(String resourcePath) {
        try (InputStream in = DatabaseManager.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                return new String(readAll(in), StandardCharsets.UTF_8);
            }
            Path path = Paths.get(resourcePath);
            if (Files.exists(path)) {
                return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            System.err.println("[DatabaseManager] Не удалось прочитать скрипт " + resourcePath);
        }
        return null;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** Разбиение скрипта на отдельные SQL-команды с учётом точек с запятой в строках и комментариев. */
    private static String[] splitSql(String script) {
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\r?\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("--")) {
                continue;
            }
            cleaned.append(line).append('\n');
        }
        return cleaned.toString().split(";");
    }
}
