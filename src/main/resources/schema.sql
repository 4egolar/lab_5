CREATE TABLE IF NOT EXISTS tickets (
    email VARCHAR(255) PRIMARY KEY,
    owner_name VARCHAR(255) NOT NULL,
    ticket_type VARCHAR(50) NOT NULL,
    plan_name VARCHAR(50) NOT NULL,
    base_price DOUBLE NOT NULL,
    family_members_count INT DEFAULT 1,
    baggage_weight DOUBLE DEFAULT 0.0,
    baggage_price DOUBLE NOT NULL,
    phone VARCHAR(20),
    is_paid BOOLEAN DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS ticket_options (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ticket_email VARCHAR(255) NOT NULL,
    option_name VARCHAR(255) NOT NULL,
    option_price DOUBLE NOT NULL,
    FOREIGN KEY (ticket_email) REFERENCES tickets(email) ON DELETE CASCADE
);