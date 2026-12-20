package ru.mirea.farmermarket.util;

import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.Order;

import java.nio.file.Path;
import java.util.List;

/**
 * Интерфейс экспорта данных. Ещё одна демонстрация полиморфизма:
 * один и тот же метод вызывается у {@link ExcelExporter} и {@link CsvExporter},
 * а конкретная реализация определяется во время выполнения.
 */
public interface Exporter {

    /** Экспорт покупателей и заказов в файл (путь по умолчанию — для консольной КР1). @return путь к созданному файлу. */
    String export(List<Customer> customers, List<Order> orders) throws Exception;

    /**
     * Экспорт в конкретный файл — путь выбирает пользователь через FileChooser (КР2).
     * @return путь к созданному файлу
     */
    String export(List<Customer> customers, List<Order> orders, Path targetFile) throws Exception;

    /** Расширение файла (например, ".xlsx"). */
    String getExtension();
}
