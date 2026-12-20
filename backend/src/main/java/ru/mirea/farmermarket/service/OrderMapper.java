package ru.mirea.farmermarket.service;

import org.springframework.stereotype.Component;
import ru.mirea.farmermarket.domain.Customer;
import ru.mirea.farmermarket.domain.CustomerOrder;
import ru.mirea.farmermarket.dto.OrderDtos.OrderResponse;

import java.util.Set;

/** Преобразует entity в публичный DTO внутри активной транзакции. */
@Component
public class OrderMapper {
    public OrderResponse toResponse(CustomerOrder order) {
        Customer customer = order.getCustomer();
        return new OrderResponse(order.getUuid(), order.getOrderNumber(), customer.getUuid(),
                customer.getName(), customer.getEmail(), order.getOrderDate(), order.getStatus(),
                order.getTotalPrice(), order.getDeliveryType(), order.getComment(), order.isPaid(),
                order.getPriority(), Set.copyOf(order.getTags()), order.isArchived(), order.getArchivedAt(),
                order.getCreatedAt(), order.getUpdatedAt(), order.getVersion());
    }
}
