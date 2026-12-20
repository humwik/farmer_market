package ru.mirea.farmermarket.domain;

import java.util.Locale;

/** Статус заказа покупателя. Набор значений совпадает с CHECK-ограничением из КР1. */
public enum OrderStatus {
    CREATED,
    CONFIRMED,
    PROCESSING,
    COMPLETED,
    CANCELLED;

    /** Завершённый и отменённый заказы нельзя изменять (правило №3). */
    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }

    /** Принимает код, английский или русский вариант из CSV и умного фильтра. */
    public static OrderStatus fromInput(String value) {
        String key = value.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replace('-', '_').replace(' ', '_');
        return switch (key) {
            case "created", "создан" -> CREATED;
            case "confirmed", "подтвержден" -> CONFIRMED;
            case "processing", "в_обработке", "в_работе" -> PROCESSING;
            case "completed", "завершен" -> COMPLETED;
            case "cancelled", "canceled", "отменен" -> CANCELLED;
            default -> null;
        };
    }
}
