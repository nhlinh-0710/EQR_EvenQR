package com.eventqr.repository;

import com.eventqr.model.CheckInHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface CheckinRepository extends JpaRepository<CheckInHistory, Long> {

    boolean existsByTicket_TicketId(Long ticketId);

    @Query("SELECT COUNT(c) > 0 FROM CheckInHistory c WHERE c.eventId = :eventId AND c.userId = :userId")
    boolean existsByEventIdAndUserId(@Param("eventId") Long eventId, @Param("userId") Long userId);

    @Query("SELECT COUNT(c) FROM CheckInHistory c WHERE c.eventId = :eventId")
    int countByEventId(@Param("eventId") Long eventId);

    @Query("SELECT COUNT(c) FROM CheckInHistory c WHERE c.eventId IN :eventIds")
    long countByEventIdIn(@Param("eventIds") Collection<Long> eventIds);

    List<CheckInHistory> findByEventIdIn(Collection<Long> eventIds);

    List<CheckInHistory> findByUserId(Long userId);

    @Query("SELECT c FROM CheckInHistory c " +
           "JOIN Event e ON c.eventId = e.eventId " +
           "WHERE e.organizerId = :organizerId " +
           "ORDER BY c.checkedAt DESC")
    List<CheckInHistory> findByOrganizerId(@Param("organizerId") Long organizerId);

    @Query("SELECT c FROM CheckInHistory c " +
           "JOIN Event e ON c.eventId = e.eventId " +
           "WHERE c.eventId = :eventId AND e.organizerId = :organizerId " +
           "ORDER BY c.checkedAt DESC")
    List<CheckInHistory> findByEventIdAndOrganizerId(@Param("eventId") Long eventId, @Param("organizerId") Long organizerId);

    List<CheckInHistory> findByEventId(Long eventId);

    void deleteByEventId(Long eventId);
}
