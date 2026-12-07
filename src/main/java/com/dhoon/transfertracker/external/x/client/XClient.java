package com.dhoon.transfertracker.external.x.client;


import com.dhoon.transfertracker.external.x.dto.response.XPostsResponse;
import com.dhoon.transfertracker.external.x.exception.InvalidXUserPostResponseException;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.etc.monitoring.ExternalApiMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.*;


@Slf4j
@Component
public class XClient {

    private final RestClient xRestClient;
    private final ObjectProvider<ExternalApiMetrics> externalApiMetricsProvider;

    public XClient(
            @Qualifier("xRestClient") RestClient xRestClient,
            ObjectProvider<ExternalApiMetrics> externalApiMetricsProvider
    ) {
        this.xRestClient = xRestClient;
        this.externalApiMetricsProvider = externalApiMetricsProvider;
    }

    public XPostsResponse fetchJournalistPosts(PostJournalist journalist) {
        return fetchUserPosts(journalist.getXUserId(), 15, null);
    }

    public XPostsResponse fetchUserPosts(String userId, int size, String paginationToken) {

        validateUserPostsRequest(userId, size);

        return record("user_posts", () -> {
            XPostsResponse response = xRestClient.get()
                    .uri(uriBuilder -> {
                        uriBuilder
                                .path("/2/users/{id}/tweets")
                                .queryParam("max_results", size)
                                .queryParam("tweet.fields", "created_at");

                        if (paginationToken != null && !paginationToken.isBlank()) {
                            uriBuilder.queryParam("pagination_token", paginationToken);
                        }

                        return uriBuilder.build(userId);
                    })
                    .retrieve()
                    .body(XPostsResponse.class);

            return validateUserPostsResponse(response);
        });
    }

    private XPostsResponse validateUserPostsResponse(XPostsResponse response) {

        if (response == null) {
            throw new InvalidXUserPostResponseException();
        }

        List<XPostsResponse.Post> posts = response.data();
        XPostsResponse.Meta meta = response.meta();
        List<XPostsResponse.ApiError> errors = response.errors();

        validateErrors(posts, errors);
        validateMeta(meta);

        if (posts == null || posts.isEmpty()) {

            if (meta.resultCount() != 0) {
                throw new InvalidXUserPostResponseException();
            }

            return new XPostsResponse(
                    List.of(),
                    meta,
                    errors
            );
        }

        if (meta.resultCount() != posts.size()) {
            throw new InvalidXUserPostResponseException();
        }

        Map<String, XPostsResponse.Post> validPosts = new HashMap<>();

        for (XPostsResponse.Post post : posts) {

            if (!isValidPost(post)) {
                log.warn(
                        "유효하지 않은 X 게시물. externalPostId={}",
                        post == null ? null : post.id()
                );

                continue;
            }

            if ( validPosts.putIfAbsent(post.id(), post) != null ) {
                log.warn(
                        "중복된 X 게시물. externalPostId={}",
                        post.id()
                );
            }

        }

        if (validPosts.isEmpty()) {
            throw new InvalidXUserPostResponseException();
        }

        return new XPostsResponse(
                List.copyOf(validPosts.values()),
                meta,
                errors
        );
    }

    private void validateMeta(XPostsResponse.Meta meta) {
        if (meta == null) {
            throw new InvalidXUserPostResponseException();
        }

        Integer resultCount = meta.resultCount();

        if (resultCount == null || resultCount < 0) {
            throw new InvalidXUserPostResponseException();
        }

    }

    private void validateErrors(List<XPostsResponse.Post> posts, List<XPostsResponse.ApiError> errors) {
        if ( errors == null || errors.isEmpty()) {
            return;
        }

        if (posts == null || posts.isEmpty()) {
            throw new InvalidXUserPostResponseException();
        }

        log.warn("X API 게시물 부분 조회 실패. errorCount={}", errors.size());
    }


    private boolean isValidPost(XPostsResponse.Post post) {
        if (post == null) {
            return false;
        }

        if ( isInvalidString(post.id()) || isInvalidString(post.text()) || isInvalidString(post.createdAt())) {
            return false;
        }

        return isValidCreatedAt(post.createdAt()); // 마지막 점검
    }

    private boolean isValidCreatedAt(String createdAt) {
        try {
            Instant createdTime = Instant.parse(createdAt);

            if ( createdTime.isAfter(Instant.now())) {
                return false;
            }
        }
        catch (DateTimeParseException e) {
            return false;
        }

        return true;
    }


    private boolean isInvalidString(String str) {
        return str == null || str.isBlank() || str.strip().equalsIgnoreCase("null");
    }






    private void validateUserPostsRequest(String userId, int size) {
        if (isInvalidString(userId)) {
            throw new IllegalArgumentException(
                    "X User ID가 올바르지 않습니다."
            );
        }

        if (!userId.matches("[0-9]{1,19}")) {
            throw new IllegalArgumentException(
                    "X User ID 형식이 올바르지 않습니다."
            );
        }

        if (size < 5 || size > 100) {
            throw new IllegalArgumentException(
                    "게시물 조회 크기는 5 이상 100 이하여야 합니다."
            );
        }
    }


    // ===================================================================================================== //
    public JsonNode getUserByUsername(String username) {
        return record("user_lookup", () -> xRestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/2/users/by/username/{username}").build(username))
                .retrieve().body(JsonNode.class));
    }

    public JsonNode getUserPosts(String userId, int size, String paginationToken) {
        return record("user_posts", () -> xRestClient.get()
                .uri(uriBuilder -> {
                    uriBuilder
                            .path("/2/users/{id}/tweets")
                            .queryParam("max_results", size)
                            .queryParam("tweet.fields", "created_at,attachments,referenced_tweets")
                            .queryParam("expansions", "attachments.media_keys,referenced_tweets.id,referenced_tweets.id.attachments.media_keys")
                            .queryParam("media.fields",
                                    "media_key,type,url,preview_image_url,width,height");

                    if (paginationToken != null && !paginationToken.isBlank()) {
                        uriBuilder.queryParam("pagination_token", paginationToken);
                    }

                    return uriBuilder.build(userId);
                })
                .retrieve()
                .body(JsonNode.class));
    }

    public JsonNode getJournalistPosts(PostJournalist journalist) {
        // 운영 비용을 제어하면서 최근 소식을 처리할 수 있도록 기자당
        // 최근 15개 게시물만 확인한다.
        return getUserPosts(journalist.getXUserId(), 15, null);
    }

    private <T> T record(String operation, java.util.function.Supplier<T> call) {
        ExternalApiMetrics metrics = externalApiMetricsProvider.getIfAvailable();
        return metrics == null ? call.get() : metrics.record("x", operation, call);
    }



}
