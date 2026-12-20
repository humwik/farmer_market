package ru.mirea.farmermarket.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.farmermarket.domain.Customer;
import ru.mirea.farmermarket.dto.CustomerDtos.CustomerRequest;
import ru.mirea.farmermarket.dto.CustomerDtos.CustomerResponse;
import ru.mirea.farmermarket.error.BadRequestException;
import ru.mirea.farmermarket.error.ConflictException;
import ru.mirea.farmermarket.error.NotFoundException;
import ru.mirea.farmermarket.repository.CustomerRepository;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Справочник покупателей: список, создание, изменение и отключение без удаления. */
@Service
public class CustomerService {
    private final CustomerRepository customers;
    private final AuditService audit;

    public CustomerService(CustomerRepository customers, AuditService audit) {
        this.customers = customers;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> list(boolean activeOnly) {
        return (activeOnly ? customers.findByActiveTrueOrderByNameAsc() : customers.findAllByOrderByNameAsc())
                .stream().map(CustomerService::toResponse).toList();
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String email = normalizeEmail(request.email());
        String phone = normalizeRequired(request.phone());
        if (customers.existsByEmailIgnoreCase(email)) throw new ConflictException("Покупатель с таким email уже существует");
        if (customers.existsByPhone(phone)) throw new ConflictException("Покупатель с таким телефоном уже существует");
        Customer customer = new Customer(UUID.randomUUID(), normalizeRequired(request.name()), phone, email);
        if (request.active() != null) customer.setActive(request.active());
        customers.save(customer);
        audit.record("CUSTOMER_CREATED", "CUSTOMER", customer.getUuid(),
                "Создан покупатель " + customer.getName(), Map.of());
        return toResponse(customer);
    }

    @Transactional
    public CustomerResponse update(UUID id, CustomerRequest request) {
        Customer customer = require(id);
        if (request.version() == null) throw new BadRequestException("Для изменения требуется поле version");
        if (request.version() != customer.getVersion()) {
            throw new ConflictException("Покупатель уже изменён. Обновите список");
        }
        String email = normalizeEmail(request.email());
        String phone = normalizeRequired(request.phone());
        if (customers.existsByEmailIgnoreCaseAndUuidNot(email, id)) {
            throw new ConflictException("Покупатель с таким email уже существует");
        }
        if (customers.existsByPhoneAndUuidNot(phone, id)) {
            throw new ConflictException("Покупатель с таким телефоном уже существует");
        }
        customer.setName(normalizeRequired(request.name()));
        customer.setPhone(phone);
        customer.setEmail(email);
        if (request.active() != null) customer.setActive(request.active());
        audit.record("CUSTOMER_UPDATED", "CUSTOMER", id, "Изменён покупатель " + customer.getName(), Map.of());
        return toResponse(customer);
    }

    @Transactional
    public CustomerResponse setActive(UUID id, boolean active, long version) {
        Customer customer = require(id);
        if (version != customer.getVersion()) throw new ConflictException("Покупатель уже изменён. Обновите список");
        customer.setActive(active);
        audit.record(active ? "CUSTOMER_ACTIVATED" : "CUSTOMER_DEACTIVATED", "CUSTOMER", id,
                (active ? "Активирован" : "Отключён") + " покупатель " + customer.getName(), Map.of());
        return toResponse(customer);
    }

    private Customer require(UUID id) {
        return customers.findByUuid(id).orElseThrow(() -> new NotFoundException("Покупатель не найден"));
    }

    private static CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(customer.getUuid(), customer.getName(), customer.getPhone(), customer.getEmail(),
                customer.isActive(), customer.getCreatedAt(), customer.getUpdatedAt(), customer.getVersion());
    }

    private static String normalizeEmail(String value) {
        return normalizeRequired(value).toLowerCase(Locale.ROOT);
    }

    private static String normalizeRequired(String value) {
        if (value == null || value.isBlank()) throw new BadRequestException("Обязательное текстовое поле не заполнено");
        return value.trim().replaceAll("\\s+", " ");
    }
}
