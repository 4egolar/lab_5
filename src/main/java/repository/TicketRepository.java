package repository;

import exception.DataAccessException;
import lombok.RequiredArgsConstructor;
import model.FamilyFlightTicket;
import model.Option;
import model.Baggage;
import model.FlightTicket;
import model.SingleFlightTicket;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

//@RequiredArgsConstructor
public class TicketRepository {
    private final String jdbcUrl;
    private final String user;
    private final String password;

    public TicketRepository(String jdbcUrl, String user, String password) {
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
        initDatabase();   // ← таблица гарантированно есть до первого SELECT
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, user, password);
    }

    /**
     * Читает schema.sql из resources и создает таблицы при старте.
     */
    public void initDatabase() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new DataAccessException("Файл schema.sql не найден в папке resources");
            }
            String sqlScript = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));

            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                for (String query : sqlScript.split(";")) {
                    if (!query.isBlank()) {
                        stmt.execute(query.trim());
                    }
                }
            }
        } catch (Exception e) {
            throw new DataAccessException("Ошибка при инициализации базы данных", e);
        }
    }

    /**
     * Сохраняет подписку и все её опции в БД (с перезаписью при повторном email).
     */
    public void save(String email, String phone, FlightTicket ticket) {
        String mergeTickSql = """
                MERGE INTO tickets (email, owner_name, ticket_type, plan_name, base_price, family_members_count, baggage_weight, baggage_price, phone, is_paid)
                KEY (email)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String deleteOptionsSql = "DELETE FROM ticket_options WHERE ticket_email = ?";
        String insertOptionSql = "INSERT INTO ticket_options (ticket_email, option_name, option_price) VALUES (?, ?, ?)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false); // Начинаем транзакцию
            try (PreparedStatement tickStmt = conn.prepareStatement(mergeTickSql);
                 PreparedStatement delOptStmt = conn.prepareStatement(deleteOptionsSql);
                 PreparedStatement insOptStmt = conn.prepareStatement(insertOptionSql)) {

                boolean isFamily = ticket instanceof FamilyFlightTicket;
                int members = isFamily ? ((FamilyFlightTicket) ticket).getActivePassengersCounts() : 1;

                tickStmt.setString(1, email);
                tickStmt.setString(2, ticket.getOwnerName());
                tickStmt.setString(3, isFamily ? "FAMILY" : "SINGLE");
                tickStmt.setString(4, ticket.getPlanName());
                tickStmt.setDouble(5, ticket.getBaseTicketPrice());
                tickStmt.setInt(6, members);
                tickStmt.setString(9, phone);
                tickStmt.setBoolean(10, ticket.isPaid());

                if (ticket.getAppliedBaggage() != null) {
                    tickStmt.setDouble(7, ticket.getAppliedBaggage().getWeight());
                    tickStmt.setDouble(8, ticket.getAppliedBaggage().getRegisterBasePrice());
                } else {
                    tickStmt.setDouble(7, 0.0);
                    tickStmt.setDouble(8, 0.0);
                }
                tickStmt.executeUpdate();

                // Очищаем старые опции и записываем актуальный список
                delOptStmt.setString(1, email);
                delOptStmt.executeUpdate();

                for (Option option : ticket.getAppliedOptions()) {
                    insOptStmt.setString(1, email);
                    insOptStmt.setString(2, option.getName());
                    insOptStmt.setDouble(3, option.getPrice());
                    insOptStmt.addBatch();
                }
                insOptStmt.executeBatch();

                conn.commit(); // Фиксируем транзакцию
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при сохранении билета для " + email, e);
        }
    }

    /**
     * Ищет подписку по email и подгружает её опции из второй таблицы.
     */
    public FlightTicket findByEmail(String email) {
        String selectTickSql = "SELECT * FROM tickets WHERE email = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectTickSql)) {

            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRowToFlightTicket(conn, rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске билета по email: " + email, e);
        }
    }

    /**
     * Возвращает все подписки из базы данных для аналитики Stream API.
     */
    public List<FlightTicket> findAll() {
        String selectAllSql = "SELECT * FROM tickets";
        List<FlightTicket> result = new ArrayList<>();

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectAllSql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                result.add(mapRowToFlightTicket(conn, rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении списка всех билетов", e);
        }
    }

    private FlightTicket mapRowToFlightTicket(Connection conn, ResultSet rs) throws SQLException {
        String email = rs.getString("email");
        String ownerName = rs.getString("owner_name");
        String tickType = rs.getString("ticket_type");
        String planName = rs.getString("plan_name");
        double basePrice = rs.getDouble("base_price");
        int membersCount = rs.getInt("family_members_count");
        double weight = rs.getDouble("baggage_weight");
        double regiserBaggagePrice = rs.getDouble("baggage_price");
        String phone = rs.getString("phone");
        boolean paid = rs.getBoolean("is_paid");

        FlightTicket ticket;
        if ("FAMILY".equalsIgnoreCase(tickType)) {
            ticket = new FamilyFlightTicket(ownerName, basePrice, planName, membersCount);
        } else {
            ticket = new SingleFlightTicket(ownerName, basePrice, planName);
        }

        if (regiserBaggagePrice != 0) {
            ticket.setAppliedBaggage(new Baggage(weight, regiserBaggagePrice));
        }

        ticket.setEmail(email);
        ticket.setPhone(phone);
        ticket.setPaid(paid);

        // Подгружаем связанные опции из таблицы subscription_options
        String selectOptionsSql = "SELECT option_name, option_price FROM ticket_options WHERE ticket_email = ?";
        try (PreparedStatement optStmt = conn.prepareStatement(selectOptionsSql)) {
            optStmt.setString(1, email);
            try (ResultSet optRs = optStmt.executeQuery()) {
                while (optRs.next()) {
                    ticket.addOption(new Option(
                            optRs.getString("option_name"),
                            optRs.getDouble("option_price")
                    ));
                }
            }
        }

        return ticket;
    }
}