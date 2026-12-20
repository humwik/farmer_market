package ru.mirea.farmermarket.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import ru.mirea.farmermarket.model.OrderStatus;
import ru.mirea.farmermarket.service.OrderService;
import ru.mirea.farmermarket.service.OrderStatistics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Окно статистики — не менее 5 показателей (по факту выводится 13):
 * всего заказов, всего покупателей, количество по каждому из 5 статусов,
 * сумма / среднее / минимум / максимум стоимости заказа, доля завершённых,
 * количество уникальных дат и период заказов.
 *
 * <p>Внизу — дополнительный блок «сумма заказов по каждому покупателю»
 * (SQL: LEFT JOIN + GROUP BY).</p>
 */
public class StatisticsController {

    @FXML private Label totalOrdersLabel;
    @FXML private Label totalCustomersLabel;
    @FXML private Label createdLabel;
    @FXML private Label confirmedLabel;
    @FXML private Label processingLabel;
    @FXML private Label completedLabel;
    @FXML private Label cancelledLabel;
    @FXML private Label sumLabel;
    @FXML private Label averageLabel;
    @FXML private Label minLabel;
    @FXML private Label maxLabel;
    @FXML private Label completedShareLabel;
    @FXML private Label uniqueDatesLabel;
    @FXML private Label orderPeriodLabel;

    @FXML private TableView<Map<String, Object>> byCustomerTable;
    @FXML private TableColumn<Map<String, Object>, String> byCustomerNameColumn;
    @FXML private TableColumn<Map<String, Object>, Number> byCustomerOrdersColumn;
    @FXML private TableColumn<Map<String, Object>, Number> byCustomerSumColumn;

    /** Вызывается главным контроллером сразу после загрузки FXML. */
    public void initData(OrderService orderService) {
        OrderStatistics stats = orderService.getStatistics();

        totalOrdersLabel.setText(String.valueOf(stats.getTotalOrders()));
        totalCustomersLabel.setText(String.valueOf(stats.getTotalCustomers()));

        createdLabel.setText(String.valueOf(stats.countBy(OrderStatus.CREATED)));
        confirmedLabel.setText(String.valueOf(stats.countBy(OrderStatus.CONFIRMED)));
        processingLabel.setText(String.valueOf(stats.countBy(OrderStatus.PROCESSING)));
        completedLabel.setText(String.valueOf(stats.countBy(OrderStatus.COMPLETED)));
        cancelledLabel.setText(String.valueOf(stats.countBy(OrderStatus.CANCELLED)));

        sumLabel.setText(money(stats.getTotalPrice()) + " руб.");
        averageLabel.setText(money(stats.getAveragePrice()) + " руб.");
        minLabel.setText(money(stats.getMinPrice()) + " руб.");
        maxLabel.setText(money(stats.getMaxPrice()) + " руб.");

        // Доля завершённых заказов в процентах
        long total = stats.getTotalOrders();
        long completed = stats.countBy(OrderStatus.COMPLETED);
        double share = total == 0 ? 0.0 : completed * 100.0 / total;
        completedShareLabel.setText(String.format("%.1f %%", share));

        // TreeSet: количество уникальных дат и период (первая/последняя дата)
        uniqueDatesLabel.setText(String.valueOf(stats.getUniqueDateCount()));
        if (stats.getFirstOrderDate() == null) {
            orderPeriodLabel.setText("—");
        } else {
            orderPeriodLabel.setText(stats.getFirstOrderDate()
                    + " — " + stats.getLastOrderDate());
        }

        // Дополнительный блок: агрегат по каждому покупателю
        byCustomerNameColumn.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleStringProperty(
                        String.valueOf(cd.getValue().get("name"))));
        byCustomerOrdersColumn.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleObjectProperty<>(
                        (Number) cd.getValue().get("orders")));
        byCustomerSumColumn.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleObjectProperty<>(
                        (Number) cd.getValue().get("sum")));
        byCustomerTable.setItems(FXCollections.observableArrayList(orderService.sumByCustomer()));
    }

    private String money(BigDecimal value) {
        if (value == null) {
            return "0.00";
        }
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    @FXML
    private void onClose() {
        ((javafx.stage.Stage) totalOrdersLabel.getScene().getWindow()).close();
    }
}
