package ru.mirea.farmermarket.service;

import org.springframework.stereotype.Component;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;

import java.math.BigDecimal;

/**
 * Единообразно рассчитывает приоритет обработки заказа на сервере.
 *
 * <p>Правила проверяются по порядку: завершённый или отменённый заказ не требует приоритета;
 * крупный неоплаченный заказ (от 5000) — срочный; любой неоплаченный — высокий; курьерский
 * заказ в обработке — высокий; оплаченный заказ до 1000 — низкий; остальные — обычные.</p>
 */
@Component
public class PriorityCalculator {
    private static final BigDecimal URGENT_TOTAL = new BigDecimal("5000.00");
    private static final BigDecimal LOW_TOTAL = new BigDecimal("1000.00");

    public PriorityLevel calculate(OrderStatus status, BigDecimal total, boolean paid, DeliveryType delivery) {
        if (status.isFinal()) return PriorityLevel.NOT_APPLICABLE;
        if (!paid && total.compareTo(URGENT_TOTAL) >= 0) return PriorityLevel.URGENT;
        if (!paid) return PriorityLevel.HIGH;
        if (status == OrderStatus.PROCESSING && delivery == DeliveryType.COURIER) return PriorityLevel.HIGH;
        if (total.compareTo(LOW_TOTAL) < 0) return PriorityLevel.LOW;
        return PriorityLevel.NORMAL;
    }
}
