package com.dhoon.transfertracker.internal.post.etc.notification;

import com.dhoon.transfertracker.external.fcm.FcmNotificationService;
import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService;
import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService.Recipient;
import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService.Type;
import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService.Reason;
import java.util.ArrayList;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoritePlayerRepository;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoriteSourcerRepository;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoriteTeamRepository;
import com.dhoon.transfertracker.internal.notification.repository.MemberFcmTokenRepository;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.google.firebase.messaging.FirebaseMessagingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostMemberNotificationService {

    private final PostRepository postRepository;
    private final PostTeamRepository postTeamRepository;
    private final PostPlayerRepository postPlayerRepository;
    private final MemberFavoritePlayerRepository memberFavoritePlayerRepository;
    private final MemberFavoriteTeamRepository memberFavoriteTeamRepository;
    private final MemberFavoriteSourcerRepository memberFavoriteSourcerRepository;
    private final MemberFcmTokenRepository memberFcmTokenRepository;
    private final FcmNotificationService fcmNotificationService;
    private final NotificationInboxService inbox;

    @Value("${production.post-sync.enabled:false}")
    private boolean productionSyncEnabled;

    @Value("${production.post-recovery.enabled:false}")
    private boolean productionRecoveryEnabled;

    public void sendNotification(List<Long> postIds) {
        for (Long postId : postIds) {
            sendPost(postId);
        }
    }

    private void sendPost(Long postId) {
        Post post = postRepository.findById(postId).orElseThrow(NotFoundPostException::new);
        PostJournalist journalist = post.getJournalist();

        // Resolve members independently of device registration. Collect all matching reasons; keep existing push priority.
        List<Recipient> recipients = new ArrayList<>();
        Map<Long, DeviceNotification> sends = new LinkedHashMap<>();
        memberFavoriteSourcerRepository.findAllByJournalist(journalist).forEach(favorite -> {
            Long id = favorite.getMember().getId();
            recipients.add(new Recipient(id, Type.JOURNALIST,
                    "[" + journalist.getDisplayerName() + "] 기자의 새로운 소식이 등록됐습니다!", new Reason(Type.JOURNALIST, journalist.name(), journalist.getDisplayerName())));
            sends.putIfAbsent(id, token -> fcmNotificationService.sendJournalistPostCreatedNotification(journalist, token, postId));
        });
        postTeamRepository.findAllByPostId(postId).forEach(mapping -> {
            Long teamId = mapping.getTeam().getId();
            String name = mapping.getTeam().getDisplayName();
            memberFavoriteTeamRepository.findAllByTeamId(teamId).forEach(favorite -> {
                Long id = favorite.getMember().getId();
                recipients.add(new Recipient(id, Type.TEAM,
                        "[" + name + "] 팀에 새로운 소식이 등록됐습니다!", new Reason(Type.TEAM, teamId.toString(), name)));
                sends.putIfAbsent(id, token -> fcmNotificationService.sendTeamPostNotification(token, name, postId));
            });
        });
        postPlayerRepository.findAllByPostId(postId).forEach(mapping -> {
            Long playerId = mapping.getPlayer().getId();
            String name = mapping.getPlayer().getDisplayName();
            memberFavoritePlayerRepository.findAllByPlayerId(playerId).forEach(favorite -> {
                Long id = favorite.getMember().getId();
                recipients.add(new Recipient(id, Type.PLAYER,
                        "[" + name + "] 선수에 새로운 소식이 등록됐습니다!", new Reason(Type.PLAYER, playerId.toString(), name)));
                sends.putIfAbsent(id, token -> fcmNotificationService.sendPlayerPostNotification(token, name, postId));
            });
        });

        // Persist before looking up device tokens or sending any external requests.
        inbox.save(postId, recipients);
        Map<String, NotificationTarget> targets = new LinkedHashMap<>();
        sends.forEach((memberId, send) -> memberFcmTokenRepository.findAllByMemberId(memberId)
                .forEach(device -> {
                    String token = device.getToken();
                    if (token != null && !token.isBlank()) targets.putIfAbsent(token, () -> send.send(token));
                }));

        int failures = 0;
        for (NotificationTarget target : targets.values()) {
            try {
                String messageId = target.send();
                if (messageId == null && (productionSyncEnabled || productionRecoveryEnabled)) {
                    failures++;
                    log.warn("운영 FCM 발송 미실행. postId={}", postId);
                }
            } catch (FirebaseMessagingException e) {
                failures++;
                log.warn("FCM 발송 실패. postId={}, errorCode={}", postId, e.getMessagingErrorCode());
            } catch (RuntimeException e) {
                failures++;
                log.warn("FCM 발송 실패. postId={}, errorType={}", postId, e.getClass().getSimpleName());
            }
        }

        if (failures > 0) {
            // Some devices may already have received a notification.
            // The pipeline records FAILED and never automatically replays it.
            throw new IllegalStateException("FCM notification failed or skipped for " + failures
                    + " of " + targets.size() + " devices; manual review required");
        }
    }

    @FunctionalInterface
    private interface DeviceNotification {
        String send(String token) throws FirebaseMessagingException;
    }

    @FunctionalInterface
    private interface NotificationTarget {
        String send() throws FirebaseMessagingException;
    }
}
