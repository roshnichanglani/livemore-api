package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.EventRequest;
import com.roshni.livemoreapi.dto.response.EventResponse;
import com.roshni.livemoreapi.entity.Category;
import com.roshni.livemoreapi.entity.Event;
import com.roshni.livemoreapi.entity.User;
import com.roshni.livemoreapi.enums.EventStatus;
import com.roshni.livemoreapi.exception.BadRequestException;
import com.roshni.livemoreapi.exception.ResourceNotFoundException;
import com.roshni.livemoreapi.exception.UnauthorizedException;
import com.roshni.livemoreapi.repository.CategoryRepository;
import com.roshni.livemoreapi.repository.EventRepository;
import com.roshni.livemoreapi.repository.UserRepository;
import com.roshni.livemoreapi.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class EventServiceImpl implements EventService {
    private final EventRepository eventRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id) {
        Event event = eventRepository.findByIdAndIsDeletedFalse(id)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", id));
        return EventResponse.fromEntity(event);
    }

    @Override
    @Transactional(readOnly = true)
    public EventResponse getEventBySlug(String slug) {
        Event event = eventRepository.findBySlugAndIsDeletedFalse(slug)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "slug", slug));
        return EventResponse.fromEntity(event);
    }

    @Override
    public EventResponse createEvent(EventRequest request, Long organizerId) {
        Category category = findCategoryOrThrow(request.getCategoryId());
        User organizer = userRepository.findById(organizerId).orElseThrow(
                () -> new ResourceNotFoundException("user", "id", organizerId)
        );
        validateEventSchedule(request.getStartTime(), request.getEndTime());

        String uniqueSlug = SlugUtil.generateUniqueSlug(request.getTitle(), eventRepository);

        Event event = Event.builder()
                .title(request.getTitle())
                .slug(uniqueSlug)
                .description(request.getDescription())
                .thingsToKnow(request.getThingsToKnow())
                .venueName(request.getVenueName())
                .location(request.getLocation())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .bannerUrl(request.getBannerUrl())
                .ageRestriction(request.getAgeRestriction())
                .category(category)
                .organizer(organizer)
                .build();

        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
            if (request.getStatus() == EventStatus.PUBLISHED && event.getPublishedAt() == null) {
                event.setPublishedAt(LocalDateTime.now());
            }
        }

        Event savedEvent = eventRepository.save(event);
        return EventResponse.fromEntity(savedEvent);
    }

    @Override
    public EventResponse updateEvent(Long id, EventRequest request, Long organizerId) {
        Event event = eventRepository.findById(id)
                        .filter(e -> !Boolean.TRUE.equals(e.getIsDeleted()))
                                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", id));

        verifyOrganizer(event, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Cancelled events cannot be updated");
        }

        if (request.getTitle() != null) {
            event.setTitle(request.getTitle());
            String uniqueSlug = SlugUtil.generateUniqueSlug(request.getTitle(), eventRepository);
            event.setSlug(uniqueSlug);
        }

        if (request.getDescription() != null) {
            event.setDescription(request.getDescription());
        }

        if (request.getThingsToKnow() != null) {
            event.setThingsToKnow(request.getThingsToKnow());
        }

        if (request.getVenueName() != null) {
            event.setVenueName(request.getVenueName());
        }

        if (request.getLocation() != null) {
            event.setLocation(request.getLocation());
        }

        if (request.getBannerUrl() != null) {
            event.setBannerUrl(request.getBannerUrl());
        }

        if (request.getAgeRestriction() != null) {
            event.setAgeRestriction(request.getAgeRestriction());
        }

        if (request.getCategoryId() != null) {
            Category category = findCategoryOrThrow(request.getCategoryId());
            event.setCategory(category);
        }

        LocalDateTime updatedStartTime = request.getStartTime() != null
                ? request.getStartTime()
                : event.getStartTime();
        LocalDateTime updatedEndTime = request.getEndTime() != null
                ? request.getEndTime()
                : event.getEndTime();

        validateEventSchedule(updatedStartTime, updatedEndTime);
        event.setStartTime(updatedStartTime);
        event.setEndTime(updatedEndTime);

        if (request.getStatus() != null) {
            EventStatus previousStatus = event.getStatus();
            event.setStatus(request.getStatus());

            if (previousStatus == EventStatus.DRAFT
                    && request.getStatus() == EventStatus.PUBLISHED
                    && event.getPublishedAt() == null) {
                event.setPublishedAt(LocalDateTime.now());
            }
        }

        Event savedEvent = eventRepository.save(event);
        return EventResponse.fromEntity(savedEvent);
    }

    @Override
    public void deleteEvent(Long id, Long organizerId) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", id));

        verifyOrganizer(event, organizerId);

        if (Boolean.TRUE.equals(event.getIsDeleted())) {
            return;
        }

        event.setIsDeleted(true);
        eventRepository.save(event);
    }

    @Override
    public EventResponse cancelEvent(Long id, Long organizerId) {
        Event event = eventRepository.findById(id)
                .filter(e -> !Boolean.TRUE.equals(e.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Event", "id", id));

        verifyOrganizer(event, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED) {
            return EventResponse.fromEntity(event);
        }

        event.setStatus(EventStatus.CANCELLED);
        Event savedEvent = eventRepository.save(event);
        return EventResponse.fromEntity(savedEvent);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventResponse> getAllEvents(Pageable pageable) {
        return eventRepository.findByStatusAndIsDeletedFalse(EventStatus.PUBLISHED, pageable)
                .map(EventResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventResponse> searchEvents(String keyword, Pageable pageable) {
        if(keyword == null || keyword.isBlank()) {
            return getAllEvents(pageable);
        }
        return eventRepository.searchEvents(keyword, EventStatus.PUBLISHED, pageable).map(EventResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventResponse> getEventsByCategory(Long categoryId, Pageable pageable) {
        findCategoryOrThrow(categoryId);
        return eventRepository.findByCategoryIdAndStatusAndIsDeletedFalse(categoryId, EventStatus.PUBLISHED, pageable).map(EventResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventResponse> getEventsByCategorySlug(String categorySlug, Pageable pageable) {
        if(!categoryRepository.existsBySlug(categorySlug)) {
           throw new ResourceNotFoundException("category", "slug", categorySlug);
        }
        return eventRepository.findByCategorySlugAndStatusAndIsDeletedFalse(categorySlug, EventStatus.PUBLISHED, pageable).map(EventResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventResponse> getUpcomingEvents(Pageable pageable) {
        return eventRepository.findUpcomingEvents(EventStatus.PUBLISHED, LocalDateTime.now(), pageable)
                .map(EventResponse::fromEntity);
    }

    private Category findCategoryOrThrow(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", categoryId));
    }

    private void validateEventSchedule(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            throw new BadRequestException("Event end time must be after start time");
        }
    }

    private void verifyOrganizer(Event event, Long organizerId) {
        if (organizerId == null || event.getOrganizer() == null || !organizerId.equals(event.getOrganizer().getId())) {
            throw new UnauthorizedException("You are not authorized to modify this event");
        }
    }
}
