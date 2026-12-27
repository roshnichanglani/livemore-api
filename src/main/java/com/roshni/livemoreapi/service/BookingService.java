package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.TicketBookingRequest;
import com.roshni.livemoreapi.dto.response.BookingResponse;

import java.util.List;

public interface BookingService {
    BookingResponse createBooking(Long userId, TicketBookingRequest request);

    BookingResponse cancelBooking(String bookingReference, Long userId);

    BookingResponse getBookingByReference(String bookingReference, Long userId);

    List<BookingResponse> getUserBookings(Long userId);

    List<BookingResponse> getBookingsByEventId(Long eventId, Long organizerId);

    List<BookingResponse> getBookingsByTierId(Long tierId, Long organizerId);
}
