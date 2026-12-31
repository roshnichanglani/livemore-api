package com.roshni.livemoreapi.controller.v1;

import com.roshni.livemoreapi.dto.response.TicketResponse;
import com.roshni.livemoreapi.security.UserPrincipal;
import com.roshni.livemoreapi.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/tickets/{ticketCode}")
    public ResponseEntity<TicketResponse> getTicketByCode(
            @PathVariable String ticketCode,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.getTicketByCode(ticketCode, currentUser.getId()));
    }

    @GetMapping("/tickets")
    public ResponseEntity<List<TicketResponse>> getUserTickets(
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.getUserTickets(currentUser.getId()));
    }

    @GetMapping("/bookings/{bookingReference}/tickets")
    public ResponseEntity<List<TicketResponse>> getTicketsByBookingReference(
            @PathVariable String bookingReference,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.getTicketsByBookingReference(bookingReference, currentUser.getId()));
    }

    @GetMapping("/events/{eventId}/tickets")
    @PreAuthorize("hasAnyRole('ADMIN', 'ORGANIZER')")
    public ResponseEntity<Page<TicketResponse>> getEventTickets(
            @PathVariable Long eventId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.getEventTickets(eventId, currentUser.getId(), pageable));
    }

    @GetMapping("/ticket-tiers/{tierId}/tickets")
    @PreAuthorize("hasAnyRole('ADMIN', 'ORGANIZER')")
    public ResponseEntity<Page<TicketResponse>> getTierTickets(
            @PathVariable Long tierId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.getTierTickets(tierId, currentUser.getId(), pageable));
    }

    @PatchMapping("/tickets/{ticketCode}/check-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'ORGANIZER')")
    public ResponseEntity<TicketResponse> checkInTicket(
            @PathVariable String ticketCode,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(ticketService.checkInTicket(ticketCode, currentUser.getId()));
    }
}
