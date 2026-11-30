package com.dhoon.transfertracker.internal.notification.controller;

import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/members/me/notifications")
public class MemberNotificationController {
    private final NotificationInboxService inbox;

    @GetMapping
    public ResponseEntity<NotificationInboxService.Inbox> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long cursor, @RequestParam(defaultValue = "false") boolean unread) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(inbox.list(memberId(jwt), cursor, unread));
    }
    @GetMapping("/unread-count")
    public ResponseEntity<NotificationInboxService.UnreadCount> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(inbox.unreadCount(memberId(jwt)));
    }
    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> read(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        inbox.read(memberId(jwt), id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @PatchMapping("/read-all")
    public ResponseEntity<Void> readAll(@AuthenticationPrincipal Jwt jwt) {
        inbox.readAll(memberId(jwt));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        inbox.delete(memberId(jwt), id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @DeleteMapping
    public ResponseEntity<Void> deleteAll(@AuthenticationPrincipal Jwt jwt) {
        inbox.deleteAll(memberId(jwt));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    private Long memberId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }
}
