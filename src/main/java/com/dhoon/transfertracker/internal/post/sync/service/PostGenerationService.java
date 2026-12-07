package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.CorePostGenerationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostGenerationResponse;
import com.dhoon.transfertracker.internal.post.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.post.sync.dto.response.GeneratedCorePost;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostGenerationService {

    private final OpenAiClient openAiClient;

    // 가지고온 게시물을 재가공
    public List<GeneratedCorePost> generationPosts(List<CollectedPost> collectedPosts) {

        List<CorePostGenerationRequest.Post> posts = collectedPosts.stream()
                .map(collectedPost -> new CorePostGenerationRequest.Post(collectedPost.externalPostId(), collectedPost.journalist().getDisplayerName(), collectedPost.content()))
                .toList();

        Map<String, CollectedPost> collectedPostMap =
                collectedPosts.stream()
                        .collect(Collectors.toMap(
                                CollectedPost::externalPostId,
                                Function.identity()
                        ));


        return openAiClient.generateCorePost(new CorePostGenerationRequest(posts)).posts()
                .stream()
                .filter(CorePostGenerationResponse.Post::newsworthy)
                .map(generatedPost -> GeneratedCorePost.create(
                        collectedPostMap.get(generatedPost.externalPostId()),
                        generatedPost
                ))
                .toList();
    }
}
