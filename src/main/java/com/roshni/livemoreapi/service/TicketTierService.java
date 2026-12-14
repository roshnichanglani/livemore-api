package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.TicketTierRequest;
import com.roshni.livemoreapi.dto.response.TicketTierResponse;

import java.util.List;

public interface TicketTierService {
    TicketTierResponse createTier(Long eventId, TicketTierRequest request, Long organizerId);

    TicketTierResponse updateTier(Long eventId, Long tierId, TicketTierRequest request, Long organizerId);

    void deleteTier(Long eventId, Long tierId, Long organizerId);

    TicketTierResponse getTierById(Long tierId);

    List<TicketTierResponse> getTiersByEventId(Long eventId);

    List<TicketTierResponse> getTiersByEventSlug(String slug);

    List<TicketTierResponse> getAllTiersForEventByOrganizer(Long eventId, Long organizerId);

    TicketTierResponse toggleTierActive(Long eventId, Long tierId, boolean active, Long organizerId);
}
