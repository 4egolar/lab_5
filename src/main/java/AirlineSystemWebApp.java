import airline_system.AirlineSystem;
import exception.DataAccessException;
import exception.InvalidTicketException;
import exception.TicketNotFoundException;
import io.javalin.Javalin;
import repository.TicketRepository;
import service.impl.EmailNotification;
import web.TicketController;

import java.util.Map;

public class AirlineSystemWebApp {

    private static final String JDBC_URL = "jdbc:h2:./data/airlinesystem_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    public static void main(String[] args) {
        // 1. Инициализация слоев БД и бизнес-логики
        TicketRepository repository = new TicketRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();
        AirlineSystem airlineSystem = new AirlineSystem(new EmailNotification(), repository);

        TicketController controller = new TicketController(airlineSystem);

        // 2. Запуск веб-сервера Javalin на порту 8080
        Javalin app = Javalin.create(config -> {
            config.http.defaultContentType = "application/json; charset=utf-8";
        });

        // 3. Регистрация маршрутов (эндпоинтов)
        app.get("/api/tickets", controller::getAll);
        app.get("/api/tickets/vip", controller::getVip);
        app.post("/api/tickets", controller::create);
        app.post("/api/airlineSystem/pay", controller::pay);

        // 4. Глобальная обработка исключений (Exception Mapping)
        app.exception(InvalidTicketException.class, (e, ctx) -> {
            ctx.status(400).json(Map.of("error", e.getMessage()));
        });

        app.exception(IllegalArgumentException.class, (e, ctx) -> {
            ctx.status(400).json(Map.of("error", e.getMessage()));
        });

        app.exception(TicketNotFoundException.class, (e, ctx) -> {
            ctx.status(404).json(Map.of("error", e.getMessage()));
        });

        app.exception(DataAccessException.class, (e, ctx) -> {
            ctx.status(500).json(Map.of("error", "Ошибка базы данных: " + e.getMessage()));
        });

        app.exception(Exception.class, (e, ctx) -> {
            ctx.status(500).json(Map.of("error", "Внутренняя ошибка сервера: " + e.getMessage()));
        });

        app.start(8080);
        System.out.println("AirlineSystem REST API запущен: http://localhost:8080/api/tickets");
    }
}
