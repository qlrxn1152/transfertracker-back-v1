package com.dhoon.transfertracker.internal.post.notification;

import com.dhoon.transfertracker.external.fcm.FcmNotificationService;
import com.dhoon.transfertracker.internal.notification.service.NotificationInboxService;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.domain.MemberFavoriteSourcer;
import com.dhoon.transfertracker.internal.member.domain.MemberFavoriteTeam;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoritePlayerRepository;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoriteSourcerRepository;
import com.dhoon.transfertracker.internal.member.repository.MemberFavoriteTeamRepository;
import com.dhoon.transfertracker.internal.notification.domain.MemberFcmToken;
import com.dhoon.transfertracker.internal.notification.repository.MemberFcmTokenRepository;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.post.etc.notification.PostMemberNotificationService;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.google.firebase.messaging.FirebaseMessagingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostMemberNotificationServiceTest {

    private static final Long POST_ID = 42L;
    private static final PostJournalist JOURNALIST = PostJournalist.FABRIZIO_ROMANO;

    @Mock private PostRepository postRepository;
    @Mock private PostTeamRepository postTeamRepository;
    @Mock private PostPlayerRepository postPlayerRepository;
    @Mock private MemberFavoritePlayerRepository memberFavoritePlayerRepository;
    @Mock private MemberFavoriteTeamRepository memberFavoriteTeamRepository;
    @Mock private MemberFavoriteSourcerRepository memberFavoriteSourcerRepository;
    @Mock private MemberFcmTokenRepository memberFcmTokenRepository;
    @Mock private FcmNotificationService fcmNotificationService;
    @Mock private NotificationInboxService inbox;
    @InjectMocks private PostMemberNotificationService service;

    @Test
    void sameDeviceFollowingJournalistAndTeamReceivesOnlyOnePush() throws Exception {
        Member member = journalistFollower("device-a");
        Team team = mock(Team.class);
        when(team.getId()).thenReturn(9L);
        when(team.getDisplayName()).thenReturn("Arsenal");
        PostTeam mapping = mock(PostTeam.class);
        when(mapping.getTeam()).thenReturn(team);
        when(postTeamRepository.findAllByPostId(POST_ID)).thenReturn(List.of(mapping));
        MemberFavoriteTeam favorite = mock(MemberFavoriteTeam.class);
        when(favorite.getMember()).thenReturn(member);
        when(memberFavoriteTeamRepository.findAllByTeamId(9L)).thenReturn(List.of(favorite));
        when(fcmNotificationService.sendJournalistPostCreatedNotification(JOURNALIST, "device-a", POST_ID))
                .thenReturn("message-1");

        service.sendNotification(List.of(POST_ID));

        verify(fcmNotificationService).sendJournalistPostCreatedNotification(JOURNALIST, "device-a", POST_ID);
        verify(fcmNotificationService, never()).sendTeamPostNotification("device-a", "Arsenal", POST_ID);
        verify(memberFcmTokenRepository, times(1)).findAllByMemberId(1L);
        verify(inbox).save(eq(POST_ID), argThat(rows -> rows.size() == 2 && rows.stream().anyMatch(r -> r.type() == NotificationInboxService.Type.JOURNALIST) && rows.stream().anyMatch(r -> r.type() == NotificationInboxService.Type.TEAM)));
    }

    @Test
    void partialFirebaseFailureStillAttemptsRemainingDevicesAndSurfacesFailure() throws Exception {
        journalistFollower("device-a", "device-b");
        FirebaseMessagingException failure = mock(FirebaseMessagingException.class);
        when(fcmNotificationService.sendJournalistPostCreatedNotification(JOURNALIST, "device-a", POST_ID))
                .thenThrow(failure);
        when(fcmNotificationService.sendJournalistPostCreatedNotification(JOURNALIST, "device-b", POST_ID))
                .thenReturn("message-2");

        assertThatThrownBy(() -> service.sendNotification(List.of(POST_ID)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1 of 2");

        verify(fcmNotificationService).sendJournalistPostCreatedNotification(JOURNALIST, "device-b", POST_ID);
        var order = inOrder(inbox, fcmNotificationService);
        order.verify(inbox).save(eq(POST_ID), anyCollection());
        order.verify(fcmNotificationService).sendJournalistPostCreatedNotification(JOURNALIST, "device-a", POST_ID);
    }

    @Test
    void disabledFcmInProductionDoesNotSilentlyMarkDeliverySuccessful() {
        journalistFollower("device-a");
        ReflectionTestUtils.setField(service, "productionSyncEnabled", true);
        assertThatThrownBy(() -> service.sendNotification(List.of(POST_ID)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("failed or skipped");
    }

    @Test
    void followerWithoutDeviceStillReceivesInboxItem() {
        journalistFollower();
        service.sendNotification(List.of(POST_ID));
        verify(inbox).save(eq(POST_ID), argThat(rows -> rows.size() == 1 && rows.iterator().next().memberId().equals(1L)));
        verifyNoInteractions(fcmNotificationService);
    }

    @Test
    void inboxFailurePreventsExternalDelivery() {
        journalistFollowerWithoutTokenLookup();
        doThrow(new IllegalStateException("database unavailable")).when(inbox).save(eq(POST_ID), anyCollection());
        assertThatThrownBy(() -> service.sendNotification(List.of(POST_ID))).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(memberFcmTokenRepository, fcmNotificationService);
    }

    private void journalistFollowerWithoutTokenLookup() {
        Post post = mock(Post.class);
        when(post.getJournalist()).thenReturn(JOURNALIST);
        when(postRepository.findById(POST_ID)).thenReturn(Optional.of(post));
        Member member = mock(Member.class);
        when(member.getId()).thenReturn(1L);
        MemberFavoriteSourcer favorite = mock(MemberFavoriteSourcer.class);
        when(favorite.getMember()).thenReturn(member);
        when(memberFavoriteSourcerRepository.findAllByJournalist(JOURNALIST)).thenReturn(List.of(favorite));
    }

    private Member journalistFollower(String... deviceTokens) {
        Post post = mock(Post.class);
        when(post.getJournalist()).thenReturn(JOURNALIST);
        when(postRepository.findById(POST_ID)).thenReturn(Optional.of(post));
        Member member = mock(Member.class);
        when(member.getId()).thenReturn(1L);
        MemberFavoriteSourcer favorite = mock(MemberFavoriteSourcer.class);
        when(favorite.getMember()).thenReturn(member);
        when(memberFavoriteSourcerRepository.findAllByJournalist(JOURNALIST)).thenReturn(List.of(favorite));
        List<MemberFcmToken> tokens = java.util.Arrays.stream(deviceTokens).map(value -> {
            MemberFcmToken token = mock(MemberFcmToken.class);
            when(token.getToken()).thenReturn(value);
            return token;
        }).toList();
        when(memberFcmTokenRepository.findAllByMemberId(1L)).thenReturn(tokens);
        return member;
    }
}
