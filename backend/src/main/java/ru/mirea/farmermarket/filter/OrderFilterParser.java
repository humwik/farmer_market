package ru.mirea.farmermarket.filter;

import org.springframework.stereotype.Component;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;
import ru.mirea.farmermarket.error.BadRequestException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбирает человекочитаемый фильтр заказов в типобезопасную модель.
 *
 * <p>Исходная строка фильтра не объединяется с SQL/JPQL. Парсер принимает только
 * известные команды, а Criteria API передаёт значения через параметры.</p>
 */
@Component
public class OrderFilterParser {
    private static final Pattern TOKEN = Pattern.compile("\\\"([^\\\"]*)\\\"|(\\S+)");
    private static final Pattern AMOUNT = Pattern.compile("^(?:сумма|sum|total)(<=|>=|=|<|>)([0-9]+(?:[.,][0-9]{1,2})?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000.00");

    /** Разбирает строку; по умолчанию исключает архивные заказы. */
    public OrderFilter parse(String source) {
        List<String> free = new ArrayList<>();
        String customer = null;
        OrderStatus status = null;
        Boolean paid = null;
        PriorityLevel priority = null;
        DeliveryType delivery = null;
        String tag = null;
        Boolean archived = false;
        List<OrderFilter.AmountConstraint> amounts = new ArrayList<>();

        if (source == null || source.isBlank()) {
            return new OrderFilter("", null, null, null, null, null, null, false, List.of());
        }
        if (source.length() > 500) throw new BadRequestException("Строка фильтра слишком длинная");

        Matcher matcher = TOKEN.matcher(source.trim());
        while (matcher.find()) {
            String raw = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            String token = raw.trim();
            if (token.isEmpty()) continue;
            String lower = token.toLowerCase(Locale.ROOT);

            Matcher amountMatcher = AMOUNT.matcher(lower);
            if (amountMatcher.matches()) {
                BigDecimal value = new BigDecimal(amountMatcher.group(2).replace(',', '.'));
                if (value.compareTo(BigDecimal.ZERO) <= 0 || value.compareTo(MAX_AMOUNT) > 0) {
                    throw new BadRequestException("Сумма в фильтре должна быть от 0.01 до 1000000");
                }
                amounts.add(new OrderFilter.AmountConstraint(operator(amountMatcher.group(1)), value));
                continue;
            }

            int colon = token.indexOf(':');
            if (colon > 0) {
                String key = lower.substring(0, colon);
                String value = stripQuotes(token.substring(colon + 1).trim());
                String normalized = value.toLowerCase(Locale.ROOT);
                switch (key) {
                    case "покупатель", "customer" -> customer = value;
                    case "статус", "status" -> status = status(normalized);
                    case "оплачен", "paid" -> paid = booleanValue(normalized, "оплачен");
                    case "приоритет", "priority" -> priority = priority(normalized);
                    case "доставка", "delivery" -> delivery = delivery(normalized);
                    case "тег", "tag" -> tag = value;
                    case "архив", "archived" -> archived = archivedValue(normalized);
                    default -> free.add(token);
                }
            } else {
                free.add(token);
            }
        }
        return new OrderFilter(String.join(" ", free), blankToNull(customer), status, paid, priority,
                delivery, blankToNull(tag), archived, List.copyOf(amounts));
    }

    private static OrderFilter.Operator operator(String value) {
        return switch (value) {
            case "<" -> OrderFilter.Operator.LT;
            case "<=" -> OrderFilter.Operator.LTE;
            case "=" -> OrderFilter.Operator.EQ;
            case ">=" -> OrderFilter.Operator.GTE;
            case ">" -> OrderFilter.Operator.GT;
            default -> throw new BadRequestException("Неизвестный оператор сравнения суммы");
        };
    }

    private static OrderStatus status(String value) {
        OrderStatus result = OrderStatus.fromInput(value);
        if (result == null) throw new BadRequestException("Неизвестный статус: " + value);
        return result;
    }

    private static PriorityLevel priority(String value) {
        PriorityLevel result = PriorityLevel.fromInput(value);
        if (result == null) throw new BadRequestException("Неизвестный приоритет: " + value);
        return result;
    }

    private static DeliveryType delivery(String value) {
        DeliveryType result = DeliveryType.fromInput(value);
        if (result == null) throw new BadRequestException("Неизвестный способ доставки: " + value);
        return result;
    }

    private static Boolean booleanValue(String value, String field) {
        return switch (value) {
            case "да", "yes", "true", "1" -> true;
            case "нет", "no", "false", "0" -> false;
            default -> throw new BadRequestException("Поле «" + field + "» принимает да/нет");
        };
    }

    private static Boolean archivedValue(String value) {
        if (value.equals("все") || value.equals("all")) return null;
        return booleanValue(value, "архив");
    }

    private static String stripQuotes(String value) {
        return value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")
                ? value.substring(1, value.length() - 1) : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
