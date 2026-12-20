package ru.mirea.farmermarket.util;

import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.Order;

import java.util.List;

/**
 * Вывод таблиц в консоль с выравниванием колонок.
 */
public final class TablePrinter {

    public static final String ORDER_HEADER =
            String.format("%-5s %-6s %-12s %-12s %-14s %-11s %s",
                    "ID", "Клиент", "Дата", "Статус", "Сумма", "Доставка", "Комментарий");

    private TablePrinter() {
    }

    public static void printOrders(List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            System.out.println("  (записей не найдено)");
            return;
        }
        System.out.println("  " + ORDER_HEADER);
        System.out.println("  " + line(ORDER_HEADER.length()));
        for (Order order : orders) {
            System.out.println("  " + order.toTableRow());
        }
        System.out.println("  Всего записей: " + orders.size());
    }

    public static void printCustomers(List<Customer> customers) {
        String header = String.format("%-5s %-30s %-20s %s", "ID", "ФИО", "Телефон", "Email");
        if (customers == null || customers.isEmpty()) {
            System.out.println("  (записей не найдено)");
            return;
        }
        System.out.println("  " + header);
        System.out.println("  " + line(header.length()));
        for (Customer customer : customers) {
            System.out.println("  " + String.format("%-5d %-30s %-20s %s",
                    customer.getId(), customer.getName(),
                    customer.getPhone(), customer.getEmail()));
        }
        System.out.println("  Всего записей: " + customers.size());
    }

    /** Разделитель разделов меню. */
    public static void section(String title) {
        System.out.println();
        System.out.println("========== " + title + " ==========");
    }

    /** Горизонтальная линия заданной длины (Java 8 — метод String.repeat недоступен). */
    private static String line(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append('-');
        }
        return sb.toString();
    }
}
