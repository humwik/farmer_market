package ru.mirea.farmermarket.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.farmermarket.config.AppProperties;
import ru.mirea.farmermarket.domain.Customer;
import ru.mirea.farmermarket.domain.CustomerOrder;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.UserAccount;
import ru.mirea.farmermarket.dto.OrderDtos.BulkAction;
import ru.mirea.farmermarket.dto.OrderDtos.BulkFailure;
import ru.mirea.farmermarket.dto.OrderDtos.BulkRequest;
import ru.mirea.farmermarket.dto.OrderDtos.BulkResult;
import ru.mirea.farmermarket.dto.OrderDtos.OrderRequest;
import ru.mirea.farmermarket.dto.OrderDtos.OrderResponse;
import ru.mirea.farmermarket.error.BadRequestException;
import ru.mirea.farmermarket.error.ConflictException;
import ru.mirea.farmermarket.error.NotFoundException;
import ru.mirea.farmermarket.filter.OrderFilter;
import ru.mirea.farmermarket.filter.OrderFilterParser;
import ru.mirea.farmermarket.filter.OrderSpecifications;
import ru.mirea.farmermarket.repository.CustomerRepository;
import ru.mirea.farmermarket.repository.OrderRepository;
import ru.mirea.farmermarket.security.CurrentUserService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Основной прикладной сервис заказов.
 *
 * <p>Бизнес-правила КР1 перенесены в серверную логику и нумеруются в сообщениях:
 * №1 — заказ только для активного покупателя; №2 — сумма больше 0 и не больше 1000000;
 * №3 — завершённый или отменённый заказ нельзя изменить; №4 — завершить можно только
 * оплаченный заказ; №5 — завершённый заказ нельзя архивировать или удалить безвозвратно.</p>
 */
@Service
public class OrderService {
    private static final BigDecimal MAX_TOTAL = new BigDecimal("1000000.00");
    private static final int MAX_TAGS = 20;

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final CurrentUserService currentUser;
    private final OrderFilterParser parser;
    private final OrderMapper mapper;
    private final PriorityCalculator priorityCalculator;
    private final AuditService audit;
    private final AppProperties properties;

    public OrderService(OrderRepository orders, CustomerRepository customers, CurrentUserService currentUser,
                        OrderFilterParser parser, OrderMapper mapper, PriorityCalculator priorityCalculator,
                        AuditService audit, AppProperties properties) {
        this.orders = orders;
        this.customers = customers;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.priorityCalculator = priorityCalculator;
        this.audit = audit;
        this.properties = properties;
    }

    /** Выполняет умный поиск с фильтрами и серверной пагинацией. */
    @Transactional(readOnly = true)
    public Page<OrderResponse> search(String query, Pageable pageable) {
        OrderFilter filter = parser.parse(query);
        return orders.findAll(OrderSpecifications.from(filter), pageable).map(mapper::toResponse);
    }

    /** Возвращает один заказ независимо от архивного статуса. */
    @Transactional(readOnly = true)
    public OrderResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    /** Создаёт заказ; приоритет рассчитывается на сервере. */
    @Transactional
    public OrderResponse create(OrderRequest request) {
        UserAccount actor = currentUser.requireEntity();
        CustomerOrder order = new CustomerOrder(UUID.randomUUID(), actor);
        apply(order, request, actor);
        orders.save(order);
        audit.record("ORDER_CREATED", "ORDER", order.getUuid(), "Создан заказ " + order.getOrderNumber(), Map.of());
        return mapper.toResponse(order);
    }

    /** Изменяет заказ только при совпадении optimistic version и если заказ не завершён. */
    @Transactional
    public OrderResponse update(UUID id, OrderRequest request) {
        CustomerOrder order = require(id);
        verifyVersion(request.version(), order.getVersion());
        assertEditable(order);
        UserAccount actor = currentUser.requireEntity();
        apply(order, request, actor);
        audit.record("ORDER_UPDATED", "ORDER", id, "Изменён заказ " + order.getOrderNumber(),
                Map.of("version", order.getVersion()));
        return mapper.toResponse(order);
    }

    /** Архивирует заказ вместо физического удаления. */
    @Transactional
    public OrderResponse archive(UUID id) {
        CustomerOrder order = require(id);
        archiveInternal(order, currentUser.requireEntity());
        audit.record("ORDER_ARCHIVED", "ORDER", id, "Заказ перемещён в архив", Map.of());
        return mapper.toResponse(order);
    }

