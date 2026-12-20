package ru.mirea.farmermarket.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.model.DeliveryType;
import ru.mirea.farmermarket.model.Order;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.service.OrderService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Контроллер диалога добавления/редактирования заказа.
 *
 * <p>Здесь выполняется <b>валидация пользовательского ввода</b> до сохранения,
 * а бизнес-правила №1–№4 дополнительно проверяются в {@link OrderService}
 * (защита в глубину). Ошибки показываются в красной метке формы — не в консоли.</p>
 */
public class OrderDialogController {

    @FXML private ComboBox<Customer> customerCombo;
    @FXML private DatePicker orderDatePicker;
    @FXML private ComboBox<OrderStatus> statusCombo;
    @FXML private ComboBox<DeliveryType> deliveryCombo;
    @FXML private TextField priceField;
    @FXML private TextArea commentArea;
    @FXML private Label errorLabel;
    @FXML private Label formTitle;

    private OrderService orderService;
    private Order editing;          // null — режим добавления
    private Order result;           // сохранённый заказ
    private boolean approved;       // пользователь нажал «Сохранить» и всё прошло успешно

    /** Вызывается главным контроллером после загрузки FXML, до показа окна. */
    public void initData(OrderService orderService, List<Customer> customers, Order order) {
        this.orderService = orderService;
        this.editing = order;

        // Связанные сущности выбираются из списка (ComboBox), а не вводятся id руками
        customerCombo.setItems(FXCollections.observableArrayList(customers));
        customerCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Customer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getName() + " — " + item.getPhone());
            }
        });
        customerCombo.setButtonCell(customerCombo.getCellFactory().call(null));

        statusCombo.setItems(FXCollections.observableArrayList(OrderStatus.values()));
        statusCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(OrderStatus item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getLabel());
            }
        });
        statusCombo.setButtonCell(statusCombo.getCellFactory().call(null));

        deliveryCombo.setItems(FXCollections.observableArrayList(DeliveryType.values()));
        deliveryCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(DeliveryType item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getLabel());
            }
        });
        deliveryCombo.setButtonCell(deliveryCombo.getCellFactory().call(null));

        if (order == null) {
            formTitle.setText("Новый заказ");
            orderDatePicker.setValue(LocalDate.now());
            deliveryCombo.setValue(DeliveryType.PICKUP);
            statusCombo.setValue(OrderStatus.CREATED);
            statusCombo.setDisable(true);   // статус нового заказа всегда CREATED (задаёт сервис)
        } else {
            formTitle.setText("Заказ №" + order.getId());
            customerCombo.setValue(findCustomer(customers, order.getCustomerId()));
            orderDatePicker.setValue(order.getOrderDate());
            statusCombo.setValue(order.getStatus());
            deliveryCombo.setValue(order.getDeliveryType());
            priceField.setText(order.getTotalPrice().toPlainString());
            commentArea.setText(order.getComment());
        }
    }

    public Order getResult() {
        return result;
    }

    public boolean isApproved() {
        return approved;
    }

    @FXML
    private void onSave() {
        errorLabel.setText("");
        try {
            // --- валидация полей формы (до обращения к сервису/БД) ---
            Customer customer = customerCombo.getValue();
            if (customer == null) {
                fail("Правило №1: выберите покупателя — заказ без покупателя создать нельзя.");
                return;
            }
            LocalDate date = orderDatePicker.getValue();
            if (date == null) {
                fail("Укажите дату заказа.");
                return;
            }
            if (date.isBefore(LocalDate.of(2000, 1, 1)) || date.isAfter(LocalDate.now().plusYears(1))) {
                fail("Дата заказа должна быть в диапазоне с 2000-01-01 и не больше чем на год вперёд.");
                return;
            }
            BigDecimal price;
            try {
                price = new BigDecimal(priceField.getText().trim().replace(',', '.'));
            } catch (NumberFormatException | NullPointerException e) {
                fail("Сумма заказа должна быть числом, например 1500.50");
                return;
            }
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                fail("Правило №3: сумма заказа должна быть больше 0, указано: " + price);
                return;
            }
            String comment = commentArea.getText() == null ? "" : commentArea.getText().trim();
            if (comment.length() > 500) {
                fail("Комментарий слишком длинный: " + comment.length() + " символов (максимум 500).");
                return;
            }

            // --- вызов сервиса: бизнес-правила №1–№4 проверяются там повторно ---
            if (editing == null) {
                result = orderService.create(customer.getId(), date, price, deliveryCombo.getValue(), comment);
            } else {
                Order updated = new Order(editing.getId(), customer.getId(), date,
                        statusCombo.getValue(), price, deliveryCombo.getValue(), comment);
                orderService.update(updated);
                result = updated;
            }
            approved = true;
            close();
        } catch (BusinessException | EntityNotFoundException e) {
            fail(e.getMessage());           // понятное сообщение вместо stack trace
        } catch (RuntimeException e) {
            fail("Непредвиденная ошибка: " + e.getMessage());
        }
    }

    @FXML
    private void onCancel() {
        approved = false;
        close();
    }

    private void fail(String message) {
        errorLabel.setText(message);
    }

    private void close() {
        Stage stage = (Stage) errorLabel.getScene().getWindow();
        stage.close();
    }

    private Customer findCustomer(List<Customer> customers, int id) {
        for (Customer c : customers) {
            if (c.getId() == id) {
                return c;
            }
        }
        return null;
    }
}
