package com.roshni.livemoreapi.controller.v1;

import com.roshni.livemoreapi.dto.request.EventRequest;
import com.roshni.livemoreapi.dto.response.EventResponse;
import com.roshni.livemoreapi.security.UserPrincipal;
import com.roshni.livemoreapi.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;

    @GetMapping
    public ResponseEntity<Page<EventResponse>> getAllEvents(
            @PageableDefault(size = 10, sort = "publishedAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return ResponseEntity.ok(eventService.getAllEvents(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @GetMapping("/slug/{slug}")
    public ResponseEntity<EventResponse> getEventBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(eventService.getEventBySlug(slug));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<Page<EventResponse>> getEventsByCategory(
            @PathVariable Long categoryId,
            @PageableDefault(size = 10, sort = "publishedAt", direction = Sort.Direction.DESC)  Pageable pageable
    ) {
        return ResponseEntity.ok(eventService.getEventsByCategory(categoryId, pageable));
    }

    @GetMapping("/category/slug/{categorySlug}")
    public ResponseEntity<Page<EventResponse>> getEventsByCategorySlug(
            @PathVariable String categorySlug,
            @PageableDefault(size = 10, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(eventService.getEventsByCategorySlug(categorySlug, pageable));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<Page<EventResponse>> getUpcomingEvents(
            @PageableDefault(size = 10, sort = "startTime", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(eventService.getUpcomingEvents(pageable));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<EventResponse>> searchEvents(
            @RequestParam String keyword,
            @PageableDefault(size = 10, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(eventService.searchEvents(keyword, pageable));
    }


    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventResponse> createEvent(@Valid @RequestBody EventRequest eventRequest,
                                                     @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        EventResponse created = eventService.createEvent(eventRequest, userPrincipal.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventResponse> updateEvent(@PathVariable Long id,
                                                     @Valid @RequestBody EventRequest eventRequest,
                                                     @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        EventResponse updated = eventService.updateEvent(id, eventRequest, userPrincipal.getId());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id,
                                            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        eventService.deleteEvent(id, userPrincipal.getId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventResponse> cancelEvent(@PathVariable Long id,
                                                     @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        EventResponse cancelled = eventService.cancelEvent(id, userPrincipal.getId());
        return ResponseEntity.ok(cancelled);
    }

}
