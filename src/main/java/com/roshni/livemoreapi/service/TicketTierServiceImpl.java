package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.TicketTierRequest;
import com.roshni.livemoreapi.dto.response.TicketTierResponse;
import com.roshni.livemoreapi.entity.Event;
import com.roshni.livemoreapi.entity.TicketTier;
import com.roshni.livemoreapi.enums.EventStatus;
import com.roshni.livemoreapi.exception.BadRequestException;
import com.roshni.livemoreapi.exception.ResourceNotFoundException;
import com.roshni.livemoreapi.exception.UnauthorizedException;
import com.roshni.livemoreapi.repository.EventRepository;
import com.roshni.livemoreapi.repository.TicketTierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class TicketTierServiceImpl implements TicketTierService {

    private final TicketTierRepository ticketTierRepository;
    private final EventRepository eventRepository;
    private static final int DEFAULT_MAX_PER_ORDER = 10;

    @Override
    public TicketTierResponse createTier(Long eventId, TicketTierRequest request, Long organizerId) {

        Event event = findActiveEventOrThrow(eventId);
        verifyOrganizer(event, organizerId);
        ensureEventModifiable(event);

        validatePrice(request.getPrice());
        validateCapacity(request.getCapacity(), 0);
        validateBookingWindow(request.getBookingStartTime(), request.getBookingEndTime(), event);

        int maxPerOrder = request.getMaxPerOrder() != null ? request.getMaxPerOrder() : DEFAULT_MAX_PER_ORDER;
        validateMaxPerOrder(maxPerOrder, request.getCapacity());

        if(request.getDisplayOrder() != null) {
           validateDisplayOrder(request.getDisplayOrder());
        }

        String normalizedName = request.getName().trim();

        TicketTier tier = TicketTier.builder()
                .name(normalizedName)
                .description(request.getDescription())
                .event(event)
                .price(request.getPrice())
                .capacity(request.getCapacity())
                .maxPerOrder(request.getMaxPerOrder())
                .displayOrder(request.getDisplayOrder())
                .bookingStartTime(request.getBookingStartTime())
                .bookingEndTime(request.getBookingEndTime())
                .build();

        TicketTier savedTier = ticketTierRepository.save(tier);
        return TicketTierResponse.fromEntity(savedTier);

    }

    @Override
    public TicketTierResponse updateTier(Long eventId, Long tierId, TicketTierRequest request, Long organizerId) {
        Event event = findActiveEventOrThrow(eventId);
        verifyOrganizer(event, organizerId);
        ensureEventModifiable(event);

        TicketTier tier = findActiveTierInEventOrThrow(eventId, tierId);

        if(request.getName() != null && !request.getName().isEmpty()) {
            tier.setName(request.getName().trim());
        }

        if(request.getDescription() != null) {
            tier.setDescription(request.getDescription());
        }

        if(request.getPrice() != null) {
            validatePrice(request.getPrice());
            tier.setPrice(request.getPrice());
        }

        int currentSold = tier.getSoldCount() != null ? tier.getSoldCount() : 0;
        int newCapacity = request.getCapacity() != null ? request.getCapacity() : tier.getCapacity();
        validateCapacity(newCapacity, currentSold);

        int effectiveMaxPerOrder = request.getMaxPerOrder() != null ? request.getMaxPerOrder() : tier.getMaxPerOrder();
        validateMaxPerOrder(effectiveMaxPerOrder, newCapacity);

        LocalDateTime effectiveStart = request.getBookingStartTime() != null
                ? request.getBookingStartTime()
                : tier.getBookingStartTime();
        LocalDateTime effectiveEnd = request.getBookingEndTime() != null
                ? request.getBookingEndTime()
                : tier.getBookingEndTime();
        validateBookingWindow(effectiveStart, effectiveEnd, event);

        if (request.getDisplayOrder() != null) {
            validateDisplayOrder(request.getDisplayOrder());
            tier.setDisplayOrder(request.getDisplayOrder());
        }

        tier.setCapacity(newCapacity);
        tier.setMaxPerOrder(effectiveMaxPerOrder);
        tier.setBookingStartTime(effectiveStart);
        tier.setBookingEndTime(effectiveEnd);

        TicketTier savedTier = ticketTierRepository.save(tier);
        return TicketTierResponse.fromEntity(savedTier);
    }

    @Override
    public void deleteTier(Long eventId, Long tierId, Long organizerId) {
        Event event = findActiveEventOrThrow(eventId);
        verifyOrganizer(event, organizerId);

        TicketTier tier = findActiveTierInEventOrThrow(eventId, tierId);
        int sold = tier.getSoldCount() != null ? tier.getSoldCount() : 0;
        if(sold > 0) {
            throw new BadRequestException("Cannot delete a ticket tier that already has sold tickets; deactivate it instead");
        }

        tier.setIsDeleted(true);
        tier.setIsActive(false);
        ticketTierRepository.save(tier);
    }

    @Override
    @Transactional(readOnly = true)
    public TicketTierResponse getTierById(Long tierId) {
        TicketTier tier = ticketTierRepository.findById(tierId).orElseThrow(
                () -> new ResourceNotFoundException("TicketTier", "id", tierId)
        );

        if (!isTierPubliclyVisible(tier)) {
            throw new ResourceNotFoundException("TicketTier", "id", tierId);
        }

        return TicketTierResponse.fromEntity(tier);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketTierResponse> getTiersByEventId(Long eventId) {
        Event event = findActiveEventOrThrow(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Event", "id", eventId);
        }

        return ticketTierRepository.findByEventIdAndIsDeletedFalseAndIsActiveTrueOrderByDisplayOrderAscIdAsc(eventId)
                .stream()
                .map(TicketTierResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketTierResponse> getTiersByEventSlug(String slug) {
        Event event = eventRepository.findBySlugAndIsDeletedFalse(slug).filter(e -> e.getStatus() == EventStatus.PUBLISHED).orElseThrow(
                () -> new ResourceNotFoundException("Event", "slug", slug)
        );

        return ticketTierRepository
                .findByEvent_SlugAndIsDeletedFalseAndIsActiveTrueOrderByDisplayOrderAscIdAsc(event.getSlug())
                .stream()
                .map(TicketTierResponse::fromEntity)
                .toList();

    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketTierResponse> getAllTiersForEventByOrganizer(Long eventId, Long organizerId) {
        Event event = findActiveEventOrThrow(eventId);
        verifyOrganizer(event, organizerId);

        return ticketTierRepository.findByEventIdAndIsDeletedFalseOrderByDisplayOrderAscIdAsc(eventId)
                .stream()
                .map(TicketTierResponse::fromEntity)
                .toList();
    }

    @Override
    public TicketTierResponse toggleTierActive(Long eventId, Long tierId, boolean active, Long organizerId) {
        Event event = findActiveEventOrThrow(eventId);
        verifyOrganizer(event, organizerId);

        TicketTier tier = findActiveTierInEventOrThrow(eventId, tierId);

        tier.setIsActive(active);

        TicketTier savedTier = ticketTierRepository.save(tier);
        return TicketTierResponse.fromEntity(savedTier);
    }

    private boolean isTierPubliclyVisible(TicketTier tier) {
        if (Boolean.TRUE.equals(tier.getIsDeleted()) || !Boolean.TRUE.equals(tier.getIsActive())) {
            return false;
        }
        Event event = tier.getEvent();
        return event != null
                && !Boolean.TRUE.equals(event.getIsDeleted())
                && event.getStatus() == EventStatus.PUBLISHED;
    }

    private Event findActiveEventOrThrow(Long eventId) {
        return eventRepository.findByIdAndIsDeletedFalse(eventId).orElseThrow(
                () -> new ResourceNotFoundException("Event", "id", eventId)
        );
    }

    private void verifyOrganizer(Event event, Long organizerId) {
        if(organizerId == null || event.getOrganizer() == null || !organizerId.equals(event.getOrganizer().getId())) {
            throw new UnauthorizedException("You are not authorized to manage ticket tiers for this event");
        }
    }

    private TicketTier findActiveTierInEventOrThrow(Long eventId, Long tierId) {
        TicketTier tier = ticketTierRepository.findById(tierId).orElseThrow(
                () -> new ResourceNotFoundException("Ticket TIer", "id", tierId)
        );

        if(Boolean.TRUE.equals(tier.getIsDeleted())) {
            throw new ResourceNotFoundException("TicketTier", "id", tierId);
        }

        if(tier.getEvent() == null || !eventId.equals(tier.getEvent().getId())) {
            throw new BadRequestException("Ticket tier " + tierId + " does not belong to event " + eventId);
        }

        return tier;
    }

    private void validatePrice(BigDecimal price) {
        if(price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Ticket tier price cannot be negative");
        }
    }

    private void validateCapacity(int capacity, int soldCount) {
        if(capacity <= 0) {
            throw new BadRequestException("Ticket tier capacity must be greater than zero");
        }

        if(capacity < soldCount) {
            throw new BadRequestException(
                    "Ticket tier capacity (" + capacity + ") cannot be less than sold tickets (" + soldCount + ")"
            );
        }
    }

    private void validateBookingWindow(LocalDateTime bookingStart, LocalDateTime bookingEnd, Event event) {
        if(bookingStart != null && bookingEnd != null && !bookingEnd.isAfter(bookingStart)) {
            throw new BadRequestException("Booking end time must be after booking start time");
        }

        if(bookingEnd != null && event.getEndTime() != null && bookingEnd.isAfter(event.getEndTime())) {
            throw new BadRequestException("Booking end time cannot be after event end time");
        }
    }

    private void validateMaxPerOrder(int maxPerOrder, int capacity) {
        if(maxPerOrder <= 0) {
            throw new BadRequestException("Max tickets per order must be greater than zero");
        }

        if(maxPerOrder > capacity) {
            throw new BadRequestException(
                    "Max tickets per order (" + maxPerOrder + ") cannot exceed tier capacity (" + capacity + ")"
            );
        }
    }

    private void ensureEventModifiable(Event event) {
        if(event.getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Cannot modify ticket tiers for a cancelled event");
        }

        if(event.getEndTime() != null && LocalDateTime.now().isAfter(event.getEndTime())) {
            throw new BadRequestException("Cannot modify ticket tiers after the event has ended");
        }

    }

    private void validateDisplayOrder(int displayOrder) {
        if (displayOrder < 0) {
            throw new BadRequestException("Display order cannot be negative");
        }
    }
}
