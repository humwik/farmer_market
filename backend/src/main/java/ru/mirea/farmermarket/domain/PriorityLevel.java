package ru.mirea.farmermarket.domain;

import java.util.Locale;

/** Рассчитанный приоритет обработки заказа. Вычисляется сервером при каждом сохранении. */
public enum PriorityLevel {
    /** Приоритет не рассчитывается для завершённых и отменённых заказов. */
    NOT_APPLICABLE,
    LOW,
    NORMAL,
    HIGH,
    URGENT;

    /** Принимает код, английский или русский вариант из умного фильтра. */
    public static PriorityLevel fromInput(String value) {
        String key = value.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replace('-', '_').replace(' ', '_');
        return switch (key) {
            case "not_applicable", "неприменимо", "n/a" -> NOT_APPLICABLE;
            case "low", "низкий" -> LOW;
            case "normal", "обычный" -> NORMAL;
            case "high", "высокий" -> HIGH;
            case "urgent", "срочный" -> URGENT;
            default -> null;
        };
    }
}
