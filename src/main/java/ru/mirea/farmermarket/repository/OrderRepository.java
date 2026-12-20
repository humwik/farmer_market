package ru.mirea.farmermarket.repository;

import ru.mirea.farmermarket.model.DeliveryType;
import ru.mirea.farmermarket.model.Order;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.util.DatabaseManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Репозиторий заказов (основная сущность).
 * Реализует интерфейс {@link Repository} → демонстрация полиморфизма.
 * Здесь сосредоточены все SQL-запросы: поиск, фильтрация, сортировка, статистика.
 */
public class OrderRepository implements Repository<Order> {

    private static final String COLUMNS =
            "id, customer_id, order_date, status, total_price, delivery_type, comment";

    private static final String SQL_INSERT =
            "INSERT INTO orders (customer_id, order_date, status, total_price, delivery_type, comment) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_UPDATE =
            "UPDATE orders SET customer_id = ?, order_date = ?, status = ?, total_price = ?, "
                    + "delivery_type = ?, comment = ? WHERE id = ?";
    private static final String SQL_SELECT_BY_ID =
            "SELECT " + COLUMNS + " FROM orders WHERE id = ?";
    private static final String SQL_SELECT_ALL =
            "SELECT " + COLUMNS + " FROM orders ORDER BY id";
    private static final String SQL_DELETE =
            "DELETE FROM orders WHERE id = ?";
    private static final String SQL_COUNT =
            "SELECT COUNT(*) FROM orders";

    // --- Поиск (минимум 2 способа, здесь реализовано 3) ---
    private static final String SQL_FIND_BY_CUSTOMER =
            "SELECT " + COLUMNS + " FROM orders WHERE customer_id = ? ORDER BY order_date";
    private static final String SQL_FIND_BY_DATE =
            "SELECT " + COLUMNS + " FROM orders WHERE order_date = ? ORDER BY id";
    private static final String SQL_FIND_BY_ID_RANGE =
            "SELECT " + COLUMNS + " FROM orders WHERE id BETWEEN ? AND ? ORDER BY id";

    // --- Фильтрация (минимум 2 фильтра, здесь реализовано 3) ---
    private static final String SQL_FILTER_BY_STATUS =
            "SELECT " + COLUMNS + " FROM orders WHERE status = ? ORDER BY order_date";
    private static final String SQL_FILTER_BY_DELIVERY =
            "SELECT " + COLUMNS + " FROM orders WHERE delivery_type = ? ORDER BY order_date";
    private static final String SQL_FILTER_BY_PRICE =
            "SELECT " + COLUMNS + " FROM orders WHERE total_price BETWEEN ? AND ? ORDER BY total_price";

    // --- Статистика: агрегатные функции SQL ---
    private static final String SQL_COUNT_BY_STATUS =
            "SELECT COUNT(*) FROM orders WHERE status = ?";
    private static final String SQL_SUM_PRICE =
            "SELECT COALESCE(SUM(total_price), 0), COALESCE(AVG(total_price), 0), "
                    + "COALESCE(MIN(total_price), 0), COALESCE(MAX(total_price), 0) FROM orders";

    // --- JOIN + GROUP BY: заказы покупателей ---
    private static final String SQL_SUM_BY_CUSTOMER =
            "SELECT c.id, c.name, COUNT(o.id) AS orders_count, COALESCE(SUM(o.total_price), 0) AS sum_price "
                    + "FROM customers c LEFT JOIN orders o ON o.customer_id = c.id "
                    + "GROUP BY c.id, c.name ORDER BY sum_price DESC";

