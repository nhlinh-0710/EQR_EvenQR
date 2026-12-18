package com.eventqr.repository;

import com.eventqr.model.EventTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventTicketRepository extends JpaRepository<EventTicket, Long> {

    boolean existsByEventIdAndUserId(Long eventId, Long userId);

    boolean existsByEventIdAndUserIdAndCancelledFalse(Long eventId, Long userId);

    Optional<EventTicket> findByEventIdAndUserId(Long eventId, Long userId);

    List<EventTicket> findByUserId(Long userId);

    List<EventTicket> findByEventId(Long eventId);

    List<EventTicket> findByEventIdIn(Collection<Long> eventIds);

    long countByEventIdAndCancelledFalse(Long eventId);

    long countByCancelledFalse();

    void deleteByEventId(Long eventId);
}
