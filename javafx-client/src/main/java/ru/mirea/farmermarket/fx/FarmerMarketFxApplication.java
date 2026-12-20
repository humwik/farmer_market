package ru.mirea.farmermarket.fx;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import ru.mirea.farmermarket.util.DatabaseManager;

/**
 * Главный класс КР2 — точка входа JavaFX-приложения.
 *
 * <p>Порядок работы:</p>
 * <ol>
 *   <li>проверить подключение к PostgreSQL (база данных из КР1);</li>
 *   <li>при необходимости создать схему и тестовые данные;</li>
 *   <li>загрузить интерфейс из FXML-файла и показать окно (Stage + Scene).</li>
 * </ol>
 *
 * <p>Приложение НЕ запускает Spring Boot и НЕ создаёт базу само по себе —
 * оно подключается к уже работающему PostgreSQL через JDBC.</p>
 */
public class FarmerMarketFxApplication extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        // 1. Проверка базы данных до построения интерфейса
        if (!DatabaseManager.isAvailable()) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("База данных недоступна");
            alert.setHeaderText("Не удалось подключиться к PostgreSQL");
            alert.setContentText("Проверьте, что сервер PostgreSQL запущен и существует база "
                    + "farmer_market (созданная в КР1).\nПараметры подключения — в файле "
                    + "db.properties (src/main/resources).");
            alert.showAndWait();
            Platform.exit();
            return;
        }

        // 2. Схема и тестовые данные — как в КР1 (idempotent: если таблицы есть, ничего не делает)
        try {
            DatabaseManager.ensureSchema();
        } catch (Exception e) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Схема базы данных");
            alert.setHeaderText("Не удалось подготовить схему/тестовые данные");
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }

        // 3. Интерфейс ключевого окна — в FXML (не программно)
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main-window.fxml"));
        Parent root = loader.load();

        Scene scene = new Scene(root, 1150, 720);
        var css = getClass().getResource("/css/app.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }

        stage.setTitle("Фермерский рынок — управление заказами (КР2)");
        stage.setScene(scene);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
