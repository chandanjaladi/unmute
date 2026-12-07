package com.unmute.repository;

import com.unmute.model.Notification;
import com.unmute.model.User;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/** Reads and saves notifications. Spring Data writes the implementation. */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * A person's most recent notifications.
     *
     * @param recipient whose notifications to read
     * @param limit     the most to return
     * @return the notifications, newest first
     */
    List<Notification> findByRecipientOrderByCreatedAtDesc(User recipient, Limit limit);

    /**
     * Marks every unread notification for a person as read.
     *
     * @param recipient whose notifications to mark
     * @param now       the time to record as when they were read
     * @return how many notifications were changed
     */
    @Modifying
    @Query("update Notification n set n.readAt = :now where n.recipient = :recipient and n.readAt is null")
    int markAllRead(@Param("recipient") User recipient, @Param("now") Instant now);
}
