package com.dhoon.transfertracker.internal.core.sync.scheduler;

import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorePostSyncSchedulerTest {

    @Mock
    private CorePostSyncOrchestrationService orchestrationService;

    @InjectMocks
    private CorePostSyncScheduler scheduler;


    @Test
    @DisplayName("모든 기자의 게시물 동기화를 정확히 한 번씩 요청한다")
    void syncPosts() {
        // when
        scheduler.syncPosts();

        // then
        for (PostJournalist journalist : PostJournalist.values()) {
            verify(orchestrationService, times(1))
                    .syncPost(journalist);
        }

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("기자 목록의 선언 순서대로 게시물 동기화를 요청한다")
    void syncPostsInOrder() {
        // when
        scheduler.syncPosts();

        // then
        InOrder inOrder = inOrder(orchestrationService);

        for (PostJournalist journalist : PostJournalist.values()) {
            inOrder.verify(orchestrationService)
                    .syncPost(journalist);
        }

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("첫 번째 기자의 동기화가 실패해도 나머지 기자를 처리한다")
    void syncPostsWithFirstJournalistFailure() {
        // given
        PostJournalist[] journalists = PostJournalist.values();

        doThrow(new RuntimeException("동기화 실패"))
                .when(orchestrationService)
                .syncPost(journalists[0]);

        // when & then
        assertThatCode(() -> scheduler.syncPosts())
                .doesNotThrowAnyException();

        for (PostJournalist journalist : journalists) {
            verify(orchestrationService, times(1))
                    .syncPost(journalist);
        }

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("모든 기자의 동기화가 실패해도 예외를 외부로 전파하지 않는다")
    void syncPostsWithAllJournalistFailures() {
        // given
        doThrow(new RuntimeException("동기화 실패"))
                .when(orchestrationService)
                .syncPost(any(PostJournalist.class));

        // when & then
        assertThatCode(() -> scheduler.syncPosts())
                .doesNotThrowAnyException();

        for (PostJournalist journalist : PostJournalist.values()) {
            verify(orchestrationService, times(1))
                    .syncPost(journalist);
        }

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("중간 기자의 동기화가 실패해도 이후 기자를 처리한다")
    void syncPostsWithMiddleJournalistFailure() {
        // given
        PostJournalist[] journalists = PostJournalist.values();

        PostJournalist failedJournalist =
                journalists[journalists.length / 2];

        doThrow(new RuntimeException("동기화 실패"))
                .when(orchestrationService)
                .syncPost(failedJournalist);

        // when & then
        assertThatCode(() -> scheduler.syncPosts())
                .doesNotThrowAnyException();

        InOrder inOrder = inOrder(orchestrationService);

        for (PostJournalist journalist : journalists) {
            inOrder.verify(orchestrationService)
                    .syncPost(journalist);
        }

        verifyNoMoreInteractions(orchestrationService);
    }
}