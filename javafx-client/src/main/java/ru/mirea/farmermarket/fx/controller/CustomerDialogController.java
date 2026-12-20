package ru.mirea.farmermarket.fx.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import ru.mirea.farmermarket.exception.BusinessException;
import ru.mirea.farmermarket.exception.EntityNotFoundException;
import ru.mirea.farmermarket.model.Customer;
import ru.mirea.farmermarket.service.CustomerService;

/**
 * Контроллер диалога добавления/редактирования покупателя.
 * Обязательные поля, длина и формат email проверяются до сохранения.
 */
public class CustomerDialogController {

    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private TextField phoneField;
    @FXML private TextField emailField;
    @FXML private Label errorLabel;

    private CustomerService customerService;
    private Customer editing;       // null — режим добавления
    private Customer result;
    private boolean approved;

    /** Вызывается главным контроллером после загрузки FXML, до показа окна. */
    public void initData(CustomerService customerService, Customer customer) {
        this.customerService = customerService;
        this.editing = customer;
        if (customer == null) {
            formTitle.setText("Новый покупатель");
        } else {
            formTitle.setText("Покупатель №" + customer.getId());
            nameField.setText(customer.getName());
            phoneField.setText(customer.getPhone());
            emailField.setText(customer.getEmail());
        }
    }

    public Customer getResult() {
        return result;
    }

    public boolean isApproved() {
        return approved;
    }

    @FXML
    private void onSave() {
        errorLabel.setText("");
        try {
            // --- валидация пользовательского ввода ---
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            String phone = phoneField.getText() == null ? "" : phoneField.getText().trim();
            String email = emailField.getText() == null ? "" : emailField.getText().trim();

            if (name.isEmpty()) {
                fail("ФИО покупателя не может быть пустым.");
                return;
            }
            if (name.length() < 2) {
                fail("ФИО слишком короткое (минимум 2 символа).");
                return;
            }
            if (phone.isEmpty()) {
                fail("Телефон не может быть пустым.");
                return;
            }
            if (!phone.matches("[0-9+()\\-\\s]{6,20}")) {
                fail("Телефон может содержать только цифры, пробелы и символы + ( ) - (6–20 знаков).");
                return;
            }
            if (email.isEmpty()) {
                fail("Email не может быть пустым.");
                return;
            }
            if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}")) {
                fail("Email указан неверно. Пример: ivanov@example.org");
                return;
            }

            // --- бизнес-правила и ограничения UNIQUE проверяет сервис ---
            if (editing == null) {
                result = customerService.create(name, phone, email);
            } else {
                Customer updated = new Customer(editing.getId(), name, phone, email);
                customerService.update(updated);
                result = updated;
            }
            approved = true;
            close();
        } catch (BusinessException | EntityNotFoundException e) {
            fail(e.getMessage());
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
        ((Stage) errorLabel.getScene().getWindow()).close();
    }
}
