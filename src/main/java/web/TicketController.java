package web;

import airline_system.AirlineSystem;
import exception.DuplicateTicketException;
import exception.InvalidTicketException;
import exception.TicketNotFoundException;
import io.javalin.http.Context;
import model.FamilyFlightTicket;
import model.Option;
import model.FlightTicket;
import model.SingleFlightTicket;
import web.dto.CreateTicketRequest;
import web.dto.PaymentRequest;

import java.util.Map;
import java.util.function.DoubleUnaryOperator;

public class TicketController {

    private final AirlineSystem airlineSystem;

    public TicketController(AirlineSystem airlineSystem) {
        this.airlineSystem = airlineSystem;
    }

    // GET /api/tickets
    public void getAll(Context ctx) {
        ctx.status(200).json(airlineSystem.getAllTickets());
    }

    // GET /api/tickets/vip?min=2000
    public void getVip(Context ctx) {
        String minParam = ctx.queryParam("min");
        double minPrice = 2000.0;
        if (minParam != null && !minParam.isBlank()) {
            try {
                minPrice = Double.parseDouble(minParam);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Параметр 'min' должен быть числом");
            }
        }
        ctx.status(200).json(airlineSystem.findVipPassenger(minPrice));
    }

    // POST /api/tickets
    public void create(Context ctx) {
        CreateTicketRequest req = ctx.bodyAsClass(CreateTicketRequest.class);

        if (req.getEmail() == null || req.getEmail().isBlank()) {
            throw new InvalidTicketException("Поле 'email' обязательно для заполнения");
        }

        FlightTicket ticket;
        if ("FAMILY".equalsIgnoreCase(req.getType())) {
            ticket = new FamilyFlightTicket(
                    req.getOwnerName(),
                    //req.getPhone(),
                    req.getBasePrice(),
                    req.getPlanName(),
                    req.getMembersCount()
            );
        } else if ("SINGLE".equalsIgnoreCase(req.getType())) {
            ticket = new SingleFlightTicket(
                    req.getOwnerName(),
                    //req.getPhone(),
                    req.getBasePrice(),
                    req.getPlanName()
            );
        } else {
            throw new InvalidTicketException("Неизвестный тип билета: " + req.getType() + ". Ожидается SINGLE или FAMILY");
        }

        if (req.getOptions() != null) {
            for (Option option : req.getOptions()) {
                ticket.addOption(option);
            }
        }
        try {
            airlineSystem.registerTicket(req.getEmail(), req.getPhone(), ticket);
        } catch(DuplicateTicketException e) {
            System.out.println("[Система]: " + e);
        }


        ctx.status(201).json(Map.of(
                "message", "Подписка успешно зарегистрирована",
                "email", req.getEmail(),
                "totalPrice", ticket.calculateFinalPrice()
        ));
    }

    // POST /api/airlineSystem/pay
    public void pay(Context ctx) {
        PaymentRequest req = ctx.bodyAsClass(PaymentRequest.class);

        if (req.getEmail() == null || req.getEmail().isBlank()) {
            throw new IllegalArgumentException("Укажите 'email' для проведения оплаты");
        }

        // Находим билет через AirlineSystem, чтобы узнать списанную сумму
        try {
            FlightTicket ticket = airlineSystem.findTicketByEmail(req.getEmail());
            double amount = ticket.calculateFinalPrice();

            airlineSystem.processPaymentByEmail(req.getEmail());

            ctx.status(200).json(Map.of(
                    "status", "PAID",
                    "message", "Оплата для " + req.getEmail() + " успешно проведена",
                    "chargedAmount", amount
            ));

        } catch(TicketNotFoundException e) {
            System.out.println("[Система]: " + e);
            ctx.status(404).json(Map.of("error", e.getMessage()));
        }
    }

}

