package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.TicketBookingRequest;
import com.roshni.livemoreapi.dto.response.BookingResponse;
import com.roshni.livemoreapi.dto.response.TicketResponse;
import com.roshni.livemoreapi.entity.Event;
import com.roshni.livemoreapi.entity.Ticket;
import com.roshni.livemoreapi.entity.TicketTier;
import com.roshni.livemoreapi.entity.User;
import com.roshni.livemoreapi.enums.EventStatus;
import com.roshni.livemoreapi.enums.TicketStatus;
import com.roshni.livemoreapi.exception.BadRequestException;
import com.roshni.livemoreapi.exception.ResourceNotFoundException;
import com.roshni.livemoreapi.exception.UnauthorizedException;
import com.roshni.livemoreapi.repository.EventRepository;
import com.roshni.livemoreapi.repository.TicketRepository;
import com.roshni.livemoreapi.repository.TicketTierRepository;
import com.roshni.livemoreapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class BookingServiceImpl implements BookingService{

    private final TicketRepository ticketRepository;
    private final TicketTierRepository ticketTierRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    @Override
    public BookingResponse createBooking(Long userId, TicketBookingRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        LocalDateTime now = LocalDateTime.now();
        Map<Long, Integer> quantitiesByTierId = aggregateAndSortItems(request);
        String bookingReference = generateBookingReference();

        List<Ticket> tickets = new ArrayList<>();

        for(Map.Entry<Long, Integer> entry : quantitiesByTierId.entrySet()) {
            Long tierId = entry.getKey();
            int requestedQty = entry.getValue();

            TicketTier tier = ticketTierRepository.findByIdWithLock(tierId)
                    .orElseThrow(() -> new ResourceNotFoundException("TicketTier", "id", tierId));


            validateTierForBooking(tier, requestedQty, now);

            int currentSold = tier.getSoldCount() != null ? tier.getSoldCount() : 0;
            tier.setSoldCount(currentSold + requestedQty);
            ticketTierRepository.save(tier);

            for (int i = 0; i < requestedQty; i++) {
                Ticket ticket = Ticket.builder()
                        .ticketCode(generateTicketCode())
                        .bookingReference(bookingReference)
                        .price(tier.getPrice())
                        .status(TicketStatus.ACTIVE)
                        .ticketTier(tier)
                        .user(user)
                        .build();
                tickets.add(ticket);
            }
        }

        List<Ticket> savedTickets = ticketRepository.saveAll(tickets);
        List<TicketResponse> ticketResponses = savedTickets.stream()
                .map(TicketResponse::fromEntity)
                .toList();

        return BookingResponse.fromTickets(bookingReference, ticketResponses);
    }

    private String generateBookingReference() {
        return "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String generateTicketCode() {
        return "TKT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    @Override
    public BookingResponse cancelBooking(String bookingReference, Long userId) {
        List<Ticket> tickets = ticketRepository.findByBookingReferenceWithLock(bookingReference);

        if (tickets.isEmpty()) {
            throw new ResourceNotFoundException("Booking", "reference", bookingReference);
        }

        verifyBookingOwner(tickets, userId);

        Map<Long, Integer> releasedQtyByTierId = new TreeMap<>();
        for (Ticket ticket : tickets) {
            if (ticket.getStatus() == TicketStatus.CANCELLED || ticket.getStatus() == TicketStatus.REFUNDED) {
                continue;
            }

            if (ticket.getCheckedInAt() != null || ticket.getStatus() == TicketStatus.USED) {
                throw new BadRequestException("Cannot cancel a booking that already has checked-in or used tickets");
            }

            ticket.setStatus(TicketStatus.CANCELLED);

            Long tierId = ticket.getTicketTier().getId();

            if (releasedQtyByTierId.containsKey(tierId)) {
                releasedQtyByTierId.put(tierId, releasedQtyByTierId.get(tierId) + 1);
            } else {
                releasedQtyByTierId.put(tierId, 1);
            }
        }

        ticketRepository.saveAll(tickets);

        for (Map.Entry<Long, Integer> entry : releasedQtyByTierId.entrySet()) {
            TicketTier tier = ticketTierRepository.findByIdWithLock(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("TicketTier", "id", entry.getKey()));

            int currentSold = tier.getSoldCount() != null ? tier.getSoldCount() : 0;
            tier.setSoldCount(Math.max(0, currentSold - entry.getValue()));

            ticketTierRepository.save(tier);
        }

        List<TicketResponse> responses = tickets.stream()
                .sorted(Comparator.comparing(Ticket::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(TicketResponse::fromEntity)
                .toList();

        return BookingResponse.fromTickets(bookingReference, responses);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingByReference(String bookingReference, Long userId) {
        List<Ticket> tickets = ticketRepository.findByBookingReferenceOrderByIdAsc(bookingReference);

        if (tickets.isEmpty()) {
            throw new ResourceNotFoundException("Booking", "reference", bookingReference);
        }

        verifyBookingOwner(tickets, userId);

        List<TicketResponse> responses = tickets.stream()
                .map(TicketResponse::fromEntity)
                .toList();

        return BookingResponse.fromTickets(bookingReference, responses);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getUserBookings(Long userId) {

        List<Ticket> tickets = ticketRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        return groupTicketsByBookingReference(tickets);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByEventId(Long eventId, Long organizerId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        verifyEventOrganizer(event, organizerId);

        List<Ticket> tickets = ticketRepository.findByTicketTier_EventIdOrderByCreatedAtDescIdDesc(eventId);
        return groupTicketsByBookingReference(tickets);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByTierId(Long tierId, Long organizerId) {
        TicketTier ticketTier = ticketTierRepository.findById(tierId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket Tier", "id", tierId));

        verifyEventOrganizer(ticketTier.getEvent(), organizerId);

        List<Ticket> tickets = ticketRepository.findByTicketTierIdOrderByCreatedAtDescIdDesc(tierId);
        return groupTicketsByBookingReference(tickets);
    }

    private void verifyBookingOwner(List<Ticket> tickets, Long userId) {
        boolean allOwnedByUser = tickets.stream()
                .allMatch(t -> t.getUser() != null && userId != null && userId.equals(t.getUser().getId()));

        if (!allOwnedByUser) {
            throw new UnauthorizedException("You are not authorized to access this booking");
        }
    }

    private List<BookingResponse> groupTicketsByBookingReference(List<Ticket> tickets) {
        if (tickets.isEmpty()) {
            return List.of();
        }

        Map<String, List<TicketResponse>> grouped = new LinkedHashMap<>();
        for(Ticket t : tickets)  {
            String br = t.getBookingReference();
            if(!grouped.containsKey(br)) {
                grouped.put(br, new ArrayList<>());
            }
            grouped.get(br).add(TicketResponse.fromEntity(t));
        }

        return grouped.entrySet().stream()
                .map(entry -> BookingResponse.fromTickets(entry.getKey(), entry.getValue()))
                .toList();
    }

    private void verifyEventOrganizer(Event event, Long organizerId) {
        if (event == null || event.getOrganizer() == null || organizerId == null
                || !organizerId.equals(event.getOrganizer().getId())) {
            throw new UnauthorizedException("You are not authorized to view bookings for this event");
        }
    }

    private Map<Long, Integer> aggregateAndSortItems(TicketBookingRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new BadRequestException("Booking cart must contain at least one ticket selection");
        }

        Map<Long, Integer> aggregated = new TreeMap<>();

        for(TicketBookingRequest.TicketItemRequest item : request.getItems()) {
            if (item == null || item.getTierId() == null || item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new BadRequestException("Invalid ticket item in booking request");
            }

            Long tierId = item.getTierId();
            int qty = item.getQuantity();

            if (aggregated.containsKey(tierId)) {
                aggregated.put(tierId, aggregated.get(tierId) + qty);
            } else {
                aggregated.put(tierId, qty);
            }
        }

        return aggregated;
    }

    private void validateTierForBooking(TicketTier tier, int requestedQty, LocalDateTime now) {
        if (Boolean.TRUE.equals(tier.getIsDeleted()) || Boolean.FALSE.equals(tier.getIsActive()) ) {
            throw new BadRequestException("Ticket tier " + tier.getId() + " is not available");
        }

        Event event = tier.getEvent();

        if (event == null || Boolean.TRUE.equals(event.getIsDeleted()) || event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException("Event is not open for bookings");
        }

        if (event.getEndTime() != null && now.isAfter(event.getEndTime())) {
            throw new BadRequestException("Event has already ended");
        }

        if (tier.getBookingStartTime() != null && now.isBefore(tier.getBookingStartTime())) {
            throw new BadRequestException("Booking window has not opened yet for tier " + tier.getId());
        }

        if (tier.getBookingEndTime() != null && now.isAfter(tier.getBookingEndTime())) {
            throw new BadRequestException("Booking window has closed for tier " + tier.getId());
        }

        if (tier.getMaxPerOrder() != null && requestedQty > tier.getMaxPerOrder()) {
            throw new BadRequestException(
                    "Requested quantity (" + requestedQty + ") exceeds maximum limit per order (" + tier.getMaxPerOrder() + ")"
            );
        }

        int currentSold = tier.getSoldCount() != null ? tier.getSoldCount() : 0;
        int capacity = tier.getCapacity() != null ? tier.getCapacity() : 0;
        if (currentSold + requestedQty > capacity) {
            throw new BadRequestException("Not enough tickets available for tier " + tier.getId());
        }

    }

}
