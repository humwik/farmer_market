package ru.mirea.farmermarket.fx.controller;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionModel;
import javafx.scene.control.Tab;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.DeliveryType;
import ru.mirea.farmermarket.model.Order;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.repository.CustomerRepository;
import ru.mirea.farmermarket.repository.OrderRepository;
import ru.mirea.farmermarket.service.CustomerService;
import ru.mirea.farmermarket.service.OrderService;
import ru.mirea.farmermarket.util.CsvExporter;
import ru.mirea.farmermarket.util.ExcelExporter;
import ru.mirea.farmermarket.util.Exporter;

import java.io.File;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Контроллер главного окна КР2.
 *
 * <p>Распределение ответственности (архитектура):</p>
 * <ul>
 *   <li><b>Controller</b> (этот класс) — только действия пользователя и обновление TableView;</li>
 *   <li><b>Service</b> — бизнес-правила №1–№5, валидация, поиск/фильтры/сортировка/статистика;</li>
 *   <li><b>Repository/DAO</b> — SQL-запросы через PreparedStatement;</li>
 *   <li><b>Database</b> — PostgreSQL, схема и ограничения (общие с КР1).</li>
 * </ul>
 *
 * <p>SQL в обработчиках кнопок НЕ размещается — только вызовы сервиса.</p>
 */
public class MainWindowController implements Initializable {

    // --- слои ниже контроллера (общие классы КР1) ---
    private final OrderRepository orderRepository = new OrderRepository();
    private final CustomerRepository customerRepository = new CustomerRepository();
    private final OrderService orderService = new OrderService(orderRepository, customerRepository);
    private final CustomerService customerService = new CustomerService(customerRepository);

    // --- данные таблиц (ObservableList — коллекция JavaFX для TableView) ---
    private final ObservableList<Order> ordersData = FXCollections.observableArrayList();
    private final ObservableList<Customer> customersData = FXCollections.observableArrayList();
    private final Map<Integer, Customer> customersById = new HashMap<>();

    // --- вкладка «Заказы» ---
    @FXML private TableView<Order> ordersTable;
    @FXML private TableColumn<Order, Number> colOrderId;
    @FXML private TableColumn<Order, String> colOrderDate;
    @FXML private TableColumn<Order, String> colOrderCustomer;
    @FXML private TableColumn<Order, String> colOrderStatus;
    @FXML private TableColumn<Order, Number> colOrderPrice;
    @FXML private TableColumn<Order, String> colOrderDelivery;
    @FXML private TableColumn<Order, String> colOrderComment;

    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilterCombo;
    @FXML private ComboBox<String> deliveryFilterCombo;
    @FXML private ComboBox<String> sortFieldCombo;
    @FXML private ComboBox<String> sortDirectionCombo;
    @FXML private Label ordersCountLabel;

    // --- панель сведений о выбранном заказе (просмотр связанных данных) ---
    @FXML private Label detailIdValue;
    @FXML private Label detailDateValue;
    @FXML private Label detailStatusValue;
    @FXML private Label detailPriceValue;
    @FXML private Label detailDeliveryValue;
    @FXML private Label detailCommentValue;
    @FXML private Label detailCustomerNameValue;
    @FXML private Label detailCustomerPhoneValue;
    @FXML private Label detailCustomerEmailValue;

    // --- вкладка «Покупатели» ---
    @FXML private TableView<Customer> customersTable;
    @FXML private TableColumn<Customer, Number> colCustomerId;
    @FXML private TableColumn<Customer, String> colCustomerName;
    @FXML private TableColumn<Customer, String> colCustomerPhone;
    @FXML private TableColumn<Customer, String> colCustomerEmail;
    @FXML private TextField customerSearchField;
    @FXML private Tab ordersTab;

    // ==================================================================
    //  Инициализация
    // ==================================================================

