/*
import exception.DuplicateTicketException;
import exception.InvalidTicketException;
import exception.TicketNotFoundException;
import model.FamilyFlightTicket;
import model.Option;
import model.Baggage;
import model.FlightTicket;
import model.SingleFlightTicket;
import airline_system.AirlineSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import service.impl.EmailNotification;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

import repository.TicketRepository;// new
import java.util.UUID; //new

class SystemTest {

    private AirlineSystem airlineSystem;

    // Этот метод выполняется автоматически ПЕРЕД каждым тестом, создавая чистую базу
    @BeforeEach
    void setUp() {  // update setup
        // Создаем изолированную базу H2 в памяти для каждого теста
        String testDbUrl = "jdbc:h2:mem:testdb_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        TicketRepository repository = new TicketRepository(testDbUrl, "sa", "");
        repository.initDatabase(); // Создает таблицы из schema.sql

        airlineSystem = new AirlineSystem(new EmailNotification(), repository);
    }

    @Test
    @DisplayName("1. Расчет цены: тариф ECONOMY + 2 опции + регистрация багажа")
    void shouldCalculatePriceWithOptionsAndBaggage() {
        // Arrange (Подготовка данных)
        // База: 1500 руб., тариф ECONOMY (коэф. 1.0) -> 1500 руб.
        SingleFlightTicket ticket = SingleFlightTicket.builder()
                .ownerName("Иван Иванов")
                .baseTicketPrice(1500.0)
                .planName("STANDARD")
                .build();

        // Добавляем 2 опции: 100 + 80 = 180 руб. (Итого: 1500 + 180 = 1680 руб.)
        ticket.addOption(Option.builder().name("Лимонад").price(100.0).build());
        ticket.addOption(Option.builder().name("Сок").price(80.0).build());

        // Регистрируем багаж (1680 + 200 = 1880.0 руб.)
        ticket.setAppliedBaggage(Baggage.builder().weight(10).registerBasePrice(200.0).build());

        // Act (Выполнение тестируемого действия)
        double actualPrice = ticket.calculateFinalPrice();

        // Assert (Проверка результата с допустимой погрешностью 0.01 для double)
        assertEquals(1880.0, actualPrice, 0.01, "Итоговая цена должна учитывать тариф, опции и багаж");
    }

    @Test
    @DisplayName("2. Исключение: отрицательная цена при создании подписки")
    void shouldThrowExceptionWhenPriceIsNegative() {
        // Arrange
        double invalidPrice = -150.0;

        // Act & Assert (Для проверки исключений действие оборачивается внутрь assertThrows)
        assertThrows(InvalidTicketException.class, () -> {
            new SingleFlightTicket("Петр Петров", invalidPrice, "ECONOMY");
        }, "Создание билета с отрицательной ценой должно вызывать InvalidSubscriptionException");
    }

    @Test
    @DisplayName("3. Исключение: попытка оплаты несуществующего Email")
    void shouldThrowExceptionWhenEmailNotFound() {
        // Arrange
        String nonExistentEmail = "unknown_email@mail.ru";

        // Act & Assert
        assertThrows(TicketNotFoundException.class, () -> {
            airlineSystem.processPaymentByEmail(nonExistentEmail);
        }, "Оплата по отсутствующему в базе email должна выбрасывать TicketNotFoundException");
    }

    @Test
    @DisplayName("4. Stream API: фильтрация VIP-пассажиров выше заданного порога")
    void shouldFindOnlyVipClientsAboveThreshold() {
        // Arrange
        // Клиент 1: ECONOMY 1300 руб. (чек = 1300.0) -> НЕ VIP
        FlightTicket regularUser = new SingleFlightTicket("Обычный Клиент", 1300.0, "ECONOMY");
        // Клиент 2: BUSINESS 1800 руб. (1800 * 3 = 5400.0) -> VIP
        FlightTicket vipUser = new SingleFlightTicket("VIP Пассажир", 1800.0, "BUSINESS");
        // Клиент 3: Семья, 5 лицензий по 1400 руб. (чек = 7000.0) -> VIP
        FlightTicket corpUser = new FamilyFlightTicket("Сидоровы", 1400.0, "ECONOMY", 5);

        try {
            airlineSystem.registerTicket("user1@test.ru", "+7-981-918-55-10", regularUser);
            airlineSystem.registerTicket("user2@test.ru", "+7-981-928-55-10", vipUser);
            airlineSystem.registerTicket("corp@test.ru", "+7-971-918-55-10", corpUser);
        } catch (DuplicateTicketException e) {
            System.out.println("[Проверяемое исключение]: " + e.getMessage());
        }
        // Act (Ищем клиентов с чеком строго больше 1000 руб.)
        List<FlightTicket> vipPassengers = airlineSystem.findVipPassenger(2000.0);

        // Assert
        assertEquals(2, vipPassengers.size(), "В списке должно быть ровно 2 VIP-пассажира");
        assertFalse(vipPassengers.contains(regularUser), "Обычный пассажир с чеком 1300 руб. не должен попасть в VIP");
        //assertTrue(vipPassengers.contains(vipUser), "VIP-пассажир должен быть в списке");
        assertEquals(2, vipPassengers.size(), "В списке должно быть ровно 2 VIP-пассажира");
        assertTrue(vipPassengers.stream().anyMatch(s -> s.getOwnerName().equals("VIP Пассажир")), "VIP-пассажир должен быть в списке");
        assertTrue(vipPassengers.stream().anyMatch(s -> s.getOwnerName().equals("Сидоровы")), "Семья должна быть в списке");
    }

    @Test
    @DisplayName("5. Stream API: подсчет общей прогнозируемой выручки")
    void shouldCalculateTotalRevenueCorrectly() {
        // Arrange
        // Билет 1: ECONOMY 1400 руб. -> 1400.0
        FlightTicket tick1 = new SingleFlightTicket("Пассажир 1", 1400.0, "ECONOMY");
        // Билет 2: ECONOMY 1500 руб. + опция 100 руб. -> 1600.0
        FlightTicket tick2 = new SingleFlightTicket("Пассажир 2", 1500.0, "ECONOMY");
        tick2.addOption(new Option("Лимонад", 100.0));

        try {
            airlineSystem.registerTicket("a@test.ru", "+7-911-359-23-53", tick1);
            airlineSystem.registerTicket("b@test.ru", "+7-911-359-23-53", tick2);
        } catch (DuplicateTicketException e) {
            System.out.println("[Проверяемое исключение]: " + e.getMessage());
        }

        // Act
        double totalRevenue = airlineSystem.calculateTotalRevenue();

        // Assert (Ожидаем 1400.0 + 1600.0 = 3000.0)
        assertEquals(3000.0, totalRevenue, 0.01, "Общая выручка должна быть равна сумме чеков всех билетов");
    }
}*/