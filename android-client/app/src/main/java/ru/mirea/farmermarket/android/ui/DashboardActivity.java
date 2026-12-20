package ru.mirea.farmermarket.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

import ru.mirea.farmermarket.android.R;
import ru.mirea.farmermarket.android.model.ApiModels;
import ru.mirea.farmermarket.android.util.UiText;

/** Аналитическая сводка по заказам фермерского рынка. */
public final class DashboardActivity extends SecureActivity {
    private ProgressBar progress;
    private TextView content;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_dashboard);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        enqueue(
                api().secureApi().analytics(),
                data -> {
                    progress.setVisibility(View.GONE);
                    if (data == null) {
                        content.setText("Нет данных");
                        return;
                    }
                    content.setText(render(data));
                },
                failure -> {
                    progress.setVisibility(View.GONE);
                    errorDialog("Не удалось загрузить аналитику", failure);
                }
        );
    }

    private String render(ApiModels.Analytics data) {
        StringBuilder result = new StringBuilder();
        result.append("Всего заказов: ").append(data.total).append('\n');
        result.append("Активных: ").append(data.active).append('\n');
        result.append("В архиве: ").append(data.archived).append('\n');
        result.append("Оплаченных: ").append(data.paid).append('\n');
        result.append("Средняя сумма: ").append(UiText.money(data.averageTotal)).append("\n\n");

        appendCounts(result, "По покупателям", data.byCustomer, false, false);
        appendCounts(result, "По статусам", data.byStatus, true, false);
        appendCounts(result, "По приоритету", data.byPriority, false, true);
        return result.toString();
    }

    private void appendCounts(StringBuilder out,
                              String title,
                              List<ApiModels.NamedCount> values,
                              boolean status,
                              boolean priority) {
        out.append(title).append(":\n");
        if (values == null || values.isEmpty()) {
            out.append("— нет данных\n\n");
            return;
        }
        for (ApiModels.NamedCount item : values) {
            String label = item.name;
            try {
                if (status) label = UiText.orderStatus(ApiModels.OrderStatus.valueOf(item.name));
                if (priority) label = UiText.priority(ApiModels.PriorityLevel.valueOf(item.name));
            } catch (RuntimeException ignored) {
                // Неизвестное enum-значение отображается как исходный код без падения экрана.
            }
            out.append("• ").append(label).append(": ").append(item.count).append('\n');
        }
        out.append('\n');
    }
}
