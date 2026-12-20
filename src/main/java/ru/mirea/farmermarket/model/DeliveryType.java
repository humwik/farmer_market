package ru.mirea.farmermarket.model;

/**
 * Второй enum предметной области — способ доставки заказа.
 */
public enum DeliveryType {

    PICKUP("Самовывоз"),
    COURIER("Курьер"),
    POST("Почта");

    private final String label;

    DeliveryType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static DeliveryType fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Тип доставки не задан");
        }
        return DeliveryType.valueOf(value.trim().toUpperCase());
    }
}
