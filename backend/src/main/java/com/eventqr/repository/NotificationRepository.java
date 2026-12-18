package com.eventqr.repository;

import com.eventqr.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Notification> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, Notification.NotificationStatus status);

    long countByUserIdAndStatus(Long userId, Notification.NotificationStatus status);

    @Query("SELECT COUNT(n) > 0 FROM Notification n WHERE n.userId = :userId AND n.eventId = :eventId AND n.title = :title")
    boolean existsByUserIdAndEventIdAndTitle(@Param("userId") Long userId, @Param("eventId") Long eventId, @Param("title") String title);

    @Modifying
    @Query("UPDATE Notification n SET n.status = com.eventqr.model.Notification$NotificationStatus.read WHERE n.userId = :userId AND n.status = com.eventqr.model.Notification$NotificationStatus.unread")
    int markAllAsReadByUserId(@Param("userId") Long userId);
}
