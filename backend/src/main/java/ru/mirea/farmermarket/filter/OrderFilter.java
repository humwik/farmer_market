package ru.mirea.farmermarket.filter;

import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;

import java.math.BigDecimal;
import java.util.List;

/** Результат безопасного разбора строки умного фильтра заказов. */
public record OrderFilter(
        String freeText,
        String customer,
        OrderStatus status,
        Boolean paid,
        PriorityLevel priority,
        DeliveryType deliveryType,
        String tag,
        Boolean archived,
        List<AmountConstraint> amounts) {

    public enum Operator { LT, LTE, EQ, GTE, GT }

    public record AmountConstraint(Operator operator, BigDecimal value) { }
}
