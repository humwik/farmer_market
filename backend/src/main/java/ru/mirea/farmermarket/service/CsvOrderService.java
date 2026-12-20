package ru.mirea.farmermarket.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.farmermarket.config.AppProperties;
import ru.mirea.farmermarket.domain.Customer;
import ru.mirea.farmermarket.domain.CustomerOrder;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.UserAccount;
import ru.mirea.farmermarket.dto.ImportDtos.ImportMode;
import ru.mirea.farmermarket.dto.ImportDtos.ImportPreview;
import ru.mirea.farmermarket.dto.ImportDtos.ImportResult;
import ru.mirea.farmermarket.dto.ImportDtos.RowIssue;
import ru.mirea.farmermarket.dto.OrderDtos.OrderRequest;
import ru.mirea.farmermarket.dto.OrderDtos.OrderResponse;
import ru.mirea.farmermarket.error.BadRequestException;
import ru.mirea.farmermarket.filter.OrderFilterParser;
import ru.mirea.farmermarket.filter.OrderSpecifications;
import ru.mirea.farmermarket.repository.CustomerRepository;
import ru.mirea.farmermarket.repository.OrderRepository;
import ru.mirea.farmermarket.security.CurrentUserService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Защищённый CSV import/export заказов.
 *
 * <p>Покупатель в файле задаётся email и должен быть активным. Предварительная проверка
 * отделена от импорта: ошибки видны до записи в базу. При экспорте нейтрализуются значения,
 * которые Excel может принять за формулы.</p>
 */
@Service
public class CsvOrderService {
    private static final String[] HEADERS = {
            "orderNumber", "customerEmail", "orderDate", "status", "totalPrice", "deliveryType", "paid", "comment", "tags"
    };

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final OrderService orderService;
    private final CurrentUserService currentUser;
    private final OrderFilterParser parser;
    private final OrderMapper mapper;
    private final Validator validator;
    private final AppProperties properties;
    private final AuditService audit;

    public CsvOrderService(OrderRepository orders, CustomerRepository customers, OrderService orderService,
                           CurrentUserService currentUser, OrderFilterParser parser, OrderMapper mapper,
                           Validator validator, AppProperties properties, AuditService audit) {
        this.orders = orders;
        this.customers = customers;
        this.orderService = orderService;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.validator = validator;
        this.properties = properties;
        this.audit = audit;
    }

    /** Проверяет CSV без записи в базу. */
    @Transactional(readOnly = true)
    public ImportPreview preview(MultipartFile file, ImportMode mode) {
        ParsedFile parsed = parse(file, mode == null ? ImportMode.CREATE_ONLY : mode);
        return new ImportPreview(parsed.totalRows(), parsed.rows().size(), parsed.issues().size(), parsed.issues());
    }

    /** Применяет только корректные строки и возвращает подробный итог. */
    @Transactional
    public ImportResult apply(MultipartFile file, ImportMode mode) {
        ImportMode effectiveMode = mode == null ? ImportMode.CREATE_ONLY : mode;
        ParsedFile parsed = parse(file, effectiveMode);
        UserAccount actor = currentUser.requireEntity();
        int created = 0;
        int updated = 0;
        int skipped = parsed.issues().size();
        List<RowIssue> runtimeIssues = new ArrayList<>(parsed.issues());

        for (ParsedRow row : parsed.rows()) {
            try {
                CustomerOrder existing = orders.findByOrderNumberIgnoreCase(row.request().orderNumber()).orElse(null);
                if (existing != null && effectiveMode == ImportMode.CREATE_ONLY) {
                    runtimeIssues.add(new RowIssue(row.rowNumber(), "orderNumber", "Запись уже существует"));
                    skipped++;
                    continue;
                }
                orderService.upsertFromImport(existing, row.request(), actor);
                if (existing == null) created++; else updated++;
            } catch (RuntimeException ex) {
                runtimeIssues.add(new RowIssue(row.rowNumber(), "row", safeMessage(ex)));
                skipped++;
            }
        }
        audit.record("ORDER_CSV_IMPORTED", "ORDER", null, "Импортирован CSV с заказами",
                Map.of("created", created, "updated", updated, "skipped", skipped, "mode", effectiveMode.name()));
        return new ImportResult(parsed.totalRows(), created, updated, skipped, List.copyOf(runtimeIssues));
    }

