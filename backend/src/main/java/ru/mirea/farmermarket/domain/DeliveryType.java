package ru.mirea.farmermarket.domain;

import java.util.Locale;

/** Способ получения заказа. Набор значений совпадает с CHECK-ограничением из КР1. */
public enum DeliveryType {
    PICKUP,
    COURIER,
    POST;

    /** Принимает код, английский или русский вариант из CSV и умного фильтра. */
    public static DeliveryType fromInput(String value) {
        String key = value.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replace('-', '_').replace(' ', '_');
        return switch (key) {
            case "pickup", "самовывоз" -> PICKUP;
            case "courier", "курьер" -> COURIER;
            case "post", "почта" -> POST;
            default -> null;
        };
    }
}
