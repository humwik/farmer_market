package ru.mirea.farmermarket.service;

import org.junit.jupiter.api.Test;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Фиксирует правила расчёта приоритета обработки заказа. */
class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();

    @Test
    void unpaidLargeOrderIsUrgent() {
        assertThat(calculator.calculate(OrderStatus.CONFIRMED, new BigDecimal("9999.99"), false, DeliveryType.COURIER))
                .isEqualTo(PriorityLevel.URGENT);
    }

    @Test
    void unpaidSmallOrderIsHigh() {
        assertThat(calculator.calculate(OrderStatus.CREATED, new BigDecimal("1250.00"), false, DeliveryType.PICKUP))
                .isEqualTo(PriorityLevel.HIGH);
    }

    @Test
    void paidSmallOrderIsLow() {
        assertThat(calculator.calculate(OrderStatus.PROCESSING, new BigDecimal("890.00"), true, DeliveryType.PICKUP))
                .isEqualTo(PriorityLevel.LOW);
    }

    @Test
    void completedOrderHasNoPriority() {
        assertThat(calculator.calculate(OrderStatus.COMPLETED, new BigDecimal("5600.00"), true, DeliveryType.POST))
                .isEqualTo(PriorityLevel.NOT_APPLICABLE);
    }
}
