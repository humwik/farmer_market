package ru.mirea.farmermarket.util;

import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.Order;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Дополнительный формат выгрузки — CSV (с разделителем ';' и BOM для Excel).
 * Полиморфизм: метод export() у {@link Exporter} выполняется по-разному
 * в зависимости от реальной реализации объекта.
 */
public class CsvExporter implements Exporter {

    @Override
    public String export(List<Customer> customers, List<Order> orders) throws IOException {
        String path = "export/farmer_market_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                + ".csv";
        java.nio.file.Files.createDirectories(java.nio.file.Paths.get("export"));
        return export(customers, orders, java.nio.file.Paths.get(path));
    }

    @Override
    public String export(List<Customer> customers, List<Order> orders,
                         java.nio.file.Path targetFile) throws IOException {
        String path = targetFile.toString();
        if (targetFile.getParent() != null) {
            java.nio.file.Files.createDirectories(targetFile.getParent());
        }

        // try-with-resources: поток закрывается автоматически
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(path), StandardCharsets.UTF_8)) {

            writer.write('\uFEFF');   // BOM, чтобы Excel открыл кириллицу
            writer.write("Тип;ID;Описание\n");

            for (Customer c : customers) {
                writer.write(String.format("ПОКУПАТЕЛЬ;%d;%s;%s;%s%n",
                        c.getId(), c.getName(), c.getPhone(), c.getEmail()));
            }
            for (Order o : orders) {
                writer.write(String.format("ЗАКАЗ;%d;%d;%s;%s;%s;%s;%s%n",
                        o.getId(), o.getCustomerId(), o.getOrderDate(),
                        o.getStatus(), o.getTotalPrice(), o.getDeliveryType(),
                        o.getComment() == null ? "" : o.getComment()));
            }
        }
        return path;
    }

    @Override
    public String getExtension() {
        return ".csv";
    }
}
