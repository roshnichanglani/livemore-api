package com.roshni.livemoreapi.controller.v1;

import com.roshni.livemoreapi.dto.request.TicketBookingRequest;
import com.roshni.livemoreapi.dto.response.BookingResponse;
import com.roshni.livemoreapi.security.UserPrincipal;
import com.roshni.livemoreapi.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @GetMapping("/bookings/{bookingReference}")
    public ResponseEntity<BookingResponse> getBookingsByReference(
            @PathVariable String bookingReference,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(bookingService.getBookingByReference(bookingReference, currentUser.getId()));
    }

    @GetMapping("/bookings/me")
    public ResponseEntity<List<BookingResponse>> getUserBookings(
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(bookingService.getUserBookings(currentUser.getId()));
    }

    @GetMapping("/events/{eventId}/bookings")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<List<BookingResponse>> getBookingsByEventId(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(bookingService.getBookingsByEventId(eventId, currentUser.getId()));
    }

    @GetMapping("/ticket-tiers/{tierId}/bookings")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<List<BookingResponse>> getBookingsByTierId(
            @PathVariable Long tierId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(bookingService.getBookingsByTierId(tierId, currentUser.getId()));
    }

    @PostMapping("/bookings")
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody TicketBookingRequest ticketBookingRequest,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        BookingResponse bookingResponse = bookingService.createBooking(currentUser.getId(), ticketBookingRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingResponse);
    }

    @PatchMapping("/bookings/{bookingReference}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(
            @PathVariable String bookingReference,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        return ResponseEntity.ok(bookingService.cancelBooking(bookingReference, currentUser.getId()));
    }
}
