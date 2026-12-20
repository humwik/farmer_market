package ru.mirea.farmermarket.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Основная сущность КР1 — «Заказ покупателя» (таблица orders).
 */
public class Order {

    private int id;
    private int customerId;
    private LocalDate orderDate;
    private OrderStatus status;
    private BigDecimal totalPrice;
    private DeliveryType deliveryType;
    private String comment;

    public Order(int id, int customerId, LocalDate orderDate, OrderStatus status,
                 BigDecimal totalPrice, DeliveryType deliveryType, String comment) {
        this.id = id;
        this.customerId = customerId;
        this.orderDate = orderDate;
        this.status = status;
        this.totalPrice = totalPrice;
        this.deliveryType = deliveryType;
        this.comment = comment;
    }

    public Order(int customerId, LocalDate orderDate, OrderStatus status,
                 BigDecimal totalPrice, DeliveryType deliveryType, String comment) {
        this(-1, customerId, orderDate, status, totalPrice, deliveryType, comment);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public DeliveryType getDeliveryType() {
        return deliveryType;
    }

    public void setDeliveryType(DeliveryType deliveryType) {
        this.deliveryType = deliveryType;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Order)) {
            return false;
        }
        Order order = (Order) o;
        return id == order.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Красивая строка для таблицы в консоли. */
    public String toTableRow() {
        return String.format("%-5d %-6d %-12s %-12s %-14s %-11s %s",
                id, customerId, orderDate, status, totalPrice, deliveryType,
                comment == null ? "" : comment);
    }

    @Override
    public String toString() {
        return toTableRow();
    }
}
