package com.roshni.livemoreapi.dto.response;

import com.roshni.livemoreapi.enums.BookingStatus;
import com.roshni.livemoreapi.enums.TicketStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BookingResponse {
    private String bookingReference;
    private int totalTickets;
    private BigDecimal totalAmount;
    private BookingStatus status;
    private LocalDateTime createdAt;
    private List<TicketResponse> tickets;

    public static BookingResponse fromTickets(String bookingReference, List<TicketResponse> tickets) {
        if (tickets == null || tickets.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot build BookingResponse without tickets for reference: " + bookingReference
            );
        }

        List<TicketResponse> safeTickets = List.copyOf(tickets);
        BigDecimal totalAmount = safeTickets.stream()
                .map(TicketResponse::getPrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDateTime createdAt = safeTickets.stream()
                .map(TicketResponse::getCreatedAt)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);

        return BookingResponse.builder()
                .bookingReference(bookingReference)
                .totalAmount(totalAmount)
                .totalTickets(safeTickets.size())
                .status(deriveStatus(safeTickets))
                .createdAt(createdAt)
                .tickets(safeTickets)
                .build();

    }

    private static BookingStatus deriveStatus(List<TicketResponse> tickets) {
        long voidedCount = tickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.CANCELLED
                        || t.getStatus() == TicketStatus.REFUNDED)
                .count();

        if (voidedCount == tickets.size()) {
            return BookingStatus.CANCELLED;
        }
        if (voidedCount > 0) {
            return BookingStatus.PARTIALLY_CANCELLED;
        }
        return BookingStatus.CONFIRMED;
    }

}
