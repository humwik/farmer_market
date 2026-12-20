package ru.mirea.farmermarket.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** DTO-контракты заказов и массовых операций. */
public final class OrderDtos {
    private OrderDtos() {
    }

    /** Входная модель создания и изменения заказа. */
    public record OrderRequest(
            @NotBlank @Size(max = 50) String orderNumber,
            @NotNull UUID customerId,
            LocalDate orderDate,
            @NotNull OrderStatus status,
            @NotNull @DecimalMin("0.01") @DecimalMax("1000000.00") @Digits(integer = 10, fraction = 2) BigDecimal totalPrice,
            @NotNull DeliveryType deliveryType,
            @Size(max = 255) String comment,
            boolean paid,
            @Size(max = 20) Set<@NotBlank @Size(max = 50) String> tags,
            Long version) {
    }

    /** Выходная карточка заказа. */
    public record OrderResponse(
            UUID id,
            String orderNumber,
            UUID customerId,
            String customerName,
            String customerEmail,
            LocalDate orderDate,
            OrderStatus status,
            BigDecimal totalPrice,
            DeliveryType deliveryType,
            String comment,
            boolean paid,
            PriorityLevel priority,
            Set<String> tags,
            boolean archived,
            Instant archivedAt,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }

    /** Поддерживаемые массовые действия. */
    public enum BulkAction { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }

    /** Запрос массового изменения заказов. */
    public record BulkRequest(
            @NotNull @Size(min = 1, max = 500) Set<UUID> ids,
            @NotNull BulkAction action,
            OrderStatus status,
            @Size(max = 50) String tag) {
    }

    /** Результат массовой операции с явным списком ошибок. */
    public record BulkResult(int requested, int succeeded, List<BulkFailure> failures) {
    }

    /** Ошибка отдельного заказа в массовой операции. */
    public record BulkFailure(UUID id, String message) {
    }
}
