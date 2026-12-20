package ru.mirea.farmermarket.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.mirea.farmermarket.android.R;
import ru.mirea.farmermarket.android.model.ApiModels;
import ru.mirea.farmermarket.android.ui.adapter.NoteAdapter;
import ru.mirea.farmermarket.android.util.UiText;

/** Карточка заказа, архивирование и CRUD заметок менеджера. */
public final class OrderDetailActivity extends SecureActivity {
    public static final String EXTRA_ORDER_ID = "order_id";

    private String orderId;
    private ApiModels.Order order;
    private TextView details;
    private View edit;
    private TextView archive;
    private View permanentDelete;
    private View addNote;
    private View notesSection;
    private NoteAdapter noteAdapter;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_order_detail);

        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        if (orderId == null || orderId.trim().isEmpty()) {
            message("Не указан идентификатор заказа");
            finish();
            return;
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        details = findViewById(R.id.details);
        edit = findViewById(R.id.edit);
        archive = findViewById(R.id.archive);
        permanentDelete = findViewById(R.id.permanentDelete);
        addNote = findViewById(R.id.addNote);
        notesSection = findViewById(R.id.notesSection);

        noteAdapter = new NoteAdapter(this::editNote);
        RecyclerView notes = findViewById(R.id.notes);
        notes.setLayoutManager(new LinearLayoutManager(this));
        notes.setAdapter(noteAdapter);

        edit.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        archive.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        addNote.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        notesSection.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        permanentDelete.setVisibility(View.GONE);

        edit.setOnClickListener(v -> {
            Intent intent = new Intent(this, OrderEditActivity.class);
            intent.putExtra(OrderEditActivity.EXTRA_ORDER_ID, orderId);
            startActivity(intent);
        });
        archive.setOnClickListener(v -> toggleArchive());
        permanentDelete.setOnClickListener(v -> permanentDelete());
        addNote.setOnClickListener(v -> editNote(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (api().session().hasAccessToken()) loadOrder();
    }

    private void loadOrder() {
        enqueue(
                api().secureApi().order(orderId),
                result -> {
                    order = result;
                    if (order == null) {
                        errorDialog("Заказ", "Карточка не найдена");
                        return;
                    }
                    renderOrder();
                    if (currentUser().canEdit()) loadNotes();
                },
                failure -> errorDialog("Не удалось загрузить карточку", failure)
        );
    }

    private void renderOrder() {
        StringBuilder text = new StringBuilder();
        text.append("№ ").append(order.orderNumber == null ? "—" : order.orderNumber).append("\n\n");
        append(text, "Покупатель", order.customerName == null ? "Без покупателя" : order.customerName);
        append(text, "Email покупателя", order.customerEmail);
        append(text, "Статус", UiText.orderStatus(order.status));
        append(text, "Сумма", UiText.money(order.totalPrice));
        append(text, "Способ получения", UiText.delivery(order.deliveryType));
        append(text, "Оплачен", UiText.yesNo(order.paid));
        append(text, "Приоритет", UiText.priority(order.priority));
        append(text, "Дата заказа", order.orderDate);
        append(text, "Комментарий", order.comment);
        append(text, "Теги", order.tags == null || order.tags.isEmpty() ? "—" : String.join(", ", order.tags));
        append(text, "Архив", UiText.yesNo(order.archived));
        append(text, "Обновлено", order.updatedAt);
        details.setText(text.toString());

        archive.setText(order.archived ? "Восстановить" : "В архив");
        permanentDelete.setVisibility(currentUser().isAdmin() && order.archived ? View.VISIBLE : View.GONE);
    }

    private void toggleArchive() {
        if (order == null) return;
        String title = order.archived ? "Восстановить заказ?" : "Переместить заказ в архив?";
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage("Операция будет записана в журнал аудита.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton(order.archived ? "Восстановить" : "В архив", (d, w) -> {
                    if (order.archived) {
                        enqueue(api().secureApi().restoreOrder(orderId), value -> {
                            order = value;
                            renderOrder();
                            message("Заказ восстановлен");
                        }, failure -> errorDialog("Операция не выполнена", failure));
                    } else {
                        enqueue(api().secureApi().archiveOrder(orderId), value -> {
                            order = value;
                            renderOrder();
                            message("Заказ перемещён в архив");
                        }, failure -> errorDialog("Операция не выполнена", failure));
                    }
                })
                .show();
    }

    private void permanentDelete() {
        if (!currentUser().isAdmin() || order == null || !order.archived) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить навсегда?")
                .setMessage("Это необратимая административная операция. Используйте её только для ошибочно созданных данных.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> enqueue(
                        api().secureApi().permanentDeleteOrder(orderId),
                        unused -> {
                            message("Заказ удалён");
                            finish();
                        },
                        failure -> errorDialog("Удаление не выполнено", failure)
                ))
                .show();
    }

    private void loadNotes() {
        enqueue(
                api().secureApi().notes(orderId),
                notes -> noteAdapter.submit(notes),
                failure -> errorDialog("Не удалось загрузить заметки", failure)
        );
    }

    /** Один диалог обслуживает создание, изменение и удаление заметки. */
    private void editNote(@Nullable ApiModels.Note note) {
        View view = getLayoutInflater().inflate(R.layout.dialog_note, null, false);
        EditText body = view.findViewById(R.id.noteBody);
        CheckBox pinned = view.findViewById(R.id.notePinned);
        TextView error = view.findViewById(R.id.noteError);

        if (note != null) {
            body.setText(note.body);
            pinned.setChecked(note.pinned);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(note == null ? "Новая заметка" : "Изменение заметки")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null);

        if (note != null) {
            builder.setNeutralButton("Удалить", null);
        }

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = body.getText() == null ? "" : body.getText().toString().trim();
                if (text.trim().isEmpty()) {
                    error.setText("Введите текст заметки");
                    error.setVisibility(View.VISIBLE);
                    return;
                }

                ApiModels.NoteRequest request = new ApiModels.NoteRequest(
                        text,
                        pinned.isChecked(),
                        note == null ? null : note.version
                );

                if (note == null) {
                    enqueue(api().secureApi().createNote(orderId, request), saved -> {
                        dialog.dismiss();
                        loadNotes();
                    }, failure -> showError(error, failure));
                } else {
                    enqueue(api().secureApi().updateNote(orderId, note.id, request), saved -> {
                        dialog.dismiss();
                        loadNotes();
                    }, failure -> showError(error, failure));
                }
            });

            if (note != null) {
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Удалить заметку?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (d, w) -> enqueue(
                                        api().secureApi().deleteNote(orderId, note.id),
                                        unused -> {
                                            dialog.dismiss();
                                            loadNotes();
                                        },
                                        failure -> showError(error, failure)
                                ))
                                .show());
            }
        });
        dialog.show();
    }

    private static void append(StringBuilder out, String label, @Nullable String value) {
        out.append(label).append(": ").append(value == null || value.trim().isEmpty() ? "—" : value).append('\n');
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }
}
