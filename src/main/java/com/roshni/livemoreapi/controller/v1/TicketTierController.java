package com.roshni.livemoreapi.controller.v1;

import com.roshni.livemoreapi.dto.request.TicketTierRequest;
import com.roshni.livemoreapi.dto.response.TicketTierResponse;
import com.roshni.livemoreapi.security.UserPrincipal;
import com.roshni.livemoreapi.service.TicketTierService;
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
public class TicketTierController {

    private final TicketTierService ticketTierService;

    @GetMapping("/ticket-tiers/{tierId}")
    public ResponseEntity<TicketTierResponse> getTierById(@PathVariable Long tierId) {
        return ResponseEntity.ok(ticketTierService.getTierById(tierId));
    }

    @GetMapping("/events/{eventId}/ticket-tiers")
    public ResponseEntity<List<TicketTierResponse>> getTiersByEventId(@PathVariable Long eventId) {
        return ResponseEntity.ok(ticketTierService.getTiersByEventId(eventId));
    }

    @GetMapping("/events/slug/{slug}/ticket-tiers")
    public ResponseEntity<List<TicketTierResponse>> getTiersByEventSlug(@PathVariable String slug) {
        return ResponseEntity.ok(ticketTierService.getTiersByEventSlug(slug));
    }


    @GetMapping("/events/{eventId}/ticket-tiers/manage")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<List<TicketTierResponse>> getAllTiersForEvent(
            @PathVariable Long eventId,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(
                ticketTierService.getAllTiersForEventByOrganizer(eventId, currentUser.getId())
        );
    }

    @PostMapping("/events/{eventId}/ticket-tiers")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<TicketTierResponse> createTier(
            @PathVariable Long eventId,
            @Valid @RequestBody TicketTierRequest ticketTierRequest,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
            TicketTierResponse created = ticketTierService.createTier(eventId, ticketTierRequest, userPrincipal.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/events/{eventId}/ticket-tiers/{tierId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<TicketTierResponse> updateTier(
            @PathVariable Long eventId,
            @PathVariable Long tierId,
            @Valid @RequestBody TicketTierRequest ticketTierRequest,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        TicketTierResponse updated = ticketTierService.updateTier(eventId, tierId, ticketTierRequest, userPrincipal.getId());
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/events/{eventId}/ticket-tiers/{tierId}/active")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<TicketTierResponse> toggleTierActive(
            @PathVariable Long eventId,
            @PathVariable Long tierId,
            @RequestParam boolean active,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(
                ticketTierService.toggleTierActive(eventId, tierId, active, currentUser.getId())
        );
    }

    @DeleteMapping("/events/{eventId}/ticket-tiers/{tierId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<Void> deleteTier(
            @PathVariable Long eventId,
            @PathVariable Long tierId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        ticketTierService.deleteTier(eventId, tierId, userPrincipal.getId());
        return ResponseEntity.noContent().build();
    }

}
