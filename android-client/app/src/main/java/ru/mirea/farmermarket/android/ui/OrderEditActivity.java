package ru.mirea.farmermarket.android.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import ru.mirea.farmermarket.android.R;
import ru.mirea.farmermarket.android.model.ApiModels;
import ru.mirea.farmermarket.android.util.UiText;

/** Создание и редактирование карточки заказа. */
public final class OrderEditActivity extends SecureActivity {
    public static final String EXTRA_ORDER_ID = "order_id";

    private EditText orderNumber;
    private EditText orderDate;
    private EditText totalPrice;
    private EditText comment;
    private EditText tags;
    private Spinner customer;
    private Spinner status;
    private Spinner deliveryType;
    private CheckBox paid;
    private ProgressBar progress;
    private View save;

    private final List<ApiModels.Customer> customers = new ArrayList<>();
    private ApiModels.Order order;
    private String orderId;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().canEdit()) {
            message("Недостаточно прав для изменения заказов");
            finish();
            return;
        }
        setContentView(R.layout.activity_order_edit);

        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        bindViews();
        configureControls();
        loadCustomers();
    }

    private void bindViews() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(orderId == null ? "Новый заказ" : "Изменение заказа");

        orderNumber = findViewById(R.id.orderNumber);
        orderDate = findViewById(R.id.orderDate);
        totalPrice = findViewById(R.id.totalPrice);
        comment = findViewById(R.id.comment);
        tags = findViewById(R.id.tags);
        customer = findViewById(R.id.customer);
        status = findViewById(R.id.status);
        deliveryType = findViewById(R.id.deliveryType);
        paid = findViewById(R.id.paid);
        save = findViewById(R.id.save);
        progress = findViewById(R.id.progress);
    }

    private void configureControls() {
        totalPrice.setHint("Сумма заказа, ₽");
        orderDate.setHint("Дата заказа YYYY-MM-DD");

        ApiModels.OrderStatus[] statuses = ApiModels.OrderStatus.values();
        String[] statusLabels = Arrays.stream(statuses).map(UiText::orderStatus).toArray(String[]::new);
        status.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, statusLabels));

        ApiModels.DeliveryType[] deliveries = ApiModels.DeliveryType.values();
        String[] deliveryLabels = Arrays.stream(deliveries).map(UiText::delivery).toArray(String[]::new);
        deliveryType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, deliveryLabels));

        save.setOnClickListener(v -> save());
    }

    private void loadCustomers() {
        setLoading(true);
        enqueue(
                api().secureApi().customers(false),
                result -> {
                    customers.clear();
                    if (result != null) customers.addAll(result);
                    List<String> labels = new ArrayList<>();
                    labels.add("Выберите покупателя");
                    for (ApiModels.Customer item : customers) labels.add(UiText.customer(item));
                    customer.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));

                    if (orderId == null) {
                        setLoading(false);
                    } else {
                        loadOrder();
                    }
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить покупателей", failure);
                }
        );
    }

    private void loadOrder() {
        enqueue(
                api().secureApi().order(orderId),
                result -> {
                    setLoading(false);
                    if (result == null) {
                        errorDialog("Заказ", "Карточка не найдена");
                        return;
                    }
                    order = result;
                    populate(result);
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить карточку", failure);
                }
        );
    }

    private void populate(ApiModels.Order value) {
        orderNumber.setText(value.orderNumber);
        orderDate.setText(value.orderDate);
        totalPrice.setText(value.totalPrice == null ? "" : value.totalPrice.toPlainString());
        comment.setText(value.comment);
        paid.setChecked(value.paid);
        tags.setText(value.tags == null ? "" : TextUtils.join(", ", value.tags));

        int statusPosition = Arrays.asList(ApiModels.OrderStatus.values()).indexOf(value.status);
        if (statusPosition >= 0) status.setSelection(statusPosition);

        int deliveryPosition = Arrays.asList(ApiModels.DeliveryType.values()).indexOf(value.deliveryType);
        if (deliveryPosition >= 0) deliveryType.setSelection(deliveryPosition);

        if (value.customerId != null) {
            for (int i = 0; i < customers.size(); i++) {
                if (value.customerId.equals(customers.get(i).id)) {
                    customer.setSelection(i + 1);
                    break;
                }
            }
        }
    }

    private void save() {
        ApiModels.OrderRequest request = buildRequest();
        if (request == null) return;

        setLoading(true);
        if (orderId == null) {
            enqueue(
                    api().secureApi().createOrder(request),
                    saved -> {
                        setLoading(false);
                        message("Заказ создан");
                        finish();
                    },
                    failure -> {
                        setLoading(false);
                        errorDialog("Не удалось сохранить заказ", failure);
                    }
            );
        } else {
            enqueue(
                    api().secureApi().updateOrder(orderId, request),
                    saved -> {
                        setLoading(false);
                        message("Заказ обновлён");
                        finish();
                    },
                    failure -> {
                        setLoading(false);
                        errorDialog("Не удалось сохранить заказ", failure);
                    }
            );
        }
    }

    @Nullable
    private ApiModels.OrderRequest buildRequest() {
        String number = value(orderNumber).trim();
        String date = value(orderDate).trim();
        String priceText = value(totalPrice).trim().replace(',', '.');

        if (number.trim().isEmpty()) {
            orderNumber.setError("Введите номер заказа");
            orderNumber.requestFocus();
            return null;
        }
        if (customer.getSelectedItemPosition() <= 0) {
            errorDialog("Покупатель", "Выберите покупателя из справочника");
            return null;
        }
        if (!date.trim().isEmpty()) {
            try {
                LocalDate.parse(date);
            } catch (DateTimeParseException ex) {
                orderDate.setError("Формат даты: YYYY-MM-DD");
                orderDate.requestFocus();
                return null;
            }
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceText);
        } catch (NumberFormatException ex) {
            totalPrice.setError("Введите сумму, например 1250.00");
            totalPrice.requestFocus();
            return null;
        }
        if (price.compareTo(new BigDecimal("0.01")) < 0
                || price.compareTo(new BigDecimal("1000000.00")) > 0) {
            totalPrice.setError("Допустимая сумма от 0.01 до 1000000.00");
            totalPrice.requestFocus();
            return null;
        }

        ApiModels.OrderRequest request = new ApiModels.OrderRequest();
        request.orderNumber = number;
        request.customerId = customers.get(customer.getSelectedItemPosition() - 1).id;
        request.orderDate = nullable(date);
        request.status = ApiModels.OrderStatus.values()[status.getSelectedItemPosition()];
        request.totalPrice = price;
        request.deliveryType = ApiModels.DeliveryType.values()[deliveryType.getSelectedItemPosition()];
        request.comment = nullable(value(comment));
        request.paid = paid.isChecked();
        request.tags = parseTags(value(tags));
        request.version = order == null ? null : order.version;
        return request;
    }

    private static LinkedHashSet<String> parseTags(String raw) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.trim().isEmpty()) result.add(value);
        }
        return result;
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        save.setEnabled(!loading);
    }

    private static String nullable(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.trim().isEmpty() ? null : trimmed;
    }

    private static String value(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }
}
