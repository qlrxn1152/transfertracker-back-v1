package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.TranslationTarget;
import com.dhoon.transfertracker.external.openai.dto.response.TranslationBatchResult;
import com.dhoon.transfertracker.external.openai.dto.response.TranslationResult;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStep;
import com.dhoon.transfertracker.internal.post.notification.PostMemberNotificationService;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostsResult;
import com.dhoon.transfertracker.internal.post.sync.event.PostEventData;
import com.dhoon.transfertracker.etc.monitoring.PostRetryMetrics;
import com.dhoon.transfertracker.etc.monitoring.PostSyncMetrics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.dhoon.transfertracker.internal.post.domain.PostSyncStep.*;
import static com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService.ClaimMode;
import static com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService.StepClaim;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostProcessingServiceTest {

    @Mock private PostSaveTxService txService;
    @Mock private PostSyncMetrics postSyncMetrics;
    @Mock private PostRetryMetrics postRetryMetrics;
    @Mock private OpenAiClient openAiClient;
    @Mock private PostMemberNotificationService notificationService;
    @InjectMocks private PostProcessingService service;

    @Test
    void assignmentFailureDoesNotInterruptOtherPosts() {
        StepClaim a1 = claim(1L, ASSIGN, ClaimMode.NEW);
        StepClaim a2 = claim(2L, ASSIGN, ClaimMode.NEW);
        StepClaim a3 = claim(3L, ASSIGN, ClaimMode.NEW);
        StepClaim t1 = claim(1L, TRANSLATE, ClaimMode.NEW);
        StepClaim t3 = claim(3L, TRANSLATE, ClaimMode.NEW);
        StepClaim n1 = claim(1L, NOTIFICATION, ClaimMode.NEW);
        StepClaim n3 = claim(3L, NOTIFICATION, ClaimMode.NEW);
        when(openAiClient.classifyTeamsAndPlayers(any())).thenReturn(assignments(1L, 2L, 3L));
        doAnswer(invocation -> {
            StepClaim attempted = invocation.getArgument(0);
            if (attempted.equals(a2)) {
                throw new IllegalStateException("DB constraint");
            }
            return null;
        }).when(txService).completeAssignment(any(StepClaim.class), any(TeamAssignPostResult.class));
        when(txService.failClaim(eq(a2), contains("DB constraint"))).thenReturn(true);
        when(openAiClient.translate(anyList())).thenReturn(translations(1L, 3L));

        service.process(events(1L, 2L, 3L));

        verify(txService).completeAssignment(eq(a1), any());
        verify(txService).completeAssignment(eq(a3), any());
        verify(txService).failClaim(eq(a2), contains("DB constraint"));
        verify(postSyncMetrics).failure(ASSIGN);
        verify(txService, never()).failClaim(eq(a1), anyString());
        verify(txService, never()).failClaim(eq(a3), anyString());
        verify(openAiClient).translate(argThat(targets -> targets.stream()
                .map(TranslationTarget::getPostId).toList().equals(List.of(1L, 3L))));
        verify(txService).completeTranslation(eq(t1), any());
        verify(txService).completeTranslation(eq(t3), any());
        verify(notificationService).sendNotification(List.of(1L));
        verify(notificationService).sendNotification(List.of(3L));
        verify(notificationService, never()).sendNotification(List.of(2L));
        verify(txService).completeNotification(n1);
        verify(txService).completeNotification(n3);
    }

    @Test
    void missingAndDuplicateResultsFailOnlyAffectedRequestedIds() {
        StepClaim a1 = claim(1L, ASSIGN, ClaimMode.NEW);
        StepClaim a2 = claim(2L, ASSIGN, ClaimMode.NEW);
        StepClaim a3 = claim(3L, ASSIGN, ClaimMode.NEW);
        claim(1L, TRANSLATE, ClaimMode.NEW);
        claim(1L, NOTIFICATION, ClaimMode.NEW);
        when(openAiClient.classifyTeamsAndPlayers(any())).thenReturn(assignments(99L, 2L, 1L, 2L));
        when(openAiClient.translate(anyList())).thenReturn(translations(1L));

        service.process(events(1L, 2L, 3L));

        verify(txService).completeAssignment(eq(a1), any());
        verify(txService, never()).completeAssignment(eq(a2), any());
        verify(txService, never()).completeAssignment(eq(a3), any());
        verify(txService).failClaim(eq(a2), contains("Duplicate"));
        verify(txService).failClaim(eq(a3), contains("Missing"));
        verify(txService, never()).completeAssignment(any(), argThat(r -> r.postId().equals(99L)));
        verify(notificationService).sendNotification(List.of(1L));
    }

    @Test
    void unexpectedClassifierExceptionIsRecordedForEachClaim() {
        StepClaim a1 = claim(1L, ASSIGN, ClaimMode.NEW);
        StepClaim a2 = claim(2L, ASSIGN, ClaimMode.NEW);
        when(openAiClient.classifyTeamsAndPlayers(any())).thenThrow(new IllegalStateException("invalid response"));

        service.process(events(1L, 2L));

        verify(txService).failClaim(eq(a1), contains("invalid response"));
        verify(txService).failClaim(eq(a2), contains("invalid response"));
        verify(openAiClient, never()).translate(anyList());
        verifyNoInteractions(notificationService);
    }

    @Test
    void missingTranslationDoesNotSendNotificationForUntranslatedPost() {
        claim(1L, ASSIGN, ClaimMode.NEW);
        claim(2L, ASSIGN, ClaimMode.NEW);
        claim(1L, TRANSLATE, ClaimMode.NEW);
        StepClaim t2 = claim(2L, TRANSLATE, ClaimMode.NEW);
        claim(1L, NOTIFICATION, ClaimMode.NEW);
        when(openAiClient.classifyTeamsAndPlayers(any())).thenReturn(assignments(1L, 2L));
        when(openAiClient.translate(anyList())).thenReturn(translations(1L));

        service.process(events(1L, 2L));

        verify(txService).failClaim(eq(t2), contains("Missing"));
        verify(notificationService).sendNotification(List.of(1L));
        verify(notificationService, never()).sendNotification(List.of(2L));
    }

    @Test
    void notificationFailureDoesNotStopNextPost() {
        claim(1L, ASSIGN, ClaimMode.NEW);
        claim(2L, ASSIGN, ClaimMode.NEW);
        claim(1L, TRANSLATE, ClaimMode.NEW);
        claim(2L, TRANSLATE, ClaimMode.NEW);
        StepClaim n1 = claim(1L, NOTIFICATION, ClaimMode.NEW);
        StepClaim n2 = claim(2L, NOTIFICATION, ClaimMode.NEW);
        when(openAiClient.classifyTeamsAndPlayers(any())).thenReturn(assignments(1L, 2L));
        when(openAiClient.translate(anyList())).thenReturn(translations(1L, 2L));
        doThrow(new IllegalStateException("partial FCM failure")).when(notificationService).sendNotification(List.of(1L));

        service.process(events(1L, 2L));

        verify(txService).failClaim(eq(n1), contains("partial FCM failure"));
        verify(txService, never()).completeNotification(n1);
        verify(txService).completeNotification(n2);
    }

    @Test
    void pendingTranslationResumesWithoutReassignment() {
        when(txService.getRecoveryIds(any(PostSyncStep.class), any(LocalDateTime.class),
                any(LocalDateTime.class), eq(3), eq(20)))
                .thenAnswer(invocation -> invocation.getArgument(0) == TRANSLATE
                        ? List.of(7L) : List.of());
        claim(7L, TRANSLATE, ClaimMode.RECOVERY);
        StepClaim n = claim(7L, NOTIFICATION, ClaimMode.NEW);
        when(openAiClient.translate(anyList())).thenReturn(translations(7L));

        service.recoverIncompletePosts();

        verify(openAiClient, never()).classifyTeamsAndPlayers(any());
        verify(txService).completeNotification(n);
    }

    @Test
    void duplicateEventWithoutClaimDoesNotCallExternalServices() {
        service.process(events(1L, 1L));

        verify(txService, times(1)).claimStep(eq(1L), eq(ASSIGN), eq(ClaimMode.NEW),
                any(LocalDateTime.class), any(LocalDateTime.class), eq(3));
        verifyNoInteractions(openAiClient, notificationService);
    }

    @Test
    void uncertainNotificationCannotBeBlindlyRetried() {
        when(txService.getPostRetryData(7L))
                .thenReturn(new PostSaveTxService.PostRetryData(7L, "번역", NOTIFICATION));

        assertThatThrownBy(() -> service.retryPost(7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("review");
        verifyNoInteractions(notificationService);
    }

    private StepClaim claim(Long id, PostSyncStep step, ClaimMode mode) {
        StepClaim claim = new StepClaim(id, "football news " + id, step, 0);
        when(txService.claimStep(eq(id), eq(step), eq(mode), any(LocalDateTime.class),
                any(LocalDateTime.class), eq(3))).thenReturn(Optional.of(claim));
        return claim;
    }

    private List<PostEventData> events(Long... ids) {
        return java.util.Arrays.stream(ids).map(id -> new PostEventData(id, "football news")).toList();
    }

    private TeamAssignPostsResult assignments(Long... ids) {
        return new TeamAssignPostsResult(java.util.Arrays.stream(ids)
                .map(id -> new TeamAssignPostResult(id, List.of(), List.of())).toList());
    }

    private TranslationBatchResult translations(Long... ids) {
        return TranslationBatchResult.of(java.util.Arrays.stream(ids)
                .map(id -> TranslationResult.of(id, "번역")).toList());
    }
}
