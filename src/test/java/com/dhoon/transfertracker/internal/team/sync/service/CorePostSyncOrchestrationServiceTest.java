package com.dhoon.transfertracker.internal.team.sync.service;

import com.dhoon.transfertracker.external.x.exception.InvalidXUserPostResponseException;
import com.dhoon.transfertracker.external.openai.exception.InvalidGenerationPostResponseException;
import com.dhoon.transfertracker.internal.core.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.core.sync.dto.response.GeneratedCorePost;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostCollectionService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostGenerationService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncTxService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorePostSyncOrchestrationServiceTest {

    @Mock
    private CorePostCollectionService collectionService;

    @Mock
    private CorePostGenerationService generationService;

    @Mock
    private CorePostSyncTxService corePostSyncTxService;

    @InjectMocks
    private CorePostSyncOrchestrationService orchestrationService;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");


    @Test
    @DisplayName("신규 게시물을 수집하고 가공한 후 저장한다")
    void syncPost() {
        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100"),
                createCollectedPost("200")
        );

        List<GeneratedCorePost> generatedPosts = List.of(
                createGeneratedPost("100"),
                createGeneratedPost("200")
        );

        when(collectionService.collectPosts(JOURNALIST))
                .thenReturn(collectedPosts);

        when(generationService.generationPosts(collectedPosts))
                .thenReturn(generatedPosts);

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        InOrder inOrder = inOrder(
                collectionService,
                generationService,
                corePostSyncTxService
        );

        inOrder.verify(collectionService)
                .collectPosts(JOURNALIST);

        inOrder.verify(generationService)
                .generationPosts(collectedPosts);

        inOrder.verify(corePostSyncTxService)
                .syncPost(generatedPosts);

        verifyNoMoreInteractions(
                collectionService,
                generationService,
                corePostSyncTxService
        );
    }


    @Test
    @DisplayName("신규 게시물이 없으면 가공 및 저장을 수행하지 않는다")
    void syncPostWithEmptyCollectedPosts() {
        // given
        when(collectionService.collectPosts(JOURNALIST))
                .thenReturn(List.of());

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        verify(collectionService)
                .collectPosts(JOURNALIST);

        verifyNoInteractions(
                generationService,
                corePostSyncTxService
        );
    }


    @Test
    @DisplayName("가공된 게시물이 없으면 저장을 수행하지 않는다")
    void syncPostWithEmptyGeneratedPosts() {
        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100")
        );

        when(collectionService.collectPosts(JOURNALIST))
                .thenReturn(collectedPosts);

        when(generationService.generationPosts(collectedPosts))
                .thenReturn(List.of());

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        verify(collectionService)
                .collectPosts(JOURNALIST);

        verify(generationService)
                .generationPosts(collectedPosts);

        verifyNoInteractions(corePostSyncTxService);
    }


    @Test
    @DisplayName("게시물 수집에 실패하면 예외를 전파하고 이후 작업을 수행하지 않는다")
    void syncPostWithCollectionFailure() {
        // given
        InvalidXUserPostResponseException exception =
                new InvalidXUserPostResponseException();

        when(collectionService.collectPosts(JOURNALIST))
                .thenThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPost(JOURNALIST)
        ).isSameAs(exception);

        verifyNoInteractions(
                generationService,
                corePostSyncTxService
        );
    }


    @Test
    @DisplayName("게시물 가공에 실패하면 예외를 전파하고 저장하지 않는다")
    void syncPostWithGenerationFailure() {
        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100")
        );

        InvalidGenerationPostResponseException exception =
                new InvalidGenerationPostResponseException();

        when(collectionService.collectPosts(JOURNALIST))
                .thenReturn(collectedPosts);

        when(generationService.generationPosts(collectedPosts))
                .thenThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPost(JOURNALIST)
        ).isSameAs(exception);

        verifyNoInteractions(corePostSyncTxService);
    }


    @Test
    @DisplayName("게시물 저장에 실패하면 예외를 전파한다")
    void syncPostWithSaveFailure() {
        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100")
        );

        List<GeneratedCorePost> generatedPosts = List.of(
                createGeneratedPost("100")
        );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException("게시물 저장 실패");

        when(collectionService.collectPosts(JOURNALIST))
                .thenReturn(collectedPosts);

        when(generationService.generationPosts(collectedPosts))
                .thenReturn(generatedPosts);

        doThrow(exception)
                .when(corePostSyncTxService)
                .syncPost(generatedPosts);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPost(JOURNALIST)
        ).isSameAs(exception);

        verify(corePostSyncTxService, times(1))
                .syncPost(generatedPosts);
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private CollectedPost createCollectedPost(
            String externalPostId
    ) {
        return new CollectedPost(
                JOURNALIST,
                externalPostId,
                "original-content-" + externalPostId,
                CREATED_AT
        );
    }


    private GeneratedCorePost createGeneratedPost(
            String externalPostId
    ) {
        return new GeneratedCorePost(
                JOURNALIST,
                externalPostId,
                "generated-content-" + externalPostId,
                CREATED_AT,
                true
        );
    }
}