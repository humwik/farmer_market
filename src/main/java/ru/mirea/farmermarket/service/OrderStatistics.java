package ru.mirea.farmermarket.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

import ru.mirea.farmermarket.model.OrderStatus;

/**
 * Результат расчёта статистики — отдельный объект-переносчик данных (DTO),
 * собирается сервисом и выводится консольным слоем.
 */
public class OrderStatistics {

    private long totalCustomers;
    private long totalOrders;
    private final Map<OrderStatus, Long> statusCounts = new EnumMap<>(OrderStatus.class);
    private BigDecimal totalPrice = BigDecimal.ZERO;
    private BigDecimal averagePrice = BigDecimal.ZERO;
    private BigDecimal minPrice = BigDecimal.ZERO;
    private BigDecimal maxPrice = BigDecimal.ZERO;

    /**
     * Уникальные даты заказов, отсортированные по возрастанию.
     * TreeSet сам отбрасывает дубликаты и поддерживает порядок,
     * поэтому не нужно сортировать даты вручную.
     */
    private final NavigableSet<LocalDate> orderDates = new TreeSet<>();

    public long getTotalCustomers() {
        return totalCustomers;
    }

    public void setTotalCustomers(long totalCustomers) {
        this.totalCustomers = totalCustomers;
    }

    public long getTotalOrders() {
        return totalOrders;
    }

    public void setTotalOrders(long totalOrders) {
        this.totalOrders = totalOrders;
    }

    public long countBy(OrderStatus status) {
        Long value = statusCounts.get(status);
        return value == null ? 0L : value;
    }

    public void setStatusCount(OrderStatus status, long count) {
        statusCounts.put(status, count);
    }

    public Map<OrderStatus, Long> getStatusCounts() {
        return statusCounts;
    }

    /** Добавляет дату заказа. Повторная дата не увеличит размер множества. */
    public void addOrderDate(LocalDate date) {
        if (date != null) {
            orderDates.add(date);
        }
    }

    /** Уникальные даты в порядке возрастания (только для чтения). */
    public NavigableSet<LocalDate> getOrderDates() {
        return Collections.unmodifiableNavigableSet(orderDates);
    }

    /** Сколько различных дат встречается среди заказов. */
    public int getUniqueDateCount() {
        return orderDates.size();
    }

    /** Самая ранняя дата заказа или null, если заказов нет. */
    public LocalDate getFirstOrderDate() {
        return orderDates.isEmpty() ? null : orderDates.first();
    }

    /** Самая поздняя дата заказа или null, если заказов нет. */
    public LocalDate getLastOrderDate() {
        return orderDates.isEmpty() ? null : orderDates.last();
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public BigDecimal getAveragePrice() {
        return averagePrice;
    }

    public void setAveragePrice(BigDecimal averagePrice) {
        this.averagePrice = averagePrice;
    }

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public void setMinPrice(BigDecimal minPrice) {
        this.minPrice = minPrice;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public void setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
    }
}
