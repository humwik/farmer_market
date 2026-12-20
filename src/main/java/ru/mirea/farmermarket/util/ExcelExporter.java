package ru.mirea.farmermarket.util;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.Order;

import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Экспорт данных из PostgreSQL в файл Microsoft Excel (.xlsx)
 * с помощью библиотеки Apache POI.
 */
public class ExcelExporter implements Exporter {

    private static final String[] CUSTOMER_HEADERS =
            {"ID", "ФИО покупателя", "Телефон", "Email"};
    private static final String[] ORDER_HEADERS =
            {"ID заказа", "ID покупателя", "Дата", "Статус", "Сумма, руб.", "Доставка", "Комментарий"};

    @Override
    public String export(List<Customer> customers, List<Order> orders) throws IOException {
        // папка для выгрузок может не существовать при первом запуске
        java.nio.file.Files.createDirectories(java.nio.file.Paths.get("export"));
        return export(customers, orders, java.nio.file.Paths.get(buildFileName()));
    }

    @Override
    public String export(List<Customer> customers, List<Order> orders,
                         java.nio.file.Path targetFile) throws IOException {
        // каталог, выбранный пользователем, тоже может отсутствовать
        if (targetFile.getParent() != null) {
            java.nio.file.Files.createDirectories(targetFile.getParent());
        }

        // try-with-resources: книга и поток закрываются автоматически
        try (Workbook workbook = new XSSFWorkbook();
             FileOutputStream out = new FileOutputStream(targetFile.toFile())) {

            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle numberStyle = createNumberStyle(workbook);

            writeSheet(workbook, "Покупатели", CUSTOMER_HEADERS, customers, orders, headerStyle, numberStyle, true);
            writeSheet(workbook, "Заказы", ORDER_HEADERS, customers, orders, headerStyle, numberStyle, false);

            workbook.write(out);
        }
        return targetFile.toString();
    }

    @Override
    public String getExtension() {
        return ".xlsx";
    }

    private void writeSheet(Workbook workbook, String sheetName, String[] headers,
                            List<Customer> customers, List<Order> orders,
                            CellStyle headerStyle, CellStyle numberStyle, boolean customersSheet) {
        Sheet sheet = workbook.createSheet(sheetName);

        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        int rowIndex = 1;
        if (customersSheet) {
            for (Customer customer : customers) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(customer.getId());
                row.createCell(1).setCellValue(customer.getName());
                row.createCell(2).setCellValue(customer.getPhone());
                row.createCell(3).setCellValue(customer.getEmail());
            }
        } else {
            for (Order order : orders) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(order.getId());
                row.createCell(1).setCellValue(order.getCustomerId());
                row.createCell(2).setCellValue(order.getOrderDate().toString());
                row.createCell(3).setCellValue(order.getStatus().name());

                Cell priceCell = row.createCell(4);
                priceCell.setCellValue(order.getTotalPrice().doubleValue());
                priceCell.setCellStyle(numberStyle);

                row.createCell(5).setCellValue(order.getDeliveryType().name());
                row.createCell(6).setCellValue(order.getComment() == null ? "" : order.getComment());
            }
        }

        // Автоподбор ширины колонок
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private CellStyle createNumberStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
        return style;
    }

    private String buildFileName() {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "export/farmer_market_" + stamp + ".xlsx";
    }
}
