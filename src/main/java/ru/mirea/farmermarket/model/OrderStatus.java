package ru.mirea.farmermarket.model;

/**
 * Перечисление (enum) статусов заказа.
 * Один из обязательных элементов ООП в КР1.
 * Каждый элемент несёт русское описание для вывода в консоль.
 */
public enum OrderStatus {

    CREATED("Создан"),
    CONFIRMED("Подтверждён"),
    PROCESSING("В обработке"),
    COMPLETED("Завершён"),
    CANCELLED("Отменён");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Безопасное превращение строки из БД в значение enum.
     *
     * @throws IllegalArgumentException если статус не найден
     */
    public static OrderStatus fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Статус заказа не задан");
        }
        return OrderStatus.valueOf(value.trim().toUpperCase());
    }

    /**
     * Завершён ли заказ (используется в бизнес-правиле №4 и №5).
     */
    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
