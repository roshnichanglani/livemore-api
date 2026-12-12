package com.roshni.livemoreapi.repository;

import com.roshni.livemoreapi.entity.Event;
import com.roshni.livemoreapi.enums.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long>, SlugifiedRepository {

    Optional<Event> findBySlugAndIsDeletedFalse(String slug);

    Optional<Event> findByIdAndIsDeletedFalse(Long id);

    Optional<Event> findByTitle(String title);

    Boolean existsByTitle(String title);

    // Public category queries: only non-deleted events with given status (e.g. PUBLISHED)
    Page<Event> findByCategoryIdAndStatusAndIsDeletedFalse(Long categoryId, EventStatus status, Pageable pageable);

    Page<Event> findByCategorySlugAndStatusAndIsDeletedFalse(String categorySlug, EventStatus status, Pageable pageable);

    // Find non-deleted events by status with pagination
    Page<Event> findByStatusAndIsDeletedFalse(EventStatus status, Pageable pageable);

    // Search non-deleted published events by title or description (parentheses around OR are critical)
    @Query("""
            SELECT e FROM Event e
            WHERE e.isDeleted = false
              AND e.status = :status
              AND (
                  lower(e.title) LIKE lower(concat('%', :searchTerm, '%'))
                  OR lower(e.description) LIKE lower(concat('%', :searchTerm, '%'))
              )
            """)
    Page<Event> searchEvents(
            @Param("searchTerm") String searchTerm,
            @Param("status") EventStatus status,
            Pageable pageable
    );

    // Find upcoming non-deleted events starting after 'now' filtered by status
    @Query("""
            SELECT e FROM Event e
            WHERE e.isDeleted = false
              AND e.status = :status
              AND e.startTime > :now
            ORDER BY e.startTime ASC
            """)
    Page<Event> findUpcomingEvents(
            @Param("status") EventStatus status,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );
}
