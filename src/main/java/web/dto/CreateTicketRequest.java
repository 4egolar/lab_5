package web.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import model.Option;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class CreateTicketRequest {
    private String email;
    private String phone;
    private String ownerName;
    private String type; // "SINGLE" или "FAMILY"
    private String planName;
    private double basePrice;
    private int membersCount = 1;
    private List<Option> options = new ArrayList<>();
}