    @Override
    public void initialize(URL url, ResourceBundle bundle) {
        setupOrdersTable();
        setupCustomersTable();
        setupCombos();

        // Выбор строки таблицы обновляет панель сведений (включая данные покупателя)
        ordersTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldOrder, newOrder) -> showOrderDetails(newOrder));

        // Enter в строке поиска = применить поиск/фильтры/сортировку
        searchField.setOnAction(e -> onApply());
        customerSearchField.setOnAction(e -> onSearchCustomer());

        loadCustomers();
        reloadOrders();
    }

    private void setupOrdersTable() {
        colOrderId.setCellValueFactory(cd ->
                new SimpleObjectProperty<>(cd.getValue().getId()));
        colOrderDate.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getOrderDate().toString()));
        // Пользователю показываем имя покупателя, а не технический customer_id
        colOrderCustomer.setCellValueFactory(cd -> {
            Customer c = customersById.get(cd.getValue().getCustomerId());
            return new SimpleStringProperty(c != null ? c.getName()
                    : "покупатель №" + cd.getValue().getCustomerId());
        });
        colOrderStatus.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getStatus().getLabel()));
        colOrderPrice.setCellValueFactory(cd ->
                new SimpleObjectProperty<>(cd.getValue().getTotalPrice()));
        colOrderDelivery.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getDeliveryType().getLabel()));
        colOrderComment.setCellValueFactory(cd -> {
            String comment = cd.getValue().getComment();
            return new SimpleStringProperty(comment == null ? "" : comment);
        });
        ordersTable.setItems(ordersData);
    }

    private void setupCustomersTable() {
        colCustomerId.setCellValueFactory(cd ->
                new SimpleObjectProperty<>(cd.getValue().getId()));
        colCustomerName.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getName()));
        colCustomerPhone.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getPhone()));
        colCustomerEmail.setCellValueFactory(cd ->
                new SimpleStringProperty(cd.getValue().getEmail()));
        customersTable.setItems(customersData);
    }

    private void setupCombos() {
        statusFilterCombo.getItems().setAll("Все статусы");
        for (OrderStatus s : OrderStatus.values()) {
            statusFilterCombo.getItems().add(s.getLabel());
        }
        statusFilterCombo.setValue("Все статусы");

        deliveryFilterCombo.getItems().setAll("Все типы доставки");
        for (DeliveryType d : DeliveryType.values()) {
            deliveryFilterCombo.getItems().add(d.getLabel());
        }
        deliveryFilterCombo.setValue("Все типы доставки");

        sortFieldCombo.getItems().setAll("По дате", "По сумме");
        sortFieldCombo.setValue("По дате");
        sortDirectionCombo.getItems().setAll("По возрастанию", "По убыванию");
        sortDirectionCombo.setValue("По возрастанию");
    }

    // ==================================================================
    //  Загрузка данных
    // ==================================================================

    private void loadCustomers() {
        try {
            List<Customer> all = customerService.getAll();
            customersById.clear();
            for (Customer c : all) {
                customersById.put(c.getId(), c);
            }
            customersData.setAll(all);
            // Список покупателей в диалоге заказа тоже нужно обновить
            ordersTable.refresh();
        } catch (RuntimeException e) {
            showError(e);
        }
    }

    private void reloadOrders() {
        try {
            ordersData.setAll(orderService.getAll());
            updateOrdersCount();
        } catch (RuntimeException e) {
            showError(e);
        }
    }

    private void updateOrdersCount() {
        ordersCountLabel.setText("Показано заказов: " + ordersData.size());
    }

    // ==================================================================
    //  Поиск + фильтрация + сортировка
    // ==================================================================

    /**
     * Одна кнопка — один комбинированный запрос: поиск (номер заказа / дата /
     * имя покупателя), фильтры по статусу и доставке выполняются SQL-ом
     * (PreparedStatement, без конкатенации), сортировка — в Java через Stream API.
     */
    @FXML
    private void onApply() {
        try {
            String text = searchField.getText();
            OrderStatus status = selectedStatus();
            DeliveryType delivery = selectedDelivery();
            OrderService.SortField field = "По сумме".equals(sortFieldCombo.getValue())
                    ? OrderService.SortField.PRICE : OrderService.SortField.DATE;
            OrderService.Direction direction = "По убыванию".equals(sortDirectionCombo.getValue())
                    ? OrderService.Direction.DESC : OrderService.Direction.ASC;

            List<Order> result = orderService.findOrders(text, status, delivery, field, direction);
            ordersData.setAll(result);
            updateOrdersCount();
        } catch (RuntimeException e) {
            showError(e);
        }
    }

    @FXML
    private void onResetFilters() {
        searchField.clear();
        statusFilterCombo.setValue("Все статусы");
        deliveryFilterCombo.setValue("Все типы доставки");
        sortFieldCombo.setValue("По дате");
        sortDirectionCombo.setValue("По возрастанию");
        reloadOrders();
    }

    private OrderStatus selectedStatus() {
        String selected = statusFilterCombo.getValue();
        for (OrderStatus s : OrderStatus.values()) {
            if (s.getLabel().equals(selected)) {
                return s;
            }
        }
        return null;
    }

    private DeliveryType selectedDelivery() {
        String selected = deliveryFilterCombo.getValue();
        for (DeliveryType d : DeliveryType.values()) {
            if (d.getLabel().equals(selected)) {
                return d;
            }
        }
        return null;
    }

    // ==================================================================
    //  CRUD заказов
    // ==================================================================

    @FXML
    private void onAddOrder() {
        if (customersById.isEmpty()) {
            showInfo("Сначала добавьте покупателя: вкладка «Покупатели» → «Добавить».");
            return;
        }
        if (openOrderDialog(null)) {
            onApply();
        }
    }

    @FXML
    private void onEditOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInfo("Выберите заказ в таблице, который хотите изменить.");
            return;
        }
        if (openOrderDialog(selected)) {
            onApply();
        }
    }

    @FXML
    private void onDeleteOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInfo("Выберите заказ в таблице, который хотите удалить.");
            return;
        }
        // Обязательное подтверждение удаления (требование КР2)
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Удаление заказа");
        confirm.setHeaderText("Удалить заказ №" + selected.getId() + "?");
        confirm.setContentText("Покупатель: " + customerName(selected.getCustomerId())
                + ", сумма: " + selected.getTotalPrice() + " руб. Действие нельзя отменить.");
        confirm.showAndWait().ifPresent(button -> {
            if (button != ButtonType.OK) {
                return;
            }
            try {
                // Бизнес-правило №5 (нельзя удалить COMPLETED) проверяет сервис
                orderService.delete(selected.getId());
                ordersData.remove(selected);
                updateOrdersCount();
            } catch (BusinessException | EntityNotFoundException e) {
                showError(e);   // например: «Правило №5: ... удаление завершённого заказа запрещено»
            }
        });
    }

    @FXML
    private void onRefreshOrders() {
        onResetFilters();
        loadCustomers();
    }

    /** Загрузка и показ диалога заказа; true — если заказ сохранён. */
    private boolean openOrderDialog(Order editing) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/order-dialog.fxml"));
            Parent root = loader.load();

            OrderDialogController dialog = loader.getController();
            List<Customer> customers = new ArrayList<>(customersById.values());
            customers.sort(Comparator.comparing(Customer::getName));
            dialog.initData(orderService, customers, editing);

            Stage stage = new Stage();
            stage.setTitle(editing == null ? "Новый заказ" : "Заказ №" + editing.getId());
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner((Stage) ordersTable.getScene().getWindow());
            stage.setScene(new Scene(root));
            stage.showAndWait();
            return dialog.isApproved();
        } catch (Exception e) {
            showError(e);
            return false;
        }
    }

    // ==================================================================
    //  CRUD покупателей (связанная сущность)
    // ==================================================================

    @FXML
    private void onAddCustomer() {
        if (openCustomerDialog(null)) {
            afterCustomerChanged();
        }
    }

    @FXML
    private void onEditCustomer() {
        Customer selected = customersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInfo("Выберите покупателя в таблице, которого хотите изменить.");
            return;
        }
        if (openCustomerDialog(selected)) {
            afterCustomerChanged();
        }
    }

    @FXML
    private void onDeleteCustomer() {
        Customer selected = customersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInfo("Выберите покупателя в таблице, которого хотите удалить.");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Удаление покупателя");
        confirm.setHeaderText("Удалить покупателя «" + selected.getName() + "»?");
        confirm.setContentText("Если у покупателя есть заказы, удаление будет запрещено "
                + "(FOREIGN KEY RESTRICT).");
        confirm.showAndWait().ifPresent(button -> {
            if (button != ButtonType.OK) {
                return;
            }
            try {
                customerService.delete(selected.getId());
                afterCustomerChanged();
            } catch (BusinessException | EntityNotFoundException e) {
                showError(e);   // например: «Нельзя удалить покупателя: к нему привязаны заказы»
            }
        });
    }

    @FXML
    private void onSearchCustomer() {
        String text = customerSearchField.getText();
        try {
            if (text == null || text.trim().isEmpty()) {
                customersData.setAll(customerService.getAll());
            } else {
                customersData.setAll(customerService.searchByName(text));
            }
        } catch (RuntimeException e) {
            showError(e);
        }
    }

    @FXML
    private void onRefreshCustomers() {
        customerSearchField.clear();
        afterCustomerChanged();
    }

    private void afterCustomerChanged() {
        loadCustomers();
        reloadOrders();   // имена покупателей в таблице заказов могли измениться
    }

    private boolean openCustomerDialog(Customer editing) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/customer-dialog.fxml"));
            Parent root = loader.load();

            CustomerDialogController dialog = loader.getController();
            dialog.initData(customerService, editing);

            Stage stage = new Stage();
            stage.setTitle(editing == null ? "Новый покупатель" : "Покупатель №" + editing.getId());
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner((Stage) customersTable.getScene().getWindow());
            stage.setScene(new Scene(root));
            stage.showAndWait();
            return dialog.isApproved();
        } catch (Exception e) {
            showError(e);
            return false;
        }
    }

    // ==================================================================
    //  Статистика и экспорт
    // ==================================================================

    @FXML
    private void onShowStatistics() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/statistics-window.fxml"));
            Parent root = loader.load();

            StatisticsController stats = loader.getController();
            stats.initData(orderService);

            Stage stage = new Stage();
            stage.setTitle("Статистика по заказам");
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner((Stage) ordersTable.getScene().getWindow());
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception e) {
            showError(e);
        }
    }

    /**
     * Экспорт текущего набора данных. Путь выбирает пользователь через FileChooser
     * (жёстко прописанных путей нет). Полиморфизм: один и тот же метод export()
     * вызывается у ExcelExporter или CsvExporter в зависимости от расширения файла.
     */
    @FXML
    private void onExport() {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Экспорт данных");
            chooser.setInitialFileName("farmer_market_"
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")));
            chooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"),
                    new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"));
            File file = chooser.showSaveDialog(ordersTable.getScene().getWindow());
            if (file == null) {
                return;   // пользователь отменил выбор файла
            }

            Exporter exporter = file.getName().toLowerCase().endsWith(".csv")
                    ? new CsvExporter()
                    : new ExcelExporter();
            String path = exporter.export(
                    new ArrayList<>(customersData),
                    new ArrayList<>(ordersData),
                    file.toPath());
            showInfo("Экспорт завершён:\n" + path);
        } catch (Exception e) {
            showError(e);
        }
    }

    // ==================================================================
    //  Панель сведений и вспомогательные методы
    // ==================================================================

    /** Просмотр выбранного заказа и его покупателя (связь 1:N) без открытия консоли/БД. */
    private void showOrderDetails(Order order) {
        if (order == null) {
            detailIdValue.setText("—");
            detailDateValue.setText("—");
            detailStatusValue.setText("—");
            detailPriceValue.setText("—");
            detailDeliveryValue.setText("—");
            detailCommentValue.setText("—");
            detailCustomerNameValue.setText("—");
            detailCustomerPhoneValue.setText("—");
            detailCustomerEmailValue.setText("—");
            return;
        }
        detailIdValue.setText(String.valueOf(order.getId()));
        detailDateValue.setText(order.getOrderDate().toString());
        detailStatusValue.setText(order.getStatus().getLabel());
        detailPriceValue.setText(order.getTotalPrice().toPlainString() + " руб.");
        detailDeliveryValue.setText(order.getDeliveryType().getLabel());
        detailCommentValue.setText(order.getComment() == null || order.getComment().isEmpty()
                ? "—" : order.getComment());

        Customer customer = customersById.get(order.getCustomerId());
        detailCustomerNameValue.setText(customer != null ? customer.getName() : "не найден");
        detailCustomerPhoneValue.setText(customer != null ? customer.getPhone() : "—");
        detailCustomerEmailValue.setText(customer != null ? customer.getEmail() : "—");
    }

    private String customerName(int customerId) {
        Customer c = customersById.get(customerId);
        return c != null ? c.getName() : "покупатель №" + customerId;
    }

    /** Единая точка показа ошибок: понятное сообщение, без stack trace в интерфейсе. */
    private void showError(Throwable e) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText("Операция не выполнена");
        alert.setContentText(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        alert.showAndWait();
    }

    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Информация");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Переключение на вкладку заказов (кнопка «К заказам» из панели покупателей). */
    @FXML
    private void goToOrdersTab() {
        ordersTab.getTabPane().getSelectionModel().select(ordersTab);
    }
}