    @Override
    public Order save(Order order) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            setOrderParams(statement, order, false);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    order.setId(keys.getInt(1));
                }
            }
            return order;
        }
    }

    @Override
    public boolean update(Order order) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_UPDATE)) {

            setOrderParams(statement, order, true);
            return statement.executeUpdate() > 0;
        }
    }

    @Override
    public Optional<Order> findById(int id) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SELECT_BY_ID)) {

            statement.setInt(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Order> findAll() throws SQLException {
        return query(SQL_SELECT_ALL, stmt -> {
        });
    }

    @Override
    public boolean delete(int id) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_DELETE)) {

            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    @Override
    public long count() throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_COUNT);
             ResultSet rs = statement.executeQuery()) {

            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    // ------------------------------------------------------------------
    //  ПОИСК
    // ------------------------------------------------------------------

    /** Поиск заказов по идентификатору покупателя. */
    public List<Order> findByCustomerId(int customerId) throws SQLException {
        return query(SQL_FIND_BY_CUSTOMER, stmt -> stmt.setInt(1, customerId));
    }

    /** Поиск заказов по дате оформления. */
    public List<Order> findByDate(LocalDate date) throws SQLException {
        return query(SQL_FIND_BY_DATE, stmt -> stmt.setDate(1, Date.valueOf(date)));
    }

    /** Поиск заказов по диапазону номеров (для демонстрации поиска по номеру заказа). */
    public List<Order> findByIdRange(int from, int to) throws SQLException {
        return query(SQL_FIND_BY_ID_RANGE, stmt -> {
            stmt.setInt(1, from);
            stmt.setInt(2, to);
        });
    }

    // ------------------------------------------------------------------
    //  ФИЛЬТРАЦИЯ
    // ------------------------------------------------------------------

    public List<Order> filterByStatus(OrderStatus status) throws SQLException {
        return query(SQL_FILTER_BY_STATUS, stmt -> stmt.setString(1, status.name()));
    }

    public List<Order> filterByDeliveryType(DeliveryType type) throws SQLException {
        return query(SQL_FILTER_BY_DELIVERY, stmt -> stmt.setString(1, type.name()));
    }

    public List<Order> filterByPriceRange(BigDecimal from, BigDecimal to) throws SQLException {
        return query(SQL_FILTER_BY_PRICE, stmt -> {
            stmt.setBigDecimal(1, from);
            stmt.setBigDecimal(2, to);
        });
    }

    // ------------------------------------------------------------------
    //  КР2: КОМБИНИРОВАННЫЙ ЗАПРОС «поиск + 2 фильтра» одним PreparedStatement
    // ------------------------------------------------------------------

    /**
     * Поиск с одновременной фильтрацией. Условия добавляются в запрос кодом
     * (фиксированные фрагменты SQL), а значения пользовательского ввода
     * всегда передаются как параметры PreparedStatement — без конкатенации,
     * поэтому SQL-инъекция невозможна.
     *
     * @param searchText    текст поиска: распознаётся как номер заказа (цифры),
     *                      дата (ГГГГ-ММ-ДД) или часть имени покупателя (ILIKE)
     * @param status        фильтр по статусу, null — не применять
     * @param deliveryType  фильтр по типу доставки, null — не применять
     */
    public List<Order> findByCriteria(String searchText, OrderStatus status,
                                      DeliveryType deliveryType) throws SQLException {
        String text = searchText == null ? "" : searchText.trim();
        LocalDate date = text.isEmpty() ? null : tryParseDate(text);
        boolean searchByNumber = text.matches("\\d+");
        boolean searchByName = !text.isEmpty() && !searchByNumber && date == null;

        StringBuilder sql = new StringBuilder(
                "SELECT o.id, o.customer_id, o.order_date, o.status, o.total_price, "
                        + "o.delivery_type, o.comment FROM orders o");
        if (searchByName) {
            sql.append(" JOIN customers c ON c.id = o.customer_id");
        }

        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();

        if (status != null) {
            where.append("o.status = ?");
            params.add(status.name());
        }
        if (deliveryType != null) {
            appendCondition(where);
            where.append("o.delivery_type = ?");
            params.add(deliveryType.name());
        }
        if (!text.isEmpty()) {
            appendCondition(where);
            if (searchByNumber) {
                where.append("o.id = ?");
                params.add(Integer.parseInt(text));
            } else if (date != null) {
                where.append("o.order_date = ?");
                params.add(Date.valueOf(date));
            } else {
                where.append("c.name ILIKE ?");
                params.add("%" + text + "%");
            }
        }
        if (where.length() > 0) {
            sql.append(" WHERE ").append(where);
        }
        sql.append(" ORDER BY o.id");

        return queryWithParams(sql.toString(), params);
    }

    private void appendCondition(StringBuilder where) {
        if (where.length() > 0) {
            where.append(" AND ");
        }
    }

    /** Разбор даты в формате ISO (ГГГГ-ММ-ДД); если не дата — null. */
    private LocalDate tryParseDate(String text) {
        try {
            return LocalDate.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Общий SELECT с произвольным списком параметров: только setXxx, без конкатенации строк. */
    private List<Order> queryWithParams(String sql, List<Object> params) throws SQLException {
        return query(sql, stmt -> {
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                if (p instanceof String) {
                    stmt.setString(i + 1, (String) p);
                } else if (p instanceof Integer) {
                    stmt.setInt(i + 1, (Integer) p);
                } else if (p instanceof Date) {
                    stmt.setDate(i + 1, (Date) p);
                } else if (p instanceof BigDecimal) {
                    stmt.setBigDecimal(i + 1, (BigDecimal) p);
                }
            }
        });
    }

    // ------------------------------------------------------------------
    //  СТАТИСТИКА
    // ------------------------------------------------------------------

    public long countByStatus(OrderStatus status) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_COUNT_BY_STATUS)) {

            statement.setString(1, status.name());
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    /**
     * Агрегаты по всем заказам: сумма, среднее, минимум, максимум.
     *
     * @return Map с ключами sum / avg / min / max
     */
    public Map<String, BigDecimal> priceAggregates() throws SQLException {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SUM_PRICE);
             ResultSet rs = statement.executeQuery()) {

            if (rs.next()) {
                result.put("sum", rs.getBigDecimal(1));
                result.put("avg", rs.getBigDecimal(2));
                result.put("min", rs.getBigDecimal(3));
                result.put("max", rs.getBigDecimal(4));
            }
        }
        return result;
    }

    /** Количество заказов и сумма по каждому покупателю (JOIN + GROUP BY). */
    public List<Map<String, Object>> sumGroupedByCustomer() throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SUM_BY_CUSTOMER);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getInt("id"));
                row.put("name", rs.getString("name"));
                row.put("orders", rs.getInt("orders_count"));
                row.put("sum", rs.getBigDecimal("sum_price"));
                result.add(row);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    //  Внутренние помощники
    // ------------------------------------------------------------------

    /** Функциональный интерфейс для подстановки параметров PreparedStatement. */
    private interface ParamBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    /** Общий метод выполнения SELECT: PreparedStatement + ResultSet в try-with-resources. */
    private List<Order> query(String sql, ParamBinder binder) throws SQLException {
        List<Order> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            binder.bind(statement);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    private void setOrderParams(PreparedStatement statement, Order order, boolean withId)
            throws SQLException {
        statement.setInt(1, order.getCustomerId());
        statement.setDate(2, Date.valueOf(order.getOrderDate()));
        statement.setString(3, order.getStatus().name());
        statement.setBigDecimal(4, order.getTotalPrice());
        statement.setString(5, order.getDeliveryType().name());
        statement.setString(6, order.getComment());
        if (withId) {
            statement.setInt(7, order.getId());
        }
    }

    /** Сопоставление строки ResultSet с объектом Order. */
    private Order map(ResultSet rs) throws SQLException {
        return new Order(
                rs.getInt("id"),
                rs.getInt("customer_id"),
                rs.getDate("order_date").toLocalDate(),
                OrderStatus.fromString(rs.getString("status")),
                rs.getBigDecimal("total_price"),
                DeliveryType.fromString(rs.getString("delivery_type")),
                rs.getString("comment"));
    }
}
