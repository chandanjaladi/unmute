package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.FinanceDtos.NotificationView;
import com.unmute.model.Notification;
import com.unmute.model.SessionStatus;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.NotificationRepository;
import com.unmute.repository.UserRepository;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** The bell: things that happened while you were away. */
@Service
@Transactional
public class NotificationService {

    private static final int SHOWN = 20;

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserRepository users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    public List<NotificationView> list(String username) {
        User me = user(username);
        return notifications.findByRecipientOrderByCreatedAtDesc(me, Limit.of(SHOWN)).stream()
                .map(n -> view(n, me))
                .toList();
    }

    public void markAllRead(String username) {
        notifications.markAllRead(user(username), Instant.now(clock));
    }

    private User user(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    private static NotificationView view(Notification n, User me) {
        TalkSession s = n.getSession();
        boolean waiting = s != null
                && s.getStatus() == SessionStatus.WAITING
                && s.getRequestedListener() != null
                && Objects.equals(s.getRequestedListener().getId(), me.getId())
                && !s.isRequestDeclined();
        return new NotificationView(
                n.getId(),
                n.getKind(),
                s == null ? null : s.getId(),
                s == null ? null : s.getDisplayName(),
                s == null ? null : s.getLanguage(),
                s == null ? 0 : s.getMinutes(),
                s == null ? 0 : Pricing.companionCents(s.getMinutes()),
                n.getCreatedAt(),
                n.getReadAt() != null,
                waiting);
    }
}
