package com.dhoon.transfertracker.internal.notification.service;

import com.dhoon.transfertracker.internal.notification.domain.MemberNotification;
import com.dhoon.transfertracker.internal.notification.repository.MemberNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class NotificationInboxService {
    private final MemberNotificationRepository repository;
    private static final int PAGE_SIZE = 30;

    public enum Type { JOURNALIST, TEAM, PLAYER }
    public record Recipient(Long memberId, Type type, String message) {}
    public record Item(Long id, Long postId, String notificationType, String title,
                       String message, Instant createdAt, Instant readAt) {
        static Item of(MemberNotification n) {
            return new Item(n.getId(), n.getPostId(), n.getNotificationType(), n.getTitle(), n.getMessage(),
                    n.getCreatedAt().toInstant(ZoneOffset.UTC),
                    n.getReadAt() == null ? null : n.getReadAt().toInstant(ZoneOffset.UTC));
        }
    }
    public record Inbox(List<Item> notifications, Long nextCursor, boolean hasNext) {}
    public record UnreadCount(long count) {}

    // Called through a separate Spring bean; commit before any external FCM request.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void save(Long postId, Collection<Recipient> recipients) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        recipients.stream().sorted(Comparator.comparing(Recipient::memberId)).forEach(r ->
            repository.insertOnce(r.memberId(), postId, r.type().name(), "VEYRO", r.message(), now));
    }

    @Transactional(readOnly = true)
    public Inbox list(Long memberId, Long cursor, boolean unread) {
        if (cursor != null && cursor <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long before = cursor == null ? Long.MAX_VALUE : cursor;
        var page = PageRequest.of(0, PAGE_SIZE + 1);
        var rows = unread ? repository.findUnread(memberId, before, page) : repository.findInbox(memberId, before, page);
        boolean hasNext = rows.size() > PAGE_SIZE;
        var items = rows.stream().limit(PAGE_SIZE).map(Item::of).toList();
        return new Inbox(items, hasNext ? items.getLast().id() : null, hasNext);
    }

    @Transactional(readOnly = true)
    public UnreadCount unreadCount(Long memberId) {
        return new UnreadCount(repository.countByMemberIdAndReadAtIsNull(memberId));
    }

    @Transactional
    public void read(Long memberId, Long id) {
        if (repository.markRead(memberId, id, LocalDateTime.now(ZoneOffset.UTC)) == 0
                && !repository.existsByIdAndMemberId(id, memberId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public void readAll(Long memberId) {
        repository.markAllRead(memberId, LocalDateTime.now(ZoneOffset.UTC));
    }
}