    /** Потоково экспортирует выборку текущего фильтра без загрузки всех строк в память. */
    @Transactional(readOnly = true)
    public void export(String query, OutputStream output) throws IOException {
        // BOM записывается до создания CSVPrinter, иначе заголовок окажется перед BOM.
        output.write("\ufeff".getBytes(StandardCharsets.UTF_8));
        var specification = OrderSpecifications.from(parser.parse(query));
        try (Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())) {
            int page = 0;
            while (true) {
                var result = orders.findAll(specification,
                        PageRequest.of(page, 500, Sort.by("orderDate").ascending().and(Sort.by("orderNumber").ascending())));
                for (CustomerOrder order : result.getContent()) {
                    OrderResponse dto = mapper.toResponse(order);
                    printer.printRecord(
                            safeCell(dto.orderNumber()), safeCell(dto.customerEmail()), dto.orderDate(),
                            dto.status(), dto.totalPrice(), dto.deliveryType(), dto.paid(),
                            safeCell(dto.comment()), safeCell(String.join("|", dto.tags())));
                }
                if (result.isLast()) break;
                page++;
            }
            printer.flush();
        }
        audit.record("ORDER_CSV_EXPORTED", "ORDER", null, "Экспортирована выборка заказов",
                Map.of("query", query == null ? "" : query));
    }

    private ParsedFile parse(MultipartFile file, ImportMode mode) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Выберите непустой CSV-файл");
        List<ParsedRow> validRows = new ArrayList<>();
        List<RowIssue> issues = new ArrayList<>();
        Set<String> numbersInFile = new LinkedHashSet<>();
        int total = 0;

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();
        try (Reader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser csv = CSVParser.parse(reader, format)) {
            validateHeaders(csv.getHeaderMap());
            for (CSVRecord record : csv) {
                total++;
                long rowNumber = record.getRecordNumber() + 1;
                if (total > properties.importLimits().maxRows()) {
                    throw new BadRequestException("CSV содержит больше " + properties.importLimits().maxRows() + " строк");
                }
                try {
                    ParsedRow row = toRow(record, rowNumber);
                    Set<ConstraintViolation<OrderRequest>> violations = validator.validate(row.request());
                    if (!violations.isEmpty()) {
                        for (ConstraintViolation<OrderRequest> violation : violations) {
                            issues.add(new RowIssue(rowNumber, violation.getPropertyPath().toString(), violation.getMessage()));
                        }
                        continue;
                    }
                    String key = row.request().orderNumber().toLowerCase(Locale.ROOT);
                    if (!numbersInFile.add(key)) {
                        issues.add(new RowIssue(rowNumber, "orderNumber", "Дубликат номера заказа внутри файла"));
                        continue;
                    }
                    if (mode == ImportMode.CREATE_ONLY
                            && orders.findByOrderNumberIgnoreCase(row.request().orderNumber()).isPresent()) {
                        issues.add(new RowIssue(rowNumber, "orderNumber", "Запись уже существует"));
                        continue;
                    }
                    validRows.add(row);
                } catch (RuntimeException ex) {
                    issues.add(new RowIssue(rowNumber, "row", safeMessage(ex)));
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("Не удалось прочитать CSV в UTF-8");
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Некорректная структура CSV: " + ex.getMessage());
        }
        return new ParsedFile(total, List.copyOf(validRows), List.copyOf(issues));
    }

    private ParsedRow toRow(CSVRecord record, long rowNumber) {
        String customerEmail = required(record, "customerEmail").toLowerCase(Locale.ROOT);
        Customer customer = customers.findByEmailIgnoreCase(customerEmail)
                .filter(Customer::isActive)
                .orElseThrow(() -> new BadRequestException("Правило №1: покупатель не найден или неактивен: " + customerEmail));
        OrderRequest request = new OrderRequest(
                required(record, "orderNumber"),
                customer.getUuid(),
                parseDate(nullable(record, "orderDate")),
                parseStatus(required(record, "status")),
                parseTotal(required(record, "totalPrice")),
                parseDelivery(required(record, "deliveryType")),
                nullable(record, "comment"),
                parseBoolean(nullable(record, "paid")),
                parseTags(nullable(record, "tags")),
                null);
        return new ParsedRow(rowNumber, request);
    }

    private static void validateHeaders(Map<String, Integer> actual) {
        for (String header : HEADERS) {
            if (!actual.containsKey(header)) throw new BadRequestException("Отсутствует колонка: " + header);
        }
    }

    private static String required(CSVRecord record, String field) {
        String value = nullable(record, field);
        if (value == null) throw new BadRequestException("Не заполнено поле " + field);
        return value;
    }

    private static String nullable(CSVRecord record, String field) {
        String value = record.get(field);
        if (value == null) return null;
        value = value.replace("\ufeff", "").trim();
        return value.isEmpty() ? null : value;
    }

    private static LocalDate parseDate(String value) {
        if (value == null) return null;
        try { return LocalDate.parse(value); }
        catch (DateTimeParseException ex) { throw new BadRequestException("Дата должна иметь формат YYYY-MM-DD"); }
    }

    private static BigDecimal parseTotal(String value) {
        try { return new BigDecimal(value.replace(',', '.')); }
        catch (NumberFormatException ex) { throw new BadRequestException("Некорректная сумма totalPrice"); }
    }

    private static boolean parseBoolean(String value) {
        if (value == null) return false;
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes", "да" -> true;
            case "false", "0", "no", "нет" -> false;
            default -> throw new BadRequestException("paid принимает true/false или да/нет");
        };
    }

    private static OrderStatus parseStatus(String value) {
        OrderStatus status = OrderStatus.fromInput(value);
        if (status == null) throw new BadRequestException("Неизвестный status: " + value);
        return status;
    }

    private static DeliveryType parseDelivery(String value) {
        DeliveryType delivery = DeliveryType.fromInput(value);
        if (delivery == null) throw new BadRequestException("Неизвестный deliveryType: " + value);
        return delivery;
    }

    private static Set<String> parseTags(String value) {
        if (value == null) return Set.of();
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        Arrays.stream(value.split("\\|")).map(String::trim).filter(v -> !v.isEmpty())
                .map(v -> v.toLowerCase(Locale.ROOT)).forEach(tags::add);
        return tags;
    }

    private static String safeCell(Object value) {
        if (value == null) return "";
        String cell = String.valueOf(value);
        if (!cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0) return "'" + cell;
        return cell;
    }

    private static String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "Некорректная строка" : message;
    }

    private record ParsedRow(long rowNumber, OrderRequest request) { }
    private record ParsedFile(int totalRows, List<ParsedRow> rows, List<RowIssue> issues) { }
}
