import airline_system.AirlineSystem;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.TicketRepository;
import service.impl.EmailNotification;
import ui.MainController;

import net.datafaker.Faker;

import model.FlightTicket;
import model.FamilyFlightTicket;
import model.SingleFlightTicket;
import model.Option;

public class AirlineSystemApp extends Application {

    private static final String JDBC_URL = "jdbc:h2:./data/airlineSystem_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    private AirlineSystem airlineSystem;

    @Override
    public void init() {
        TicketRepository repository = new TicketRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();
        this.airlineSystem = new AirlineSystem(new EmailNotification(), repository);

        if (repository.findAll().isEmpty()) {
            Faker f = new Faker();
            for (int i = 0; i < 15; i++) {
                String email = f.internet().emailAddress();
                String phone = f.phoneNumber().phoneNumber();
                String owner = f.name().fullName();
                String plan  = f.options().option("ECONOMY", "COMFORT", "BUSINESS");
                double price = f.number().randomDouble(2, 300, 1500);

                FlightTicket ticket;
                if (f.bool().bool()) {
                    ticket = new FamilyFlightTicket(owner, price, plan,
                            f.number().numberBetween(2, 5));
                } else {
                    ticket = new SingleFlightTicket(owner, price, plan);
                }

                if (f.bool().bool()) {
                    ticket.addOption(new Option("Лимонад", 200.0));
                }
                if (f.bool().bool()) {
                    ticket.addOption(new Option("Сок", 100.0));
                }
                if (f.bool().bool()) {
                    ticket.addOption(new Option("Диетический ужин", 300.0));
                }

                repository.save(email, phone, ticket);
            }
        }
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
        Parent root = loader.load();

        MainController controller = loader.getController();
        controller.setAirlineSystem(airlineSystem);
        primaryStage.setTitle("AirlineSystem — Система аэропорта");
        primaryStage.setScene(new Scene(root));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