    /** Возвращает заказ из архива. */
    @Transactional
    public OrderResponse restore(UUID id) {
        CustomerOrder order = require(id);
        restoreInternal(order, currentUser.requireEntity());
        audit.record("ORDER_RESTORED", "ORDER", id, "Заказ восстановлен из архива", Map.of());
        return mapper.toResponse(order);
    }

    /** Безвозвратно удаляет заказ только при включённом флаге, подтверждении и без статуса COMPLETED. */
    @Transactional
    public void permanentDelete(UUID id, String confirmation) {
        if (!properties.permanentDeleteEnabled()) {
            throw new BadRequestException("Безвозвратное удаление отключено конфигурацией сервера");
        }
        if (!"PERMANENTLY_DELETE".equals(confirmation)) {
            throw new BadRequestException("Для удаления требуется заголовок X-Confirm-Delete: PERMANENTLY_DELETE");
        }
        CustomerOrder order = require(id);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BadRequestException("Правило №5: завершённый заказ нельзя удалить безвозвратно");
        }
        String number = order.getOrderNumber();
        orders.delete(order);
        audit.record("ORDER_PERMANENTLY_DELETED", "ORDER", id, "Безвозвратно удалён заказ " + number, Map.of());
    }

    /** Выполняет массовую операцию и сообщает ошибки отдельных заказов. */
    @Transactional
    public BulkResult bulk(BulkRequest request) {
        validateBulkRequest(request);
        UserAccount actor = currentUser.requireEntity();
        int succeeded = 0;
        List<BulkFailure> failures = new ArrayList<>();
        for (UUID id : request.ids()) {
            CustomerOrder order = orders.findByUuid(id).orElse(null);
            if (order == null) {
                failures.add(new BulkFailure(id, "Заказ не найден"));
                continue;
            }
            try {
                applyBulk(order, request, actor);
                succeeded++;
            } catch (RuntimeException ex) {
                failures.add(new BulkFailure(id, ex.getMessage()));
            }
        }
        audit.record("ORDER_BULK_" + request.action().name(), "ORDER", null, "Выполнена массовая операция",
                Map.of("requested", request.ids().size(), "succeeded", succeeded));
        return new BulkResult(request.ids().size(), succeeded, failures);
    }

    /** Используется CSV-сервисом внутри транзакции без дублирования правил. */
    CustomerOrder upsertFromImport(CustomerOrder existing, OrderRequest request, UserAccount actor) {
        if (existing == null) {
            CustomerOrder created = new CustomerOrder(UUID.randomUUID(), actor);
            apply(created, request, actor);
            return orders.save(created);
        }
        assertEditable(existing);
        apply(existing, request, actor);
        return existing;
    }

    private void apply(CustomerOrder order, OrderRequest request, UserAccount actor) {
        String orderNumber = normalizeOrderNumber(request.orderNumber());
        if (orders.existsByOrderNumberIgnoreCaseAndUuidNot(orderNumber, order.getUuid())) {
            throw new ConflictException("Заказ с таким номером уже существует");
        }
        validateStatusRules(request.status(), request.paid());
        BigDecimal total = normalizeTotal(request.totalPrice());
        Customer customer = requireActiveCustomer(request.customerId());

        order.setOrderNumber(orderNumber);
        order.setCustomer(customer);
        order.setOrderDate(request.orderDate() == null ? LocalDate.now() : request.orderDate());
        order.setStatus(request.status());
        order.setTotalPrice(total);
        order.setDeliveryType(request.deliveryType());
        order.setComment(normalizeNullable(request.comment()));
        order.setPaid(request.paid());
        order.setTags(normalizeTags(request.tags()));
        order.setPriority(priorityCalculator.calculate(request.status(), total, request.paid(), request.deliveryType()));
        order.setUpdatedBy(actor);
    }

    private void applyBulk(CustomerOrder order, BulkRequest request, UserAccount actor) {
        switch (request.action()) {
            case ARCHIVE -> archiveInternal(order, actor);
            case RESTORE -> restoreInternal(order, actor);
            case SET_STATUS -> {
                assertEditable(order);
                validateStatusRules(request.status(), order.isPaid());
                order.setStatus(request.status());
                order.setPriority(priorityCalculator.calculate(order.getStatus(), order.getTotalPrice(),
                        order.isPaid(), order.getDeliveryType()));
                order.setUpdatedBy(actor);
            }
            case ADD_TAG -> {
                Set<String> tags = new LinkedHashSet<>(order.getTags());
                tags.add(normalizeTag(request.tag()));
                if (tags.size() > MAX_TAGS) throw new BadRequestException("Допустимо не более 20 тегов");
                order.setTags(tags);
                order.setUpdatedBy(actor);
            }
            case REMOVE_TAG -> {
                Set<String> tags = new LinkedHashSet<>(order.getTags());
                tags.remove(normalizeTag(request.tag()));
                order.setTags(tags);
                order.setUpdatedBy(actor);
            }
        }
    }

    private CustomerOrder require(UUID id) {
        return orders.findByUuid(id).orElseThrow(() -> new NotFoundException("Заказ не найден"));
    }

    /** Правило №1: заказ оформляется только для существующего и активного покупателя. */
    private Customer requireActiveCustomer(UUID customerId) {
        if (customerId == null) {
            throw new BadRequestException("Правило №1: заказ нельзя оформить без покупателя");
        }
        Customer customer = customers.findByUuid(customerId).orElse(null);
        if (customer == null || !customer.isActive()) {
            throw new BadRequestException("Правило №1: заказ можно оформить только для существующего активного покупателя");
        }
        return customer;
    }

    /** Правило №2: сумма заказа должна быть больше нуля и не превышать лимит. */
    private static BigDecimal normalizeTotal(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Правило №2: сумма заказа должна быть больше 0");
        }
        if (value.compareTo(MAX_TOTAL) > 0) {
            throw new BadRequestException("Правило №2: сумма заказа не может превышать 1000000");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Правило №3: завершённый или отменённый заказ нельзя изменить. */
    private static void assertEditable(CustomerOrder order) {
        if (order.getStatus().isFinal()) {
            throw new BadRequestException("Правило №3: завершённый или отменённый заказ нельзя изменить");
        }
    }

    /** Правило №4: завершить можно только оплаченный заказ. */
    private static void validateStatusRules(OrderStatus status, boolean paid) {
        if (status == OrderStatus.COMPLETED && !paid) {
            throw new BadRequestException("Правило №4: завершить можно только оплаченный заказ");
        }
    }

    /** Правило №5: завершённый заказ нельзя архивировать. */
    private static void archiveInternal(CustomerOrder order, UserAccount actor) {
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BadRequestException("Правило №5: завершённый заказ нельзя архивировать или удалить");
        }
        order.setArchived(true);
        order.setArchivedAt(Instant.now());
        order.setArchivedBy(actor);
        order.setUpdatedBy(actor);
    }

    private static void restoreInternal(CustomerOrder order, UserAccount actor) {
        order.setArchived(false);
        order.setArchivedAt(null);
        order.setArchivedBy(null);
        order.setUpdatedBy(actor);
    }

    private static void validateBulkRequest(BulkRequest request) {
        if (request.action() == BulkAction.SET_STATUS && request.status() == null) {
            throw new BadRequestException("Для SET_STATUS требуется status");
        }
        if ((request.action() == BulkAction.ADD_TAG || request.action() == BulkAction.REMOVE_TAG)
                && (request.tag() == null || request.tag().isBlank())) {
            throw new BadRequestException("Для операции с тегом требуется tag");
        }
    }

    private static void verifyVersion(Long requested, long actual) {
        if (requested == null) throw new BadRequestException("Для изменения требуется поле version");
        if (requested != actual) throw new ConflictException("Заказ уже изменён. Обновите данные и повторите операцию");
    }

    private static Set<String> normalizeTags(Set<String> tags) {
        if (tags == null) return Set.of();
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String tag : tags) result.add(normalizeTag(tag));
        if (result.size() > MAX_TAGS) throw new BadRequestException("Допустимо не более 20 тегов");
        return result;
    }

    private static String normalizeTag(String value) {
        String normalized = normalizeRequired(value).toLowerCase(Locale.ROOT);
        if (normalized.length() > 50) throw new BadRequestException("Тег длиннее 50 символов");
        return normalized;
    }

    private static String normalizeOrderNumber(String value) {
        return normalizeRequired(value).toUpperCase(Locale.ROOT);
    }

    private static String normalizeRequired(String value) {
        if (value == null || value.trim().isEmpty()) throw new BadRequestException("Обязательное текстовое поле не заполнено");
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeNullable(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim().replaceAll("\\s+", " ");
    }
}
