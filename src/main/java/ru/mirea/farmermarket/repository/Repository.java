package ru.mirea.farmermarket.repository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Обобщённый интерфейс репозитория — обязательный элемент ООП (интерфейс + полиморфизм).
 *
 * <p>Два класса-реализации: {@link CustomerRepository} и {@link OrderRepository}.
 * Вызывающий код работает с типом {@code Repository<T>} и не знает, какая именно
 * реализация выполняется в данный момент — это и есть полиморфизм.</p>
 *
 * @param <T> тип сущности
 */
public interface Repository<T> {

    /** Создание новой записи (INSERT), возвращает объект с присвоенным id. */
    T save(T entity) throws SQLException;

    /** Обновление существующей записи (UPDATE). @return true, если строка обновлена. */
    boolean update(T entity) throws SQLException;

    /** Поиск по первичному ключу. @throws java.util.NoSuchElementException если не найдено. */
    Optional<T> findById(int id) throws SQLException;

    /** Все записи таблицы. */
    List<T> findAll() throws SQLException;

    /** Удаление по первичному ключу. @return true, если строка удалена. */
    boolean delete(int id) throws SQLException;

    /** Количество записей (SELECT COUNT(*)). */
    long count() throws SQLException;
}
