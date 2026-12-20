package ru.mirea.farmermarket.service;

import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.repository.CustomerRepository;

import java.sql.SQLException;
import java.util.List;

/**
 * Сервисный слой покупателей: валидация и бизнес-правила поверх репозитория.
 */
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /** Создание покупателя. Проверяет обязательность имени, телефона и email. */
    public Customer create(String name, String phone, String email) {
        if (name == null || name.trim().isEmpty()) {
            throw new BusinessException("Имя покупателя не может быть пустым.");
        }
        if (phone == null || phone.trim().isEmpty()) {
            throw new BusinessException("Телефон покупателя не может быть пустым.");
        }
        if (email == null || email.trim().isEmpty()) {
            throw new BusinessException("Email покупателя не может быть пустым.");
        }
        try {
            return customerRepository.save(
                    new Customer(name.trim(), phone.trim(), email.trim()));
        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new BusinessException(
                        "Покупатель с таким телефоном или email уже существует (ограничение UNIQUE).");
            }
            throw new BusinessException("Ошибка сохранения покупателя: " + e.getMessage());
        }
    }

    /** Получение покупателя по id. */
    public Customer getById(int id) {
        try {
            return customerRepository.findById(id)
                    .orElseThrow(() -> new EntityNotFoundException("Покупатель", id));
        } catch (SQLException e) {
            throw new BusinessException("Ошибка чтения покупателя: " + e.getMessage());
        }
    }

    public List<Customer> getAll() {
        try {
            return customerRepository.findAll();
        } catch (SQLException e) {
            throw new BusinessException("Ошибка чтения списка покупателей: " + e.getMessage());
        }
    }

    public List<Customer> searchByName(String part) {
        if (part == null || part.trim().isEmpty()) {
            throw new BusinessException("Строка поиска не может быть пустой.");
        }
        try {
            return customerRepository.findByNamePart(part.trim());
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска покупателей: " + e.getMessage());
        }
    }

    public void update(Customer customer) {
        if (customer.getId() <= 0) {
            throw new EntityNotFoundException("Покупатель", customer.getId());
        }
        if (customer.getName() == null || customer.getName().trim().isEmpty()) {
            throw new BusinessException("Имя покупателя не может быть пустым.");
        }
        try {
            if (!customerRepository.update(customer)) {
                throw new EntityNotFoundException("Покупатель", customer.getId());
            }
        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new BusinessException(
                        "Телефон или email уже используются другим покупателем (UNIQUE).");
            }
            throw new BusinessException("Ошибка обновления покупателя: " + e.getMessage());
        }
    }

    /**
     * Дополнительное бизнес-правило: нельзя удалить покупателя, у которого есть заказы
     * (в БД это ограничено FOREIGN KEY ... ON DELETE RESTRICT, здесь — понятным сообщением).
     */
    public void delete(int id) {
        try {
            getById(id);
            if (!customerRepository.delete(id)) {
                throw new EntityNotFoundException("Покупатель", id);
            }
        } catch (SQLException e) {
            if (e.getSQLState().startsWith("23")) {
                throw new BusinessException(
                        "Нельзя удалить покупателя: к нему привязаны заказы (FOREIGN KEY RESTRICT).");
            }
            throw new BusinessException("Ошибка удаления покупателя: " + e.getMessage());
        }
    }

    public long count() {
        try {
            return customerRepository.count();
        } catch (SQLException e) {
            throw new BusinessException("Ошибка подсчёта покупателей: " + e.getMessage());
        }
    }

    /** Распознавание ошибки нарушения ограничения UNIQUE (код состояния SQL 23505 в PostgreSQL). */
    private boolean isUniqueViolation(SQLException e) {
        return "23505".equals(e.getSQLState()) || "23505".equals(e.getErrorCode() + "");
    }
}
