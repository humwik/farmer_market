package ru.mirea.farmermarket.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import ru.mirea.farmermarket.android.R;
import ru.mirea.farmermarket.android.model.ApiModels;
import ru.mirea.farmermarket.android.util.UiText;

/** RecyclerView adapter заказов с безопасным множественным выбором. */
public final class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
    private final List<ApiModels.Order> items = new ArrayList<>();
    private final Set<String> selectedIds = new HashSet<>();
    private final Consumer<ApiModels.Order> openOrder;
    private final Consumer<Set<String>> selectionChanged;
    private boolean selectionEnabled;

    public OrderAdapter(boolean selectionEnabled,
                        Consumer<ApiModels.Order> openOrder,
                        Consumer<Set<String>> selectionChanged) {
        this.selectionEnabled = selectionEnabled;
        this.openOrder = openOrder;
        this.selectionChanged = selectionChanged;
    }

    public void submit(List<ApiModels.Order> values) {
        items.clear();
        if (values != null) items.addAll(values);
        Set<String> currentIds = new HashSet<>();
        for (ApiModels.Order item : items) currentIds.add(item.id);
        selectedIds.retainAll(currentIds);
        notifyDataSetChanged();
        notifySelection();
    }

    public void setSelectionEnabled(boolean enabled) {
        selectionEnabled = enabled;
        if (!enabled) selectedIds.clear();
        notifyDataSetChanged();
        notifySelection();
    }

    public Set<String> selectedIds() {
        return Collections.unmodifiableSet(new HashSet<>(selectedIds));
    }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        notifySelection();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_order, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.Order order = items.get(position);
        holder.name.setText((order.orderNumber == null ? "Без номера" : order.orderNumber)
                + " · " + (order.customerName == null ? "Без покупателя" : order.customerName));

        String meta = UiText.orderStatus(order.status)
                + " · " + UiText.money(order.totalPrice)
                + " · " + UiText.delivery(order.deliveryType)
                + (order.paid ? " · оплачен" : " · не оплачен")
                + (order.archived ? " · архив" : "");
        holder.meta.setText(meta);
        holder.priority.setText("Приоритет: " + UiText.priority(order.priority));

        holder.selected.setVisibility(selectionEnabled ? View.VISIBLE : View.GONE);
        holder.selected.setOnCheckedChangeListener(null);
        holder.selected.setChecked(selectedIds.contains(order.id));
        holder.selected.setOnCheckedChangeListener((button, checked) -> {
            if (checked) selectedIds.add(order.id); else selectedIds.remove(order.id);
            notifySelection();
        });

        holder.itemView.setOnClickListener(v -> openOrder.accept(order));
        holder.itemView.setOnLongClickListener(v -> {
            if (!selectionEnabled) return false;
            holder.selected.setChecked(!holder.selected.isChecked());
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void notifySelection() {
        selectionChanged.accept(selectedIds());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final CheckBox selected;
        final TextView name;
        final TextView meta;
        final TextView priority;

        Holder(@NonNull View itemView) {
            super(itemView);
            selected = itemView.findViewById(R.id.selected);
            name = itemView.findViewById(R.id.name);
            meta = itemView.findViewById(R.id.meta);
            priority = itemView.findViewById(R.id.priority);
        }
    }
}
