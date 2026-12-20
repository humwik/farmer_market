package ru.mirea.farmermarket.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import ru.mirea.farmermarket.android.R;
import ru.mirea.farmermarket.android.model.ApiModels;
import ru.mirea.farmermarket.android.ui.adapter.SimpleListAdapter;
import ru.mirea.farmermarket.android.util.PhoneFormatter;
import ru.mirea.farmermarket.android.util.PhoneMask;

/** Справочник покупателей. Изменение доступно только ADMIN. */
public final class CustomersActivity extends SecureActivity {
    private final List<ApiModels.Customer> customers = new ArrayList<>();
    private SimpleListAdapter<ApiModels.Customer> adapter;
    private EditText search;
    private View progress;
    private MaterialButton add;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_simple_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Покупатели");
        toolbar.setNavigationOnClickListener(v -> finish());

        search = findViewById(R.id.search);
        progress = findViewById(R.id.progress);
        add = findViewById(R.id.add);
        findViewById(R.id.searchButton).setOnClickListener(v -> renderFilter());
        search.setHint("Имя, телефон или email покупателя");

        adapter = new SimpleListAdapter<>(customer -> {
            if (currentUser().isAdmin()) editCustomer(customer);
        });
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        add.setVisibility(currentUser().isAdmin() ? View.VISIBLE : View.GONE);
        add.setText("Добавить покупателя");
        add.setOnClickListener(v -> editCustomer(null));
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null && api().session().hasAccessToken()) load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        enqueue(
                api().secureApi().customers(false),
                result -> {
                    progress.setVisibility(View.GONE);
                    customers.clear();
                    if (result != null) customers.addAll(result);
                    renderFilter();
                },
                failure -> {
                    progress.setVisibility(View.GONE);
                    errorDialog("Не удалось загрузить покупателей", failure);
                }
        );
    }

    private void renderFilter() {
        String q = text(search).trim().toLowerCase(Locale.ROOT);
        List<SimpleListAdapter.Item<ApiModels.Customer>> rows = customers.stream()
                .filter(customer -> q.trim().isEmpty()
                        || safe(customer.name).toLowerCase(Locale.ROOT).contains(q)
                        || safe(customer.phone).toLowerCase(Locale.ROOT).contains(q)
                        || safe(customer.email).toLowerCase(Locale.ROOT).contains(q))
                .map(customer -> new SimpleListAdapter.Item<>(
                        customer.name,
                        (customer.phone == null ? "телефон не указан" : customer.phone)
                                + " · " + (customer.email == null ? "email не указан" : customer.email)
                                + " · " + (customer.active ? "активен" : "отключён"),
                        customer
                ))
                .collect(Collectors.toList());
        adapter.submit(rows);
    }

    private void editCustomer(@Nullable ApiModels.Customer existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_customer, null, false);
        EditText name = view.findViewById(R.id.customerName);
        EditText phone = view.findViewById(R.id.customerPhone);
        EditText email = view.findViewById(R.id.customerEmail);
        CheckBox active = view.findViewById(R.id.customerActive);
        TextView error = view.findViewById(R.id.customerError);

        PhoneMask.attach(phone);

        if (existing != null) {
            name.setText(existing.name);
            phone.setText(existing.phone == null || existing.phone.trim().isEmpty()
                    ? "" : PhoneFormatter.format(existing.phone));
            email.setText(existing.email);
            active.setChecked(existing.active);
        } else {
            active.setChecked(true);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый покупатель" : "Изменение покупателя")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null);

        if (existing != null) {
            builder.setNeutralButton(existing.active ? "Отключить" : "Включить", null);
        }

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {
                        String nameValue = text(name).trim();
                        String phoneValue = text(phone).trim();
                        String emailValue = text(email).trim();

                        if (nameValue.trim().isEmpty()) {
                            showError(error, "Введите имя покупателя");
                            return;
                        }
                        if (!PhoneFormatter.isComplete(phoneValue)) {
                            showError(error, "Телефон в формате +7-999-999-99-99");
                            return;
                        }
                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
                            showError(error, "Введите корректный email");
                            return;
                        }

                        ApiModels.CustomerRequest request = new ApiModels.CustomerRequest();
                        request.name = nameValue;
                        request.phone = phoneValue;
                        request.email = emailValue;
                        request.active = active.isChecked();
                        request.version = existing == null ? null : existing.version;

                        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                        if (existing == null) {
                            enqueue(api().secureApi().createCustomer(request), saved -> {
                                dialog.dismiss();
                                load();
                            }, failure -> {
                                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                showError(error, failure);
                            });
                        } else {
                            enqueue(api().secureApi().updateCustomer(existing.id, request), saved -> {
                                dialog.dismiss();
                                load();
                            }, failure -> {
                                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                showError(error, failure);
                            });
                        }
                    });

            if (existing != null) {
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL)
                        .setOnClickListener(v -> enqueue(
                                api().secureApi().setCustomerActive(
                                        existing.id, !existing.active, existing.version),
                                saved -> {
                                    dialog.dismiss();
                                    message(saved.active ? "Покупатель включён" : "Покупатель отключён");
                                    load();
                                },
                                failure -> showError(error, failure)
                        ));
            }
        });
        dialog.show();
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }

    private static String text(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
