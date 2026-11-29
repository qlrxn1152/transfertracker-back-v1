package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.x.client.XClient;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.record.PostGenerationBatchResult;
import com.dhoon.transfertracker.internal.post.record.PostGenerationResult;
import com.dhoon.transfertracker.internal.post.sync.event.PostCreatedProducer;
import com.dhoon.transfertracker.internal.post.sync.event.PostEventData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostSaveOrchestrationServiceTest {

    private static final PostJournalist JOURNALIST = PostJournalist.FABRIZIO_ROMANO;

    @Mock private XClient xClient;
    @Mock private OpenAiClient openAiClient;
    @Mock private PostSaveTxService txService;
    @Mock private ObjectProvider<PostCreatedProducer> kafkaProducerProvider;
    @Mock private PostProcessingService processingService;
    @InjectMocks private PostSaveOrchestrationService service;

    @Test
    void validPostsAreDispatchedDespiteDuplicateMissingAndUnknownGenerationResults() throws Exception {
        when(xClient.getJournalistPosts(JOURNALIST)).thenReturn(new ObjectMapper().readTree("""
                {"data":[{"id":"1","text":"News one"},
                         {"id":"2","text":"News two"},
                         {"id":"3","text":"News three"},
                         {"id":"4","text":"No news"}]}
                """));
        var valid = generation("1", "Valid football news");
        var duplicate = generation("2", "Duplicate");
        var nonNews = generation("4", "No substantive football news was provided.");
        when(openAiClient.generatePosts(any())).thenReturn(new PostGenerationBatchResult(
                List.of(valid, duplicate, duplicate, nonNews, generation("99", "Unknown ID"))));
        Post saved = mock(Post.class);
        when(saved.getId()).thenReturn(101L);
        when(saved.getContent()).thenReturn("Valid football news");
        when(txService.savePost(valid, JOURNALIST)).thenReturn(saved);

        assertThatThrownBy(() -> service.syncPosts(JOURNALIST))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("generation/save");

        verify(txService, times(1)).savePost(any(), eq(JOURNALIST));
        verify(txService).savePost(valid, JOURNALIST);
        verify(processingService).process(List.of(new PostEventData(101L, "Valid football news")));
    }

    @Test
    void noNewPostsDoNotCallOpenAi() throws Exception {
        when(xClient.getJournalistPosts(JOURNALIST)).thenReturn(new ObjectMapper().readTree("""
                {"data":[{"id":"1","text":"Already saved"}]}
                """));
        when(txService.checkExistPost("1")).thenReturn(true);

        service.syncPosts(JOURNALIST);

        verifyNoInteractions(openAiClient, processingService);
    }

    private PostGenerationResult generation(String id, String content) {
        return new PostGenerationResult(id, false, content, null, null, null);
    }
}
