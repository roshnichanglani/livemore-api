package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.response.TicketResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TicketService {

    TicketResponse getTicketByCode(String ticketCode, Long requesterId);

    TicketResponse checkInTicket(String ticketCode, Long organizerId);

    List<TicketResponse> getUserTickets(Long userId);

    List<TicketResponse> getTicketsByBookingReference(String bookingReference, Long userId);

    Page<TicketResponse> getEventTickets(Long eventId, Long organizerId, Pageable pageable);

    Page<TicketResponse> getTierTickets(Long tierId, Long organizerId, Pageable pageable);
}
