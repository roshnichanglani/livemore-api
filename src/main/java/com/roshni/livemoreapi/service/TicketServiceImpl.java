package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.response.TicketResponse;
import com.roshni.livemoreapi.entity.Event;
import com.roshni.livemoreapi.entity.Ticket;
import com.roshni.livemoreapi.entity.TicketTier;
import com.roshni.livemoreapi.enums.TicketStatus;
import com.roshni.livemoreapi.exception.BadRequestException;
import com.roshni.livemoreapi.exception.ResourceNotFoundException;
import com.roshni.livemoreapi.exception.UnauthorizedException;
import com.roshni.livemoreapi.repository.EventRepository;
import com.roshni.livemoreapi.repository.TicketRepository;
import com.roshni.livemoreapi.repository.TicketTierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final EventRepository eventRepository;
    private final TicketTierRepository ticketTierRepository;

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getTicketByCode(String ticketCode, Long requesterId) {
        Ticket ticket = ticketRepository.findByTicketCode(ticketCode)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "code", ticketCode));

        boolean isOwner = ticket.getUser() != null && requesterId != null
                && requesterId.equals(ticket.getUser().getId());

        Event event = ticket.getTicketTier() != null ? ticket.getTicketTier().getEvent() : null;
        boolean isOrganizer = event != null && event.getOrganizer() != null && requesterId != null
                && requesterId.equals(event.getOrganizer().getId());

        if (!isOwner && !isOrganizer) {
            throw new UnauthorizedException("You are not authorized to view this ticket");
        }

        return TicketResponse.fromEntity(ticket);
    }

    @Override
    public TicketResponse checkInTicket(String ticketCode, Long organizerId) {
        Ticket ticket = ticketRepository.findByTicketCodeWithLock(ticketCode)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "code", ticketCode));

        Event event = ticket.getTicketTier() != null ? ticket.getTicketTier().getEvent() : null;
        verifyEventOrganizer(event, organizerId);

        if (ticket.getStatus() == TicketStatus.CANCELLED || ticket.getStatus() == TicketStatus.REFUNDED) {
            throw new BadRequestException("Cannot check in a cancelled or refunded ticket");
        }

        if (ticket.getStatus() == TicketStatus.USED || ticket.getCheckedInAt() != null) {
            throw new BadRequestException("Ticket has already been checked in");
        }

        ticket.setStatus(TicketStatus.USED);
        ticket.setCheckedInAt(LocalDateTime.now());

        Ticket savedTicket = ticketRepository.save(ticket);
        return TicketResponse.fromEntity(savedTicket);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getUserTickets(Long userId) {

        return ticketRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(TicketResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> getTicketsByBookingReference(String bookingReference, Long userId) {
        List<Ticket> tickets = ticketRepository.findByBookingReferenceOrderByIdAsc(bookingReference);

        if (tickets.isEmpty()) {
            throw new ResourceNotFoundException("Booking", "reference", bookingReference);
        }

        boolean allOwnedByUser = tickets.stream()
                .allMatch(t -> t.getUser() != null && userId != null && userId.equals(t.getUser().getId()));

        if (!allOwnedByUser) {
            throw new UnauthorizedException("You are not authorized to access these tickets");
        }

        return tickets.stream()
                .map(TicketResponse::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TicketResponse> getEventTickets(Long eventId, Long organizerId, Pageable pageable) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", eventId));

        verifyEventOrganizer(event, organizerId);

        return ticketRepository.findByTicketTier_EventId(eventId, pageable)
                .map(TicketResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TicketResponse> getTierTickets(Long tierId, Long organizerId, Pageable pageable) {

        TicketTier ticketTier = ticketTierRepository.findById(tierId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket Tier", "id", tierId));

        verifyEventOrganizer(ticketTier.getEvent(), organizerId);

        return ticketRepository.findByTicketTierId(tierId, pageable)
                .map(TicketResponse::fromEntity);
    }

    private void verifyEventOrganizer(Event event, Long organizerId) {
        if (event == null || event.getOrganizer() == null || organizerId == null || !organizerId.equals(event.getOrganizer().getId())) {
            throw new UnauthorizedException("You are not authorized to manage tickets for this event");
        }
    }
}
