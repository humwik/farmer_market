package ru.mirea.farmermarket.repository;

import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторий покупателей. Весь SQL находится здесь, а не в Main.
 * Все запросы параметризованы через {@link PreparedStatement}.
 */
public class CustomerRepository implements Repository<Customer> {

    private static final String SQL_INSERT =
            "INSERT INTO customers (name, phone, email) VALUES (?, ?, ?)";
    private static final String SQL_UPDATE =
            "UPDATE customers SET name = ?, phone = ?, email = ? WHERE id = ?";
    private static final String SQL_SELECT_BY_ID =
            "SELECT id, name, phone, email FROM customers WHERE id = ?";
    private static final String SQL_SELECT_ALL =
            "SELECT id, name, phone, email FROM customers ORDER BY id";
    private static final String SQL_DELETE =
            "DELETE FROM customers WHERE id = ?";
    private static final String SQL_COUNT =
            "SELECT COUNT(*) FROM customers";
    private static final String SQL_SELECT_BY_NAME =
            "SELECT id, name, phone, email FROM customers WHERE LOWER(name) LIKE LOWER(?) ORDER BY id";

    @Override
    public Customer save(Customer customer) throws SQLException {
        // try-with-resources: Connection, PreparedStatement и ResultSet закрываются автоматически
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, customer.getName());
            statement.setString(2, customer.getPhone());
            statement.setString(3, customer.getEmail());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    customer.setId(keys.getInt(1));
                }
            }
            return customer;
        }
    }

    @Override
    public boolean update(Customer customer) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_UPDATE)) {

            statement.setString(1, customer.getName());
            statement.setString(2, customer.getPhone());
            statement.setString(3, customer.getEmail());
            statement.setInt(4, customer.getId());
            return statement.executeUpdate() > 0;
        }
    }

    @Override
    public Optional<Customer> findById(int id) throws SQLException {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SELECT_BY_ID)) {

            statement.setInt(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Customer> findAll() throws SQLException {
        List<Customer> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                result.add(map(rs));
            }
        }
        return result;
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

    /** Поиск покупателей по части имени (маска '%' подставляется параметром, а не конкатенацией). */
    public List<Customer> findByNamePart(String namePart) throws SQLException {
        List<Customer> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_SELECT_BY_NAME)) {

            statement.setString(1, "%" + namePart + "%");
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    /** Преобразование строки результата в объект модели. */
    private Customer map(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("email"));
    }
}
