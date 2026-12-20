package ru.mirea.farmermarket.android.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

import ru.mirea.farmermarket.android.model.ApiModels;

/**
 * Единая локализация технических enum-кодов backend для Android UI.
 *
 * <p>JSON enum-коды остаются без изменений, а русские названия задаются только
 * на уровне интерфейса.</p>
 */
public final class UiText {
    private static final Locale RU = Locale.forLanguageTag("ru-RU");

    private UiText() {
    }

    public static String role(ApiModels.Role role) {
        if (role == null) return "—";
        return switch (role) {
            case ADMIN -> "Администратор";
            case MANAGER -> "Менеджер";
            case VIEWER -> "Наблюдатель";
        };
    }

    public static String roles(Collection<ApiModels.Role> roles) {
        if (roles == null || roles.isEmpty()) return "—";
        return roles.stream().map(UiText::role).collect(Collectors.joining(", "));
    }

    public static String orderStatus(ApiModels.OrderStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case CREATED -> "Создан";
            case CONFIRMED -> "Подтверждён";
            case PROCESSING -> "В обработке";
            case COMPLETED -> "Завершён";
            case CANCELLED -> "Отменён";
        };
    }

    public static String priority(ApiModels.PriorityLevel priority) {
        if (priority == null) return "—";
        return switch (priority) {
            case NOT_APPLICABLE -> "Не применяется";
            case LOW -> "Низкий";
            case NORMAL -> "Обычный";
            case HIGH -> "Высокий";
            case URGENT -> "Срочный";
        };
    }

    public static String delivery(ApiModels.DeliveryType type) {
        if (type == null) return "—";
        return switch (type) {
            case PICKUP -> "Самовывоз";
            case COURIER -> "Курьер";
            case POST -> "Почта";
        };
    }

    /** Форматирует денежную сумму в рублях безScientific-нотации. */
    public static String money(BigDecimal value) {
        if (value == null) return "—";
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(RU);
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator(' ');
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value) + " ₽";
    }

    public static String yesNo(boolean value) {
        return value ? "Да" : "Нет";
    }

    public static String customer(ApiModels.Customer customer) {
        if (customer == null) return "Без покупателя";
        StringBuilder result = new StringBuilder(customer.name == null ? "" : customer.name);
        if (customer.email != null && !customer.email.trim().isEmpty()) result.append(" — ").append(customer.email);
        return result.toString();
    }

    public static String auditEvent(String eventType) {
        if (eventType == null) return "—";
        if (eventType.startsWith("ORDER_BULK_")) return "Массовая операция с заказами";
        return switch (eventType) {
            case "LOGIN_SUCCESS" -> "Успешный вход";
            case "PASSWORD_CHANGED" -> "Смена пароля";
            case "INITIAL_PASSWORD_CHANGED" -> "Установка постоянного пароля";
            case "REFRESH_REUSE_DETECTED" -> "Повторное использование refresh-токена";
            case "ORDER_CREATED" -> "Создание заказа";
            case "ORDER_UPDATED" -> "Изменение заказа";
            case "ORDER_ARCHIVED" -> "Архивирование заказа";
            case "ORDER_RESTORED" -> "Восстановление заказа";
            case "ORDER_PERMANENTLY_DELETED" -> "Безвозвратное удаление заказа";
            case "ORDER_CSV_IMPORTED" -> "Импорт заказов из CSV";
            case "ORDER_CSV_EXPORTED" -> "Экспорт заказов в CSV";
            case "CUSTOMER_CREATED" -> "Создание покупателя";
            case "CUSTOMER_UPDATED" -> "Изменение покупателя";
            case "NOTE_CREATED" -> "Создание заметки";
            case "NOTE_UPDATED" -> "Изменение заметки";
            case "NOTE_DELETED" -> "Удаление заметки";
            case "USER_CREATED" -> "Создание пользователя";
            case "USER_UPDATED" -> "Изменение пользователя";
            case "USER_PASSWORD_RESET" -> "Сброс пароля пользователя";
            default -> eventType.toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }
}
