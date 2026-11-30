package com.dhoon.transfertracker.internal.notification.service;

import com.dhoon.transfertracker.internal.notification.domain.MemberNotification;
import com.dhoon.transfertracker.internal.notification.repository.MemberNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class NotificationInboxService {
    private final MemberNotificationRepository repository;
    private static final ObjectMapper REASON_MAPPER = JsonMapper.builder().build();
    private static final int PAGE_SIZE = 30;

    public enum Type { JOURNALIST, TEAM, PLAYER }
    public record Reason(Type type, String sourceId, String label) {}
    public record Recipient(Long memberId, Type type, String message, Reason reason) {
        public Recipient(Long memberId, Type type, String message) {
            this(memberId, type, message, new Reason(type, type.name(), message));
        }
    }
    public record Item(Long id, Long postId, String notificationType, String title,
                       String message, Instant createdAt, Instant readAt, List<Reason> reasons) {
        static Item of(MemberNotification n, ObjectMapper mapper) {
            return new Item(n.getId(), n.getPostId(), n.getNotificationType(), n.getTitle(), n.getMessage(),
                    n.getCreatedAt().toInstant(ZoneOffset.UTC),
                    n.getReadAt() == null ? null : n.getReadAt().toInstant(ZoneOffset.UTC),
                    n.getReasonDetails() == null ? List.of() : Arrays.asList(mapper.readValue(n.getReasonDetails(), Reason[].class)));
        }
    }
    public record Inbox(List<Item> notifications, Long nextCursor, boolean hasNext) {}
    public record UnreadCount(long count) {}

    // Called through a separate Spring bean; commit before any external FCM request.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void save(Long postId, Collection<Recipient> recipients) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Map<Long, List<Recipient>> grouped = new TreeMap<>();
        recipients.forEach(r -> grouped.computeIfAbsent(r.memberId(), id -> new ArrayList<>()).add(r));
        grouped.forEach((memberId, matches) -> {
            Recipient primary = matches.getFirst();
            Map<String, Reason> reasons = new LinkedHashMap<>();
            matches.forEach(r -> reasons.putIfAbsent(r.type().name() + ":" + r.reason().sourceId(), r.reason()));
            repository.insertOnce(memberId, postId, primary.type().name(), "VEYRO", primary.message(), now,
                    REASON_MAPPER.writeValueAsString(reasons.values()));
        });
    }

    @Transactional(readOnly = true)
    public Inbox list(Long memberId, Long cursor, boolean unread) {
        if (cursor != null && cursor <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long before = cursor == null ? Long.MAX_VALUE : cursor;
        var page = PageRequest.of(0, PAGE_SIZE + 1);
        var rows = unread ? repository.findUnread(memberId, before, page) : repository.findInbox(memberId, before, page);
        boolean hasNext = rows.size() > PAGE_SIZE;
        var items = rows.stream().limit(PAGE_SIZE).map(n -> Item.of(n, REASON_MAPPER)).toList();
        return new Inbox(items, hasNext ? items.getLast().id() : null, hasNext);
    }

    @Transactional(readOnly = true)
    public UnreadCount unreadCount(Long memberId) {
        return new UnreadCount(repository.countByMemberIdAndReadAtIsNullAndDeletedAtIsNull(memberId));
    }

    @Transactional
    public void read(Long memberId, Long id) {
        if (repository.markRead(memberId, id, LocalDateTime.now(ZoneOffset.UTC)) == 0
                && !repository.existsByIdAndMemberIdAndDeletedAtIsNull(id, memberId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public void readAll(Long memberId) {
        repository.markAllRead(memberId, LocalDateTime.now(ZoneOffset.UTC));
    }
    @Transactional
    public void delete(Long memberId, Long id) {
        if (repository.deleteOne(memberId, id, LocalDateTime.now(ZoneOffset.UTC)) == 0
                && !repository.existsByIdAndMemberId(id, memberId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public void deleteAll(Long memberId) {
        repository.deleteAllVisible(memberId, LocalDateTime.now(ZoneOffset.UTC));
    }
}
