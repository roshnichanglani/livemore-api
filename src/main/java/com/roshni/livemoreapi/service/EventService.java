package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.EventRequest;
import com.roshni.livemoreapi.dto.response.EventResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EventService {

    EventResponse getEventById(Long id);
    EventResponse getEventBySlug(String slug);
    EventResponse createEvent(EventRequest request, Long organizerId);
    EventResponse updateEvent(Long id, EventRequest request, Long organizerId);
    void deleteEvent(Long id, Long organizerId);
    EventResponse cancelEvent(Long id, Long organizerId);
    Page<EventResponse> getAllEvents(Pageable pageable);
    Page<EventResponse> searchEvents(String keyword, Pageable pageable);
    Page<EventResponse> getEventsByCategory(Long categoryId, Pageable pageable);
    Page<EventResponse> getEventsByCategorySlug(String categorySlug, Pageable pageable);
    Page<EventResponse> getUpcomingEvents(Pageable pageable);

}
