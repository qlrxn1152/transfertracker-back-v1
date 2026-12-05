package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.x.client.XClient;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.record.PostGenerationBatchResult;
import com.dhoon.transfertracker.internal.post.record.PostGenerationBatchTarget;
import com.dhoon.transfertracker.internal.post.record.PostGenerationResult;
import com.dhoon.transfertracker.internal.post.record.PostGenerationTarget;
import com.dhoon.transfertracker.internal.post.sync.event.PostCreatedEvent;
import com.dhoon.transfertracker.internal.post.sync.event.PostCreatedProducer;
import com.dhoon.transfertracker.internal.post.sync.event.PostEventData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RequiredArgsConstructor
@Slf4j
@Service
public class PostSaveOrchestrationService {

    private static final int GENERATION_BATCH_SIZE = 20;

    private final XClient xClient;
    private final OpenAiClient openAiClient;
    private final PostSaveTxService txService;
    private final ObjectProvider<PostCreatedProducer> kafkaProducerProvider;

    private final PostProcessingService postProcessingService;

    public String syncPosts(PostJournalist journalist) {
        JsonNode response = xClient.getJournalistPosts(journalist);
        if (response == null) {
            throw new IllegalStateException("X returned an empty response");
        }
        JsonNode userPosts = response.get("data");
        if (userPosts == null || userPosts.isNull()) {
            log.info("X 신규 게시물 없음. journalist={}", journalist);
            return "성공";
        }
        if (!userPosts.isArray()) {
            throw new IllegalStateException("Invalid X post data");
        }

        Map<String, PostGenerationTarget> newPosts = new LinkedHashMap<>();

        for (JsonNode source : userPosts) {
            JsonNode id = source.get("id");
            JsonNode text = source.get("text");
            if (id == null || id.isNull() || text == null || text.isNull()
                    || id.asString().isBlank() || text.asString().isBlank()) {
                log.warn("X 게시물 필수 필드 누락. journalist={}", journalist);
                continue;
            }
            String externalId = id.asString();
            if (!newPosts.containsKey(externalId) && !txService.checkExistPost(externalId)) {
                newPosts.put(externalId, new PostGenerationTarget(externalId,
                        journalist.getDisplayerName(), text.asString()));
            }
        }

        List<PostGenerationTarget> targets = new ArrayList<>(newPosts.values());
        if (targets.isEmpty()) {
            log.info("신규 게시물이 없습니다. journalist={}", journalist);
            return "성공";
        }
        int failedBatches = 0;
        for (int i = 0; i < targets.size(); i += GENERATION_BATCH_SIZE) {
            List<PostGenerationTarget> batch = targets.subList(i, Math.min(i + GENERATION_BATCH_SIZE, targets.size()));
            try {
                generateSaveAndDispatch(journalist, batch);
            } catch (RuntimeException e) {
                failedBatches++;
                log.error("게시물 생성 배치 실패. journalist={}, externalIds={}", journalist,
                        batch.stream().map(PostGenerationTarget::externalPostId).toList(), e);
            }
        }
        if (failedBatches > 0) {
            throw new IllegalStateException("Post generation/save failed in " + failedBatches + " batch(es)");
        }
        return "성공";
    }









    private void generateSaveAndDispatch(PostJournalist journalist, List<PostGenerationTarget> targets) {
        PostGenerationBatchResult response = openAiClient.generatePosts(new PostGenerationBatchTarget(targets));
        Map<String, PostGenerationResult> matched = new HashMap<>();
        Set<String> duplicates = new HashSet<>();
        Set<String> requested = new HashSet<>(targets.stream().map(PostGenerationTarget::externalPostId).toList());
        if (response != null && response.posts() != null) {
            for (PostGenerationResult result : response.posts()) {
                if (result == null || !requested.contains(result.externalPostId())) {
                    log.warn("OpenAI 게시물 생성 응답에 요청하지 않은 ID 포함");
                    continue;
                }
                if (matched.putIfAbsent(result.externalPostId(), result) != null) {
                    duplicates.add(result.externalPostId());
                }
            }
        }

        int invalidResults = 0;
        List<PostEventData> posts = new ArrayList<>();
        for (PostGenerationTarget target : targets) {
            String id = target.externalPostId();
            PostGenerationResult result = matched.get(id);

            if (result == null || duplicates.contains(id) || result.transferRelated() == null
                    || result.generationContent() == null || result.generationContent().isBlank()) {
                invalidResults++;
                log.warn("유효하지 않은 게시물 생성 응답. externalPostId={}", id);
                continue;
            }
            if (PostContentPolicy.isNonNews(result.generationContent())) {
                log.info("실질적인 축구 소식 없음. externalPostId={}", id);
                continue;
            }
            try {
                Post saved = txService.savePost(result, journalist);
                posts.add(new PostEventData(saved.getId(), saved.getContent()));
            } catch (RuntimeException e) {
                invalidResults++;
                log.error("게시물 저장 실패. externalPostId={}", id, e);
            }
        }

        if (!posts.isEmpty()) {
            PostCreatedProducer producer = kafkaProducerProvider.getIfAvailable();
            if (producer != null) {
                producer.send(new PostCreatedEvent(posts));
            } else {
                postProcessingService.process(posts);
            }
        }
        if (invalidResults > 0) {
            throw new IllegalStateException("Missing/invalid generation or save results: " + invalidResults);
        }
    }

    public void retryPost(Long postId) {
        postProcessingService.retryPost(postId);
    }
}
