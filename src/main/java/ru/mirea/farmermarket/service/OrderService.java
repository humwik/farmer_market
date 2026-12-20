package ru.mirea.farmermarket.service;

import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.DeliveryType;
import ru.mirea.farmermarket.model.Order;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.repository.CustomerRepository;
import ru.mirea.farmermarket.repository.OrderRepository;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Сервисный слой заказов — здесь сосредоточены все бизнес-правила КР1.
 *
 * <p>Пять обязательных правил:</p>
 * <ol>
 *   <li>нельзя создать заказ без покупателя (customer_id &lt;= 0);</li>
 *   <li>нельзя создать заказ с несуществующим customer_id;</li>
 *   <li>сумма заказа должна быть больше 0;</li>
 *   <li>нельзя изменить отменённый или завершённый заказ;</li>
 *   <li>нельзя удалить завершённый заказ.</li>
 * </ol>
 */
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;

    public OrderService(OrderRepository orderRepository,
                        CustomerRepository customerRepository) {
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
    }

    // ------------------------------------------------------------------
    //  CRUD
    // ------------------------------------------------------------------

    /**
     * Создание заказа. Правила №1, №2, №3.
     */
    public Order create(int customerId, LocalDate orderDate, BigDecimal totalPrice,
                        DeliveryType deliveryType, String comment) {
        // Правило №1: нельзя создать заказ без покупателя
        if (customerId <= 0) {
            throw new BusinessException(1,
                    "Правило №1: нельзя создать заказ без покупателя — не указан customer_id.");
        }
        // Правило №2: customer_id должен существовать в таблице customers
        if (!customerExists(customerId)) {
            throw new BusinessException(2,
                    "Правило №2: покупатель с id=" + customerId + " не существует в базе данных.");
        }
        // Правило №3: сумма заказа должна быть больше нуля
        if (totalPrice == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(3,
                    "Правило №3: сумма заказа должна быть больше 0, указано: " + totalPrice);
        }
        if (orderDate == null) {
            orderDate = LocalDate.now();
        }
        if (deliveryType == null) {
            deliveryType = DeliveryType.PICKUP;
        }

        Order order = new Order(customerId, orderDate, OrderStatus.CREATED,
                totalPrice, deliveryType, comment);
        try {
            return orderRepository.save(order);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка сохранения заказа: " + e.getMessage());
        }
    }

    /**
     * Изменение заказа. Правило №4: завершённый или отменённый заказ не редактируется.
     */
    public void update(Order order) {
        Order existing = getById(order.getId());   // бросит EntityNotFoundException, если нет

        // Правило №4
        if (existing.getStatus().isFinal()) {
            throw new BusinessException(4,
                    String.format("Правило №4: заказ №%d имеет статус %s. %s заказа запрещено.",
                            existing.getId(),
                            existing.getStatus(),
                            existing.getStatus() == OrderStatus.COMPLETED
                                    ? "Изменение завершённого" : "Изменение отменённого"));
        }
        // Правила №2 и №3 проверяются и для изменяемого заказа
        if (order.getCustomerId() <= 0) {
            throw new BusinessException(1,
                    "Правило №1: у заказа должен остаться покупатель.");
        }
        if (!customerExists(order.getCustomerId())) {
            throw new BusinessException(2,
                    "Правило №2: покупатель с id=" + order.getCustomerId() + " не существует.");
        }
        if (order.getTotalPrice() == null || order.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(3,
                    "Правило №3: сумма заказа должна быть больше 0.");
        }

        try {
            if (!orderRepository.update(order)) {
                throw new EntityNotFoundException("Заказ", order.getId());
            }
        } catch (SQLException e) {
            throw new BusinessException("Ошибка изменения заказа: " + e.getMessage());
        }
    }

    /**
     * Удаление заказа. Правило №5: завершённый заказ удалить нельзя.
     */
    public void delete(int id) {
        Order existing = getById(id);

        // Правило №5
        if (existing.getStatus() == OrderStatus.COMPLETED) {
            throw new BusinessException(5,
                    String.format("Правило №5: заказ №%d имеет статус COMPLETED. "
                            + "Удаление завершённого заказа запрещено.", id));
        }
        try {
            if (!orderRepository.delete(id)) {
                throw new EntityNotFoundException("Заказ", id);
            }
        } catch (SQLException e) {
            throw new BusinessException("Ошибка удаления заказа: " + e.getMessage());
        }
    }

    public Order getById(int id) {
        try {
            return orderRepository.findById(id)
                    .orElseThrow(() -> new EntityNotFoundException("Заказ", id));
        } catch (SQLException e) {
            throw new BusinessException("Ошибка чтения заказа: " + e.getMessage());
        }
    }

    public List<Order> getAll() {
        try {
            return orderRepository.findAll();
        } catch (SQLException e) {
            throw new BusinessException("Ошибка чтения списка заказов: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  ПОИСК (3 способа, требуется минимум 2)
    // ------------------------------------------------------------------

    /** Способ 1: поиск заказов по номеру (id) заказа. */
    public List<Order> searchByIdRange(int from, int to) {
        if (from > to) {
            throw new BusinessException("Начальный номер заказа больше конечного.");
        }
        try {
            return orderRepository.findByIdRange(from, to);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска заказов: " + e.getMessage());
        }
    }

    /** Способ 2: поиск заказов по id покупателя. */
    public List<Order> searchByCustomerId(int customerId) {
        if (customerId <= 0) {
            throw new BusinessException("Идентификатор покупателя должен быть больше 0.");
        }
        try {
            return orderRepository.findByCustomerId(customerId);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска заказов: " + e.getMessage());
        }
    }

    /** Способ 3: поиск заказов по дате оформления. */
    public List<Order> searchByDate(LocalDate date) {
        if (date == null) {
            throw new BusinessException("Дата поиска не указана.");
        }
        try {
            return orderRepository.findByDate(date);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска заказов: " + e.getMessage());
        }
    }

    /**
     * Способ 4 (КР2): поиск заказов по части имени покупателя.
     * Сначала находим покупателей по имени, затем собираем их заказы.
     */
    public List<Order> searchByCustomerName(String namePart) {
        if (namePart == null || namePart.trim().isEmpty()) {
            throw new BusinessException("Строка поиска не может быть пустой.");
        }
        try {
            List<Customer> customers = customerRepository.findByNamePart(namePart.trim());
            List<Order> result = new ArrayList<>();
            for (Customer customer : customers) {
                result.addAll(orderRepository.findByCustomerId(customer.getId()));
            }
            return result;
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска заказов по покупателю: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  ФИЛЬТРАЦИЯ (3 фильтра, требуется минимум 2)
    // ------------------------------------------------------------------

    public List<Order> filterByStatus(OrderStatus status) {
        try {
            return orderRepository.filterByStatus(status);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка фильтрации по статусу: " + e.getMessage());
        }
    }

    public List<Order> filterByDeliveryType(DeliveryType type) {
        try {
            return orderRepository.filterByDeliveryType(type);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка фильтрации по доставке: " + e.getMessage());
        }
    }

    public List<Order> filterByPriceRange(BigDecimal from, BigDecimal to) {
        if (from == null || to == null) {
            throw new BusinessException("Границы диапазона сумм не заданы.");
        }
        if (from.compareTo(to) > 0) {
            throw new BusinessException("Нижняя граница суммы больше верхней.");
        }
        try {
            return orderRepository.filterByPriceRange(from, to);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка фильтрации по сумме: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  СОРТИРОВКА (2 способа, требуется минимум 2)
    //  Сортировка выполняется в Java через Comparator и коллекции,
    //  поэтому Direction и поле выбираются безопасно, без конкатенации SQL.
    // ------------------------------------------------------------------

    public enum SortField {PRICE, DATE}

    public enum Direction {ASC, DESC}

    /**
     * Сортировка. Поля и направление выбираются безопасно, без конкатенации SQL,
     * поэтому порядок задаётся в Java — через Stream API и Comparator.
     *
     * <pre>
     * orders.stream()
     *       .sorted(comparator)
     *       .collect(Collectors.toList());
     * </pre>
     */
    public List<Order> sort(SortField field, Direction direction) {
        return sort(getAll(), field, direction);   // данные из БД
    }

    /** Сортировка уже полученного списка (используется в комбинированном поиске КР2). */
    public List<Order> sort(List<Order> orders, SortField field, Direction direction) {
        Comparator<Order> comparator;
        if (field == SortField.PRICE) {
            comparator = Comparator.comparing(Order::getTotalPrice);
        } else {
            comparator = Comparator.comparing(Order::getOrderDate);
        }
        // Лямбда-выражение разворачивает порядок — приём полиморфизма
        Comparator<Order> finalComparator =
                direction == Direction.DESC ? comparator.reversed() : comparator;

        // Stream API + коллекции Java
        return orders.stream()
                .sorted(finalComparator)
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------------
    //  КР2: комбинированная операция для JavaFX — поиск + фильтры одним
    //  SQL-запросом, затем сортировка результата в Java (Stream API)
    // ------------------------------------------------------------------

    public List<Order> findOrders(String searchText, OrderStatus status,
                                  DeliveryType deliveryType,
                                  SortField sortField, Direction direction) {
        try {
            List<Order> orders = orderRepository.findByCriteria(searchText, status, deliveryType);
            return sort(orders, sortField, direction);
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска заказов: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  СТАТИСТИКА (минимум 5 показателей)
    // ------------------------------------------------------------------

    public OrderStatistics getStatistics() {
        OrderStatistics stats = new OrderStatistics();
        try {
            stats.setTotalCustomers(customerRepository.count());
            stats.setTotalOrders(orderRepository.count());

            // TreeSet: уникальные даты заказов + автоматическая сортировка
            for (Order order : orderRepository.findAll()) {
                stats.addOrderDate(order.getOrderDate());
            }

            for (OrderStatus status : OrderStatus.values()) {
                stats.setStatusCount(status, orderRepository.countByStatus(status));
            }

            Map<String, BigDecimal> aggregates = orderRepository.priceAggregates();
            stats.setTotalPrice(aggregates.get("sum"));
            stats.setAveragePrice(aggregates.get("avg"));
            stats.setMinPrice(aggregates.get("min"));
            stats.setMaxPrice(aggregates.get("max"));
            return stats;
        } catch (SQLException e) {
            throw new BusinessException("Ошибка расчёта статистики: " + e.getMessage());
        }
    }

    /** Дополнительный блок статистики: сумма заказов по каждому покупателю (JOIN + GROUP BY). */
    public List<Map<String, Object>> sumByCustomer() {
        try {
            return orderRepository.sumGroupedByCustomer();
        } catch (SQLException e) {
            throw new BusinessException("Ошибка расчёта статистики: " + e.getMessage());
        }
    }

    public List<Customer> findCustomerById(int id) {
        try {
            List<Customer> list = new ArrayList<>();
            customerRepository.findById(id).ifPresent(list::add);
            return list;
        } catch (SQLException e) {
            throw new BusinessException("Ошибка поиска покупателя: " + e.getMessage());
        }
    }

    private boolean customerExists(int customerId) {
        try {
            return customerRepository.findById(customerId).isPresent();
        } catch (SQLException e) {
            throw new BusinessException("Ошибка проверки покупателя: " + e.getMessage());
        }
    }
}
