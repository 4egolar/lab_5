package ui;

import airline_system.AirlineSystem;
import exception.DataAccessException;
import exception.DuplicateTicketException;
import exception.InvalidTicketException;
import exception.TicketNotFoundException;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;

import javafx.scene.control.*;
import model.FamilyFlightTicket;
import model.Option;
import model.FlightTicket;
import model.SingleFlightTicket;

import java.util.List;
import java.util.stream.Collectors;

public class MainController {

    @FXML private TableView<FlightTicket> ticketsTable;
    @FXML private TableColumn<FlightTicket, String> emailCol;
    @FXML private TableColumn<FlightTicket, String> phoneCol;
    @FXML private TableColumn<FlightTicket, String> ownerCol;
    @FXML private TableColumn<FlightTicket, String> typeCol;
    @FXML private TableColumn<FlightTicket, String> planCol;
    @FXML private TableColumn<FlightTicket, Double> priceCol;
    @FXML private TableColumn<FlightTicket, String> optionsCol;
    @FXML private TableColumn<FlightTicket, String> statusCol;
    @FXML private TableColumn<FlightTicket, String> indexCol;

    @FXML private TextField payEmailField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextField ownerField;
    @FXML private ComboBox<String> typeCombo;
    @FXML private ComboBox<String> planCombo;
    @FXML private TextField priceField;
    @FXML private TextField membersField;

    @FXML private CheckBox cbLemonad;
    @FXML private CheckBox cbJuice;
    @FXML private CheckBox cbDiet;

    @FXML private Label totalPassengersLabel;
    @FXML private Label totalRevenueLabel;

    private AirlineSystem airlineSystem;
    private final ObservableList<FlightTicket> tableData = FXCollections.observableArrayList();

    public void setAirlineSystem(AirlineSystem airlineSystem) {
        this.airlineSystem = airlineSystem;
        refreshData();
    }
    @FXML
    public void initialize() {
        // 1. Настройка выпадающих списков
        typeCombo.setItems(FXCollections.observableArrayList("SINGLE", "FAMILY"));
        typeCombo.setValue("SINGLE");
        planCombo.setItems(FXCollections.observableArrayList("ECONOMY", "COMFORT", "BUSINESS"));
        planCombo.setValue("ECONOMY");

        // Активация поля лицензий только для FAMILY
        typeCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isFamily = "FAMILY".equals(newVal);
            membersField.setDisable(!isFamily);
            if (!isFamily) membersField.setText("1");
        });

        // При клике по строке таблицы подставляем Email в поле оплаты
        ticketsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null && newSel.getEmail() != null) {
                payEmailField.setText(newSel.getEmail());
            }
        });

        // 2. Настройка колонок TableView
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        ownerCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOwnerName()));
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue() instanceof FamilyFlightTicket ? "Семейный" : "Одиночный"));
        statusCol.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().isPaid() ? "Оплачен" : "Не оплачен"));

        planCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPlanName()));
        priceCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().calculateFinalPrice()));
        optionsCol.setCellValueFactory(c -> {
            List<Option> opts = c.getValue().getAppliedOptions();
            String text = (opts == null || opts.isEmpty())
                    ? "—"
                    : opts.stream().map(Option::getName).collect(Collectors.joining(", "));
            return new SimpleStringProperty(text);
        });

        ticketsTable.setItems(tableData);

        indexCol.setSortable(false);
        indexCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                } else {
                    setText(String.valueOf(getIndex() + 1));
                }
            }
        });

        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    if ("Оплачен".equals(status)) {
                        setStyle("-fx-text-fill: #2e7d32; -fx-font-weight: bold;"); // зелёный
                    } else {
                        setStyle("-fx-text-fill: #c62828;"); // красный
                    }
                }
            }
        });
    }

    @FXML
    private void handleRegister() {
        try {
            String email = emailField.getText().trim();
            if (email.isEmpty()) {
                throw new InvalidTicketException("Email пассажира не может быть пустым!");
            }
            String phone = phoneField.getText().trim();
            String owner = ownerField.getText().trim();
            String type = typeCombo.getValue();
            String plan = planCombo.getValue();
            double basePrice = Double.parseDouble(priceField.getText().trim());

            FlightTicket ticket;
            if ("FAMILY".equals(type)) {
                int members = Integer.parseInt(membersField.getText().trim());
                ticket = new FamilyFlightTicket(owner, basePrice, plan, members);
            } else {
                ticket = new SingleFlightTicket(owner, basePrice, plan);
            }

            if (cbLemonad.isSelected()) ticket.addOption(new Option("Лимонад", 150.0));
            if (cbJuice.isSelected()) ticket.addOption(new Option("Сок", 100.0));
            if (cbDiet.isSelected()) ticket.addOption(new Option("Диетический ужин", 300.0));

            try {
                airlineSystem.registerTicket(email, phone, ticket);
            } catch (DuplicateTicketException e) {
                System.out.println("[Проверяемое исключение]: " + e);
            }

            clearForm();
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Успех", "Билет для " + email + " успешно зарегистрирован!");

        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Ошибка ввода", "Проверьте корректность чисел (цена и количество лицензий).");
        } catch (InvalidTicketException | DataAccessException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка регистрации", e.getMessage());
        }
    }

    @FXML
    private void handlePay() {
        try {
            String email = payEmailField.getText().trim();
            if (email.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Внимание", "Выберите пассажира в таблице или введите Email.");
                return;
            }
            try {
                airlineSystem.processPaymentByEmail(email);
            } catch (TicketNotFoundException e) {
                System.out.println("[Исключение]: " + e);
            }

            refreshData();

            showAlert(Alert.AlertType.INFORMATION, "Оплата проведена",
                    "Оплата для " + email + " успешно выполнена. Уведомление отправлено!");
        } catch (InvalidTicketException | DataAccessException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка оплаты", e.getMessage());
        }
    }

    private void refreshData() {
        if (airlineSystem == null) return;
        tableData.setAll(airlineSystem.getAllTickets());
        totalPassengersLabel.setText("Активных пассажиров: " + airlineSystem.getTotalTicketsCount());
        totalRevenueLabel.setText(String.format("Прогнозируемая выручка: %.2f руб.", airlineSystem.calculateTotalRevenue()));
    }

    private void clearForm() {
        emailField.clear();
        phoneField.clear();
        ownerField.clear();
        priceField.clear();
        membersField.setText("1");
        cbLemonad.setSelected(false);
        cbJuice.setSelected(false);
        cbDiet.setSelected(false);
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}




